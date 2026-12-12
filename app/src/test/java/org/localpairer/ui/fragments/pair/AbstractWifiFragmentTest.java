package org.localpairer.ui.fragments.pair;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AbstractWifiFragmentTest {
    @Test
    public void unknownOemSsidIsAcceptedForTheRequestedNetwork() {
        assertTrue(AbstractWifiFragment.ssidMatchesTarget(null, "Home"));
        assertTrue(AbstractWifiFragment.ssidMatchesTarget("<unknown ssid>", "Home"));
        assertTrue(AbstractWifiFragment.ssidMatchesTarget("Home", "Home"));
        assertTrue(AbstractWifiFragment.ssidMatchesTarget("\"Home\"", "Home"));
        assertFalse(AbstractWifiFragment.ssidMatchesTarget("Other", "Home"));
    }

    @Test
    public void bssidMatchingToleratesOemPlaceholders() {
        assertTrue(AbstractWifiFragment.bssidMatchesTarget(null, "AA:BB"));
        assertTrue(AbstractWifiFragment.bssidMatchesTarget("02:00:00:00:00:00", "AA:BB"));
        assertTrue(AbstractWifiFragment.bssidMatchesTarget("aa:bb", "AA:BB"));
        assertFalse(AbstractWifiFragment.bssidMatchesTarget("CC:DD", "AA:BB"));
    }
}
