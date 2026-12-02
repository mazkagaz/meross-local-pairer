package org.localpairer.ui.fragments.pair;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.MacAddress;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContract;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import org.localpairer.PairingLog;
import org.localpairer.R;
import org.localpairer.model.exception.PermissionNotGrantedException;
import org.localpairer.ui.PairActivityViewModel;
import org.localpairer.ui.views.TaskLine;
import org.localpairer.merosslib.MerossDeviceAp;
import org.localpairer.merosslib.model.protocol.MessageGetConfigWifiListResponse;
import org.localpairer.merosslib.model.protocol.MessageGetSystemAllResponse;
import com.google.android.material.snackbar.Snackbar;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import lombok.SneakyThrows;


public class FetchDeviceInfoFragment extends AbstractWifiFragment {

    private static final int WIFI_STATE_CHANGE_PERMISSION = 1;
    private static final String TAG = "FetchDeviceInfoFragment";
    private static final int CONNECT_AP_TIMEOUT = 20000;
    private static final int AP_INFO_TIMEOUT = 15000;
    private static final int AP_INFO_RETRY_DELAY = 1000;
    private static final int DEVICE_WIFI_SCAN_ATTEMPTS = 3;
    private static final int DEVICE_WIFI_SCAN_RETRY_DELAY = 2;

    private TaskLine wifiConnectTask;
    private TaskLine fetchDeviceInfoTask;
    private TaskLine scanWifiTask;
    private Handler uiThreadHandler;
    private ScheduledExecutorService worker;

    private State state = State.INIT;
    private TaskLine currentTask = null;
    private String error = null;
    private MerossDeviceAp device = new MerossDeviceAp();
    private MessageGetSystemAllResponse deviceInfo;
    private MessageGetConfigWifiListResponse deviceAvailableWifis;
    private int deviceWifiScanAttempt = 0;

    private PairActivityViewModel pairActivityViewModel;

    public FetchDeviceInfoFragment() {
        worker = Executors.newSingleThreadScheduledExecutor();
    }

    // Logic methods
    private void stateMachine(Signal signal) {
        switch(state) {
            case INIT:
                if (signal == Signal.RESUMED) {
                    state = State.CONNECTING_AP;
                    updateUi();
                    connectAp();
                }
                break;
            case CONNECTING_AP:
                if (signal == Signal.AP_CONNECTED) {
                    state = State.GATHERING_INFORMATION;
                    updateUi();
                    collectDeviceInfo();
                }
                break;
            case GATHERING_INFORMATION:
                if (signal == Signal.INFO_GATHERED) {
                    state = State.SCANNING_WIFI;
                    updateUi();
                    startDeviceWifiScan();
                }
                break;
            case SCANNING_WIFI:
                if (signal == Signal.WIFI_SCAN_COMPLETED) {
                    state = State.DONE;
                    updateUi();
                    completeActivityFragment();
                }
                break;
        }

        if (signal == Signal.ERROR) {
            state = State.ERROR;
            updateUi();
        }
    }

    private void connectAp() {
        String ssid = pairActivityViewModel.getMerossPairingAp().getValue().getSsid();
        String bssid = pairActivityViewModel.getMerossPairingAp().getValue().getBssid();
        PairingLog.event("device", "connecting to device AP")
                .sensitive("ssid", PairingLog.SensitiveKind.SSID, ssid)
                .sensitive("bssid", PairingLog.SensitiveKind.BSSID, bssid)
                .log();
        try {
            startWifiConnection(ssid, bssid,null, null, CONNECT_AP_TIMEOUT);
            // The flow starts back from on onWifiConnected / onWifiUnavailable().
        } catch (PermissionNotGrantedException e) {
            Log.w(TAG, "Missing user permissions.");
            // The flow starts back from permissions acquired callback
        }
    }

    private void startDeviceWifiScan() {
        deviceWifiScanAttempt = 0;
        attemptDeviceWifiScan();
    }

