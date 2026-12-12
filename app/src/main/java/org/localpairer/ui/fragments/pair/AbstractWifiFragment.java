package org.localpairer.ui.fragments.pair;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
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
import android.net.TransportInfo;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import android.text.TextUtils;

import org.localpairer.AndroidUtils;
import org.localpairer.PairingLog;
import org.localpairer.model.exception.PermissionNotGrantedException;


import java.util.Timer;
import java.util.TimerTask;


public abstract class AbstractWifiFragment extends Fragment {
    private static final String TAG = "AbstractWifiFragment";
    private final Timer mTimer;
    private WifiManager mWifiManager;
    private ConnectivityManager mConnectivityManager;
    private static String[] WIFI_PERMS = null;
    private static final int REQUEST_PERMISSION_CODE = 1;

    // holds the state of the wifi connection attempt
    private boolean mWifiConnectionAttemptInProgress = false;

    // keeps track of broadcast receiver registration status
    private boolean mBroadcastReceiverRegistered = false;

    // keeps track of network callback registration status
    private boolean mNetworkCallbackRegistered = false;

    // holds the timeout task
    private TimeoutTask mTimeoutTask;

    // hold target wifi ssid
    private String mTargetSsid;

    // hold target wifi bssid
    private String mTargetBssid;

    public AbstractWifiFragment() {
        mTimer = new Timer();
    }

    // Holds the callback for network connectivity (only used for version > LOLLIPOP)
    private ConnectivityManager.NetworkCallback mNetworkCallback;
    private long mNetworkRequestId = 0;
    private boolean mNetworkAttemptCompleted = false;

    private ActivityResultContracts.RequestMultiplePermissions multiplePermissionsContract;
    private ActivityResultLauncher<String[]> multiplePermissionLauncher;


    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (android.os.Build.VERSION.SDK_INT <= 32) {
            WIFI_PERMS = new String[]{
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.CHANGE_WIFI_STATE,
                    Manifest.permission.CHANGE_NETWORK_STATE};
        } else if (android.os.Build.VERSION.SDK_INT >= 37) {
            WIFI_PERMS = new String[]{
                    Manifest.permission.NEARBY_WIFI_DEVICES,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_LOCAL_NETWORK,
                    Manifest.permission.CHANGE_WIFI_STATE,
                    Manifest.permission.CHANGE_NETWORK_STATE};
        } else {
            WIFI_PERMS = new String[]{
                    Manifest.permission.NEARBY_WIFI_DEVICES,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.CHANGE_WIFI_STATE,
                    Manifest.permission.CHANGE_NETWORK_STATE};
        }

        multiplePermissionsContract = new ActivityResultContracts.RequestMultiplePermissions();
        multiplePermissionLauncher = registerForActivityResult(multiplePermissionsContract, isGranted -> {
            if (isGranted.containsValue(false)) {
                askPermissions(multiplePermissionLauncher);
                onMissingWifiPermissions(mTargetSsid);
            } else {
                onWifiPermissionsGranted(mTargetSsid, mTargetBssid);
            }
        });

