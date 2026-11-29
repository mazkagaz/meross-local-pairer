package org.localpairer;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AllowedWifiNetworksInstrumentedTest {
    @Test
    public void storesAndRecognizesBothMeshAccessPoints() {
        Context context = ApplicationProvider.getApplicationContext();
        String ssid = "MeshTest-" + System.nanoTime();
        AllowedWifiNetworks.add(context, ssid, "AA:BB:CC:DD:EE:11");
        AllowedWifiNetworks.add(context, ssid, "AA:BB:CC:DD:EE:22");

        assertTrue(AllowedWifiNetworks.isAllowed(
                context, ssid, "AA:BB:CC:DD:EE:11"));
        assertTrue(AllowedWifiNetworks.isAllowed(
                context, ssid, "AA:BB:CC:DD:EE:22"));
    }
}
