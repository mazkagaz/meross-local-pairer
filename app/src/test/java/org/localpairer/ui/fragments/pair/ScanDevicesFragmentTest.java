package org.localpairer.ui.fragments.pair;

import static org.junit.Assert.assertEquals;

import android.net.wifi.ScanResult;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ScanDevicesFragmentTest {
    @Test
    public void aMerossApAppearingOnALaterScanIsKept() {
        List<ScanResult> results = new ArrayList<>();
        results.add(scanResult("Home", "AA:BB:CC:DD:EE:01"));
        results.add(scanResult("Neighbour", "AA:BB:CC:DD:EE:02"));
        results.add(scanResult("Meross_AB_1234", "AA:BB:CC:DD:EE:03"));

        List<ScanResult> filtered = ScanDevicesFragment.filterMerossAps(results);
        assertEquals(1, filtered.size());
        assertEquals("Meross_AB_1234", filtered.get(0).SSID);
    }

    @Test
    public void anEmptyScanDoesNotFail() {
        assertEquals(0, ScanDevicesFragment.filterMerossAps(
                new ArrayList<>()).size());
    }

    private static ScanResult scanResult(String ssid, String bssid) {
        ScanResult result = new ScanResult();
        result.SSID = ssid;
        result.BSSID = bssid;
        return result;
    }
}
