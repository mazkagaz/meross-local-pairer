package org.localpairer.ble;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.bluetooth.BluetoothDevice;
import android.content.Context;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MerossBleClientTest {
    private static final class RecordingCallback implements MerossBleClient.Callback {
        final AtomicReference<String> error = new AtomicReference<>();
        final CountDownLatch errorLatch = new CountDownLatch(1);

        @Override
        public void onDeviceFound(BluetoothDevice device, String name) {
        }

        @Override
        public void onReady() {
        }

        @Override
        public void onPacket(JSONObject packet) {
        }

        @Override
        public void onError(String message) {
            error.set(message);
            errorLatch.countDown();
        }

        @Override
        public void onDisconnected() {
        }
    }

    @Test
    public void scanWithoutBluetoothReportsAnError() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        RecordingCallback callback = new RecordingCallback();
        MerossBleClient client = new MerossBleClient(context, callback);

        if (!client.isEnabled()) {
            client.startScan();
            assertTrue(callback.errorLatch.await(1, TimeUnit.SECONDS));
            assertTrue(callback.error.get().contains("Bluetooth is disabled"));
        }
        client.disconnect();
    }

    @Test
    public void sendBeforeTheWriteCharacteristicIsReadyReportsAnError()
            throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        RecordingCallback callback = new RecordingCallback();
        MerossBleClient client = new MerossBleClient(context, callback);

        client.send(new JSONObject().put("value", 1));

        assertTrue(callback.errorLatch.await(2, TimeUnit.SECONDS));
        assertTrue(callback.error.get().contains("not ready"));
        client.disconnect();
    }
}