        mWifiManager = (WifiManager) requireContext().getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        mConnectivityManager = (ConnectivityManager) requireContext().getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);

        restoreState(savedInstanceState);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mTimer.cancel();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        // Unschedule the timeout task, if any
        if (mTimeoutTask != null) {
            mTimeoutTask.cancel();
            mTimeoutTask = null;
        }

        // Reset the connection attempt state flag
        if (mWifiConnectionAttemptInProgress) {
            mWifiConnectionAttemptInProgress = false;
        }

        // Unregister any broadcast receiver
        if (mBroadcastReceiverRegistered) {
            unRegisterWifiBroadcastReceiver();
        }

        // Reset Network process bindings
        mConnectivityManager.bindProcessToNetwork(null);

        // Unregister network callbacks
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cancelNetworkRequest();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
    }

    private void restoreState(Bundle savedState) {
        if (savedState != null) {
            mNetworkCallbackRegistered = savedState.getBoolean("mNetworkCallbackRegistered", false);
            mBroadcastReceiverRegistered = savedState.getBoolean("mBroadcastReceiverRegistered", false);
            mTargetSsid = savedState.getString("mTargetSsid", null);
            mWifiConnectionAttemptInProgress = savedState.getBoolean("mWifiConnectionAttemptInProgress", false);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("mNetworkCallbackRegistered", mNetworkCallbackRegistered);
        outState.putBoolean("mBroadcastReceiverRegistered", mBroadcastReceiverRegistered);
        outState.putString("mTargetSsid", mTargetSsid);
        outState.putBoolean("mWifiConnectionAttemptInProgress", mWifiConnectionAttemptInProgress);
    }

    private boolean hasPermissions(String[] permissions) {
        if (permissions != null) {
            for (String permission : permissions) {
                if (ActivityCompat.checkSelfPermission(requireContext(), permission) != PackageManager.PERMISSION_GRANTED) {
                    Log.d("PERMISSIONS", "Permission is not granted: " + permission);
                    return false;
                }
                Log.d("PERMISSIONS", "Permission already granted: " + permission);
            }
            return true;
        }
        return false;
    }

    private void askPermissions(ActivityResultLauncher<String[]> multiplePermissionLauncher) {
        if (!hasPermissions(WIFI_PERMS)) {
            multiplePermissionLauncher.launch(WIFI_PERMS);
        } else {
            Log.d("PERMISSIONS", "All permissions are already granted");
        }
    }

    @Override
    public void onResume() {
        super.onResume();
    }

    /**
     * Starts the wifi connection to the specified ssid
     *
     * @param targetSsid       Target Wifi SSID to connect to
     * @param targetBssid      (Optional) Target BSSID
     * @param targetPassphrase (Optional) Wifi passphrase to use
     * @param reason           A reason to show to the user that explains why Wifi is being requested.
     * @param timeout          Number of milliseconds to wait before issuing a timeout to the wifi operation
     * @throws PermissionNotGrantedException In case no enough permissions have been granted
     *                                       to the app by the user. In such case, permissions
     *                                       is automatically requested by this method.
     */
    public void startWifiConnection(String targetSsid,
                                    @Nullable String targetBssid,
                                    @Nullable String targetPassphrase,
                                    @Nullable String reason,
                                    int timeout) throws PermissionNotGrantedException {
        if (mWifiConnectionAttemptInProgress) {
            throw new IllegalStateException("There already is another connection attempt in progress.");
        } else {
            mWifiConnectionAttemptInProgress = true;
        }

        // Check for Wifi and Location permissions
        if (!AndroidUtils.checkPermissions(requireContext(), WIFI_PERMS)) {

            // If a reason was specified, show it here.
            if (reason != null) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setMessage(reason).setTitle("Wifi Access Request");
                AlertDialog dialog = builder.create();
                dialog.show();
            }

            // If the user did not yet grant Wifi and Location permissions, ask them here and abort the connection.
            askPermissions(multiplePermissionLauncher);

            // Return false, so the caller know it has to retry the operation after the
            // user's consent to use wifi
            mWifiConnectionAttemptInProgress = false;
            throw new PermissionNotGrantedException();
        }

        // Enable Wifi
        mWifiManager.setWifiEnabled(true);

        // Store ssid for callback later usage
        mTargetSsid = targetSsid;
        mTargetBssid = targetBssid;

        // Since Android Q, Android requires the developer to work with NetworkRequest API.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            startWifiConnectionLegacy(targetSsid, targetPassphrase, timeout);
        } else {
            startWifiConnectionAndroidQ(targetSsid, targetBssid, targetPassphrase, timeout);
        }
    }

    /**
     * Starts the connection attempt against the legacy API.
     * To do so, it registers a broadcast receiver for the network connection events and
     * waits for the connection to attempt to the specified network.
     *
     * @param ssid
     * @param passphrase
     * @param timeout    Timeout in milliseconds
     */
    @SuppressLint("MissingPermission")
    //This piece of code is called only after permissions have bee granted
    private void startWifiConnectionLegacy(String ssid, @Nullable String passphrase, int timeout) {

        WifiConfiguration targetWifiConf = null;

        // Locate the existing network configuration entry.
        for (android.net.wifi.WifiConfiguration conf : mWifiManager.getConfiguredNetworks()) {

            if (conf.SSID.compareTo("\"" + ssid + "\"") == 0) {
                // Found a matching configuration: make sure the network passphrase is OK
                if (conf.preSharedKey != null && conf.preSharedKey.length() > 0 && TextUtils.isEmpty(passphrase) || TextUtils.isEmpty(conf.preSharedKey) && !TextUtils.isEmpty(passphrase)) {
                    Log.i(TAG, "Network configuration (" + conf.networkId + ") ignored: passphrase mismatch.");
                    continue;
                }
                // If we reach this part, it means we found a valid, consistent wifi configuration to be used.
                Log.i(TAG, "Network configuration (" + conf.networkId
                        + ") found for ssid "
                        + PairingLog.sensitive(PairingLog.SensitiveKind.SSID, ssid).safe()
                        + ".");
                targetWifiConf = conf;
                break;
            }
        }

        Integer networkId = null;
        if (targetWifiConf == null || targetWifiConf.networkId == -1) {
            Log.i(TAG, "Adding new Wifi configuration for the desired network.");
            targetWifiConf = new android.net.wifi.WifiConfiguration();
            targetWifiConf.SSID = "\"" + ssid + "\"";

            if (!TextUtils.isEmpty(passphrase)) {
                targetWifiConf.preSharedKey = "\"" + passphrase + "\"";
                targetWifiConf.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
            } else {
                targetWifiConf.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            }
            networkId = mWifiManager.addNetwork(targetWifiConf);
        } else {
            networkId = targetWifiConf.networkId;
        }

        // Disconnect from current network
        Log.i(TAG, "Forcing disconnection/reconnection to the selected wifi "
                + PairingLog.sensitive(
                        PairingLog.SensitiveKind.SSID, targetWifiConf.SSID).safe());
        mWifiManager.disconnect();

        // Start the timeout countdown
        mTimeoutTask = new TimeoutTask();
        mTimer.schedule(mTimeoutTask, timeout);
        // Register the broadcast receiver
        registerWifiBroadcastReceiver(ssid);

        // Reconnect!
        mWifiManager.enableNetwork(networkId, true);
        mWifiManager.reconnect();
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private void startWifiConnectionAndroidQ(String ssid, @Nullable String bssid, @Nullable String passphrase, int timeout) {
        // A previous request may still be alive (e.g. the device AP from an
        // earlier attempt). Cancel it first so its callback cannot be mistaken
        // for the current connection.
        cancelNetworkRequest();
        mNetworkAttemptCompleted = false;
        final long requestId = ++mNetworkRequestId;

        WifiNetworkSpecifier.Builder specifierBuilder = new WifiNetworkSpecifier.Builder()
                .setSsid(ssid);

        if (bssid != null) {
            specifierBuilder.setBssid(MacAddress.fromString(bssid));
        }

        if (passphrase != null)
            specifierBuilder.setWpa2Passphrase(passphrase);

        WifiNetworkSpecifier specifier = specifierBuilder.build();
        NetworkRequest networkRequest = new NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) // The wifi does not necessarily need Internet Connection
                .setNetworkSpecifier(specifier)
                .build();

        mNetworkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onUnavailable() {
                super.onUnavailable();
                if (requestId != mNetworkRequestId || mNetworkAttemptCompleted) {
                    return;
                }
                PairingLog.event("wifi", "requestNetwork unavailable")
                        .sensitive("ssid", PairingLog.SensitiveKind.SSID, ssid)
                        .sensitive("bssid", PairingLog.SensitiveKind.BSSID, bssid)
                        .log();
                mNetworkAttemptCompleted = true;
                notifyWifiUnavailable();
            }

            @Override
            public void onLost(@NonNull Network network) {
                super.onLost(network);
            }

            @Override
            public void onAvailable(@NonNull Network network) {
                Log.i(TAG, "Found network " + network);
                if (requestId != mNetworkRequestId || mNetworkAttemptCompleted) {
                    return;
                }
                PairingLog.event("wifi", "network available")
                        .field("network", network)
                        .sensitive("ssid", PairingLog.SensitiveKind.SSID, ssid)
                        .sensitive("bssid", PairingLog.SensitiveKind.BSSID, bssid)
                        .log();
                if (!isTargetNetwork(network, ssid, bssid)) {
                    Log.w(TAG, "Ignoring network " + network + " because it is not "
                            + PairingLog.sensitive(PairingLog.SensitiveKind.SSID, ssid).safe()
                            + "/"
                            + PairingLog.sensitive(PairingLog.SensitiveKind.BSSID, bssid).safe());
                    PairingLog.log("wifi", "ignoring network: actual SSID/BSSID does not match target");
                    return;
                }

                mNetworkAttemptCompleted = true;
                // To make sure that requests don't go over mobile data
                mConnectivityManager.bindProcessToNetwork(network);
                notifyWifiConnected();
            }
        };
        mNetworkCallbackRegistered = true;
        PairingLog.event("wifi", "requestNetwork")
                .sensitive("ssid", PairingLog.SensitiveKind.SSID, ssid)
                .sensitive("bssid", PairingLog.SensitiveKind.BSSID, bssid)
                .field("timeoutMs", timeout)
                .log();
        mConnectivityManager.requestNetwork(networkRequest, mNetworkCallback, timeout);
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private boolean isTargetNetwork(Network network, String targetSsid, @Nullable String targetBssid) {
        NetworkCapabilities capabilities = mConnectivityManager.getNetworkCapabilities(network);
        if (capabilities == null) {
            return false;
        }
        TransportInfo transportInfo = capabilities.getTransportInfo();
        if (!(transportInfo instanceof WifiInfo)) {
            // Some OEMs do not expose transport info; the per-request callback
            // already isolates this attempt from previous ones.
            return true;
        }
        WifiInfo wifiInfo = (WifiInfo) transportInfo;
        String connectedSsid = wifiInfo.getSSID();
        String connectedBssid = wifiInfo.getBSSID();
        PairingLog.event("wifi", "actual network")
                .sensitive("ssid", PairingLog.SensitiveKind.SSID, connectedSsid)
                .sensitive("bssid", PairingLog.SensitiveKind.BSSID, connectedBssid)
                .log();
        return ssidMatchesTarget(connectedSsid, targetSsid)
                && bssidMatchesTarget(connectedBssid, targetBssid);
    }

    /** Unknown SSIDs are accepted because some OEMs hide them from callbacks. */
    public static boolean ssidMatchesTarget(@Nullable String connectedSsid,
                                     @Nullable String targetSsid) {
        if (connectedSsid == null || targetSsid == null
                || connectedSsid.contains("unknown")
                || connectedSsid.contains("UNKNOWN")) {
            return true;
        }
        if (connectedSsid.startsWith("\"") && connectedSsid.endsWith("\"")
                && connectedSsid.length() >= 2) {
            connectedSsid = connectedSsid.substring(1, connectedSsid.length() - 1);
        }
        return targetSsid.equals(connectedSsid);
    }

    public static boolean bssidMatchesTarget(@Nullable String connectedBssid,
                                      @Nullable String targetBssid) {
        return targetBssid == null || connectedBssid == null
                || "02:00:00:00:00:00".equals(connectedBssid)
                || targetBssid.equalsIgnoreCase(connectedBssid);
    }

    @RequiresApi(api = Build.VERSION_CODES.Q)
    private void cancelNetworkRequest() {
        mNetworkAttemptCompleted = true;
        if (mNetworkCallback != null) {
            try {
                mConnectivityManager.unregisterNetworkCallback(mNetworkCallback);
            } catch (IllegalArgumentException ignored) {
                // Already unregistered.
            }
            mNetworkCallback = null;
        }
        mNetworkCallbackRegistered = false;
    }

    /**
     * Registers a broadcast received that listens to WIFI_STATE changes. It also sets the value
     * of the SSID to configure the broadcast receiver to intercept the desired network
     * connection.
     *
     * @param ssid SSID value that represent the network we are looking for
     */
    private void registerWifiBroadcastReceiver(String ssid) {
        if (!mBroadcastReceiverRegistered) {
            mBroadcastReceiverRegistered = true;
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
            requireActivity().registerReceiver(legacyWifiBroadcastReceiver, intentFilter);
        } else {
            Log.e(TAG, "Broadcast receiver already registered");
        }
    }

    /**
     * Unregisters the broadcast receiver used for legacy Wifi connection API
     */
    private void unRegisterWifiBroadcastReceiver() {
        if (mBroadcastReceiverRegistered) {
            requireActivity().unregisterReceiver(legacyWifiBroadcastReceiver);
            mBroadcastReceiverRegistered = false;
            mTargetSsid = null;

        } else {
            Log.e(TAG, "Broadcast receiver already unregistered");
        }
    }

    /**
     * Callback called whenever the connection to the given wifi succeeds.
     */
    protected abstract void onWifiConnected(String ssid);

    /**
     * Callback called whenever the connection to the given wifi fails.
     */
    protected abstract void onWifiUnavailable(String ssid);

    /**
     * Callback called when the user refuses to provide enough wifi permissions
     */
    protected abstract void onMissingWifiPermissions(String ssid);

    /**
     * Callback called when the user has granted necessary wifi permissions
     */
    protected abstract void onWifiPermissionsGranted(String ssid, @Nullable String bssid);

    private void notifyWifiConnected() {
        mWifiConnectionAttemptInProgress = false;
        if (mTimeoutTask != null) {
            mTimeoutTask.cancel();
            mTimeoutTask = null;
        }
        onWifiConnected(mTargetSsid);
    }

    private void notifyWifiUnavailable() {
        mWifiConnectionAttemptInProgress = false;
        if (mTimeoutTask != null) {
            mTimeoutTask.cancel();
            mTimeoutTask = null;
        }
        onWifiUnavailable(mTargetSsid);
    }

    private class TimeoutTask extends TimerTask {
        @Override
        public void run() {
            Log.w(TAG, "Wifi search timeout reached.");
            if (mBroadcastReceiverRegistered) {
                unRegisterWifiBroadcastReceiver();
            }
            notifyWifiUnavailable();
        }
    }

    private final BroadcastReceiver legacyWifiBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (WifiManager.NETWORK_STATE_CHANGED_ACTION.equals(action)) {
                NetworkInfo networkInfo = intent.getParcelableExtra(WifiManager.EXTRA_NETWORK_INFO);
                if (networkInfo == null) {
                    Log.w(TAG, "Network info is null!");
                    return;
                }

                WifiInfo connectionInfo = mWifiManager.getConnectionInfo();
                String connectedSsid = null;
                String connectedBssid = null;

                if (connectionInfo != null) {
                    connectedSsid = connectionInfo.getSSID();
                    connectedBssid = connectionInfo.getBSSID();
                }

                if (connectedSsid == null) {
                    Log.w(TAG, "Connected SSID is null.");
                    return;
                } else
                    Log.i(TAG, "WifiState updated. Connected:  "
                            + networkInfo.isConnected() + ", SSID: "
                            + PairingLog.sensitive(
                                    PairingLog.SensitiveKind.SSID, connectedSsid).safe());

                if (networkInfo.getType() == ConnectivityManager.TYPE_WIFI && networkInfo.isConnected()) {
                    Log.i(TAG, "WifiState updated. Current SSID: "
                            + PairingLog.sensitive(
                                    PairingLog.SensitiveKind.SSID, connectedSsid).safe());

                    String quotedSsid = "\"" + mTargetSsid + "\"";
                    if (quotedSsid.compareTo(connectedSsid) == 0) {
                        // Bind HTTP traffic to the target WiFi so it does not
                        // leak over mobile data.
                        for (Network network : mConnectivityManager.getAllNetworks()) {
                            NetworkCapabilities capabilities = mConnectivityManager.getNetworkCapabilities(network);
                            if (capabilities != null
                                    && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                                mConnectivityManager.bindProcessToNetwork(network);
                                break;
                            }
                        }
                        // Ok, we found the network we were looking for.
                        notifyWifiConnected();
                        unRegisterWifiBroadcastReceiver();
                    }
                }
            }
        }
    };

}