    private void attemptDeviceWifiScan() {
        try {
            deviceAvailableWifis = device.scanWifi();
            PairingLog.log("device", "device Wi-Fi scan succeeded");
            stateMachine(Signal.WIFI_SCAN_COMPLETED);
        } catch (IOException e) {
            deviceWifiScanAttempt++;
            Log.w(TAG, "Device Wi-Fi scan refused (attempt " + deviceWifiScanAttempt + "/"
                    + DEVICE_WIFI_SCAN_ATTEMPTS + "): "
                    + PairingLog.sanitizeText(e.getMessage()));
            PairingLog.event("device", "device Wi-Fi scan refused")
                    .field("attempt", deviceWifiScanAttempt)
                    .field("attempts", DEVICE_WIFI_SCAN_ATTEMPTS)
                    .error(e)
                    .log();
            if (deviceWifiScanAttempt < DEVICE_WIFI_SCAN_ATTEMPTS) {
                uiThreadHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isAdded() && getView() != null) {
                            Snackbar.make(getView(), "The device refused the Wi-Fi scan; retrying...",
                                    Snackbar.LENGTH_SHORT).show();
                        }
                    }
                });
                worker.schedule(new Runnable() {
                    @Override
                    public void run() {
                        attemptDeviceWifiScan();
                    }
                }, DEVICE_WIFI_SCAN_RETRY_DELAY, TimeUnit.SECONDS);
                return;
            }
            PairingLog.event("device", "device Wi-Fi scan failed").error(e).log();
            uiThreadHandler.post(new Runnable() {
                @Override
                public void run() {
                    error = "The device refused the Wi-Fi scan after several attempts. Power-cycle it and retry.";
                    stateMachine(Signal.ERROR);
                }
            });
        }
    }

    private void collectDeviceInfo() {
        worker.schedule(new Runnable() {
            @Override
            public void run() {
                long deadline = System.currentTimeMillis() + AP_INFO_TIMEOUT;
                IOException lastError = null;
                int attempts = 0;
                while (System.currentTimeMillis() < deadline) {
                    try {
                        deviceInfo = device.getConfig();
                        stateMachine(Signal.INFO_GATHERED);
                        return;
                    } catch (IOException e) {
                        lastError = e;
                        attempts++;
                        PairingLog.event("device", "device info retry")
                                .field("attempt", attempts)
                                .error(e)
                                .log();
                        try {
                            Thread.sleep(AP_INFO_RETRY_DELAY);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
                PairingLog.event("device", "device info failed")
                        .field("attempts", attempts)
                        .error(lastError)
                        .log();
                final String detail = lastError == null ? "" : (" (" + lastError.getMessage() + ")");
                uiThreadHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        error = "Error occurred while gathering device info" + detail;
                        stateMachine(Signal.ERROR);
                    }
                });
            }
        }, 0, TimeUnit.SECONDS);
    }

    private void completeActivityFragment() {
        uiThreadHandler.post(new Runnable() {
            @Override
            public void run() {
                if (!isAdded()) {
                    return;
                }
                if (deviceInfo != null) {
                    org.localpairer.merosslib.model.protocol.payloads.GetSystemAllPayloadAllHardrware hardware =
                            deviceInfo.getPayload().getAll().getSystem().getHardware();
                    PairingLog.event("device", "info")
                            .field("type", hardware.getType())
                            .sensitive("uuid", PairingLog.SensitiveKind.UUID,
                                    hardware.getUuid())
                            .sensitive("mac", PairingLog.SensitiveKind.MAC,
                                    hardware.getMacAddress())
                            .field("fw",
                                    deviceInfo.getPayload().getAll().getSystem()
                                            .getFirmware().getVersion())
                            .log();
                }
                // Set done and proceed with the next fragment
                pairActivityViewModel.setApDevice(device);
                pairActivityViewModel.setDeviceInfo(deviceInfo);
                pairActivityViewModel.setDeviceAvailableWifis(deviceAvailableWifis);
                NavController ctrl = NavHostFragment.findNavController(FetchDeviceInfoFragment.this);
                ctrl.navigate(R.id.action_fetchDeviceInfo_to_showDeviceInfo,null, new NavOptions.Builder().setEnterAnim(android.R.animator.fade_in).setExitAnim(android.R.animator.fade_out).build());
            }
        });
    }

    // UI
    private void updateUi() {
        Runnable uiUpdater = new Runnable() {
            @Override
            public void run() {
                switch (state) {
                    case INIT:
                        wifiConnectTask.setState(TaskLine.TaskState.not_started);
                        fetchDeviceInfoTask.setState(TaskLine.TaskState.not_started);
                        scanWifiTask.setState(TaskLine.TaskState.not_started);
                        break;
                    case CONNECTING_AP:
                        wifiConnectTask.setState(TaskLine.TaskState.running);
                        currentTask = wifiConnectTask;
                        break;
                    case GATHERING_INFORMATION:
                        wifiConnectTask.setState(TaskLine.TaskState.completed);
                        fetchDeviceInfoTask.setState(TaskLine.TaskState.running);
                        currentTask = fetchDeviceInfoTask;
                        break;
                    case SCANNING_WIFI:
                        fetchDeviceInfoTask.setState(TaskLine.TaskState.completed);
                        scanWifiTask.setState(TaskLine.TaskState.running);
                        currentTask = scanWifiTask;
                        break;
                    case DONE:
                        scanWifiTask.setState(TaskLine.TaskState.completed);
                        break;
                    case ERROR:
                        if (isAdded() && getView() != null) {
                            Snackbar.make(getView(), error, Snackbar.LENGTH_LONG).show();
                        }
                        if (currentTask != null) {
                            currentTask.setState(TaskLine.TaskState.failed);
                        }
                        break;
                }
            }
        };

        if (Looper.getMainLooper().getThread().getId() != Thread.currentThread().getId()) {
            uiThreadHandler.post(uiUpdater);
        } else {
            uiUpdater.run();
        }
    }

    // Android activity lifecycle
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pairActivityViewModel = new ViewModelProvider(requireActivity()).get(PairActivityViewModel.class);
        uiThreadHandler = new Handler(Looper.getMainLooper());
        //requireActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
        //requireActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onWifiConnected(String ssid) {
        stateMachine(Signal.AP_CONNECTED);
    }

    @Override
    protected void onWifiUnavailable(String ssid) {
        stateMachine(Signal.ERROR);
    }

    @Override
    protected void onMissingWifiPermissions(String ssid) {
        stateMachine(Signal.ERROR);
    }

    @SneakyThrows(PermissionNotGrantedException.class)
    @Override
    protected void onWifiPermissionsGranted(String ssid, @Nullable String bssid) {
        startWifiConnection(ssid, bssid,null, null, 10000);
    }

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container,
            Bundle savedInstanceState
    ) {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_connect, container, false);
    }

    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        wifiConnectTask = view.findViewById(R.id.connectWifiTask);
        fetchDeviceInfoTask = view.findViewById(R.id.fetchDeviceInfoTask);
        scanWifiTask = view.findViewById(R.id.scanWifiTask);
    }

    @Override
    public void onResume() {
        super.onResume();

        // As soon as we resume, connect to the given WiFi
        stateMachine(Signal.RESUMED);
    }

    enum State {
        INIT,
        CONNECTING_AP,
        GATHERING_INFORMATION,
        SCANNING_WIFI,
        DONE,
        ERROR
    }

    enum Signal {
        RESUMED,
        AP_CONNECTED,
        INFO_GATHERED,
        WIFI_SCAN_COMPLETED,
        ERROR
    }
}
