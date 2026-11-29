package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AllowedWifiNetworksTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences(
                "org.localpairer.shared_preferences", Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    @Test
    public void keepsSeveralAccessPointsForTheSameSsid() {
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:01");
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:02");

        List<AllowedWifiNetworks.Entry> entries = AllowedWifiNetworks.load(context);
        assertEquals(2, entries.size());
        assertTrue(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:01"));
        assertTrue(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:02"));
    }

    @Test
    public void bssidScopedEntryDoesNotFailOpenWithoutBssid() {
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:01");

        assertFalse(AllowedWifiNetworks.isAllowed(context, "Home", null));
        assertFalse(AllowedWifiNetworks.isAllowed(context, "Home", ""));
        assertFalse(AllowedWifiNetworks.isAllowed(
                context, "Home", "02:00:00:00:00:00"));
        assertFalse(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:02"));
    }

    @Test
    public void ssidOnlyEntryStillAllowsTheNetwork() {
        AllowedWifiNetworks.add(context, "Home", "");

        assertTrue(AllowedWifiNetworks.isAllowed(context, "Home", null));
        assertTrue(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:99"));
    }
    @Test
    public void removeOnlyDeletesTheMatchingAccessPoint() {
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:01");
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:02");

        AllowedWifiNetworks.remove(context,
                new AllowedWifiNetworks.Entry("Home", "AA:BB:CC:DD:EE:01"));

        assertFalse(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:01"));
        assertTrue(AllowedWifiNetworks.isAllowed(
                context, "Home", "AA:BB:CC:DD:EE:02"));
    }

    @Test
    public void duplicateEntryIsIgnored() {
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:01");
        AllowedWifiNetworks.add(context, "Home", "AA:BB:CC:DD:EE:01");
        assertEquals(1, AllowedWifiNetworks.load(context).size());
    }

}
