package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Context;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.localpairer.ble.MerossBleProtocol;
import org.localpairer.merosslib.model.http.ApiCredentials;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Base64;
import java.util.Date;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class BlePairActivityTest {
    @Test
    public void onlineVerificationNeedsAnAllowedNetwork() {
        assertTrue(BlePairActivity.needsNetworkPermission(false));
        assertFalse(BlePairActivity.needsNetworkPermission(true));
    }

    @Test
    public void configurationWaitsForTheBluetoothDisclosure() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        BiometricLock.resetForProcessForTest();
        BiometricLock.unlock();
        javax.crypto.SecretKey sessionKey = javax.crypto.KeyGenerator
                .getInstance("AES").generateKey();
        Field keyField = SecureStore.class.getDeclaredField("sessionKey");
        keyField.setAccessible(true);
        keyField.set(null, sessionKey);
        AndroidPreferencesManager.storeHttpCredentials(context,
                new ApiCredentials("https://broker.local:2004", "token", "user",
                        "user@example.invalid", "key", new Date()));
        assertNotNull(AndroidPreferencesManager.loadHttpCredentials(context));

        ActivityController<BlePairActivity> controller =
                Robolectric.buildActivity(BlePairActivity.class).setup();
        BlePairActivity activity = controller.get();
        try {
            String wifi = "{\"wifiList\":[{\"ssid\":\""
                    + Base64.getEncoder().encodeToString("Home".getBytes())
                    + "\",\"bssid\":\"AA:BB:CC:DD:EE:FF\",\"channel\":1,"
                    + "\"signal\":-40,\"encryption\":0,\"cipher\":0}]}";
            List<MerossBleProtocol.WifiEntry> entries =
                    MerossBleProtocol.parseWifiList(new JSONObject(wifi));
            set(activity, "wifiEntries", entries);
            android.widget.Spinner spinner =
                    (android.widget.Spinner) get(activity, "wifiSpinner");
            android.widget.ArrayAdapter<String> adapter =
                    new android.widget.ArrayAdapter<>(activity,
                            android.R.layout.simple_spinner_dropdown_item,
                            java.util.Collections.singletonList("Home"));
            spinner.setAdapter(adapter);
            spinner.setSelection(0);
            set(activity, "deviceUuid", "uuid");
            set(activity, "deviceMac", "AA:BB:CC:DD:EE:FF");
            set(activity, "deviceType", "mss310");
            android.widget.EditText name =
                    (android.widget.EditText) get(activity, "deviceNameInput");
            name.setText("Lamp");

            invoke(activity, "configureDevice");

            Dialog dialog = ShadowDialog.getLatestDialog();
            android.widget.TextView status =
                    (android.widget.TextView) get(activity, "statusView");
            assertNotNull("status=" + status.getText(), dialog);
            assertTrue(dialog.isShowing());
            assertFalse((Boolean) get(activity, "pairingSent"));
        } finally {
            controller.pause().stop().destroy();
            AndroidPreferencesManager.removeHttpCredentials(context);
            SecureStore.lockSession();
            BiometricLock.resetForProcessForTest();
        }
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object get(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void invoke(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }
}
