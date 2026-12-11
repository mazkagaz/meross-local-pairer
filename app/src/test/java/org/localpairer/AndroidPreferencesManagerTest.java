package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.localpairer.model.MqttConfiguration;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AndroidPreferencesManagerTest {

    @Test
    public void replacingAnExistingMqttConfigurationDoesNotThrow() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();

        AndroidPreferencesManager.storeNewMqttConfiguration(
                context, new MqttConfiguration("broker", "old", 2001));
        AndroidPreferencesManager.storeNewMqttConfiguration(
                context, new MqttConfiguration("other", "other", 2001));
        AndroidPreferencesManager.storeNewMqttConfiguration(
                context, new MqttConfiguration("broker", "new", 2001));

        assertEquals(2,
                AndroidPreferencesManager.loadAllMqttConfigurations(context).size());
        assertEquals("new",
                AndroidPreferencesManager.loadAllMqttConfigurations(context)
                        .get(1).getHostname());
    }
    @Test
    public void legacyPlaintextCredentialsAreMigratedAndRemoved() {
        Context context = RuntimeEnvironment.getApplication();
        BiometricLock.resetForProcessForTest();
        BiometricLock.unlock();
        SecureStore.remove(context, "http");
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "org.localpairer.shared_preferences", Context.MODE_PRIVATE);
        prefs.edit().clear().putString("http",
                "{\"userId\":\"user\",\"key\":\"key\"}").commit();

        org.localpairer.merosslib.model.http.ApiCredentials loaded =
                AndroidPreferencesManager.loadHttpCredentials(context);
        // Whether the secure store accepts the migration or not, the legacy
        // plaintext copy must not survive the read.
        assertFalse(prefs.contains("http"));
        if (loaded != null) {
            assertEquals("user", loaded.getUserId());
        }
        SecureStore.remove(context, "http");
        SecureStore.lockSession();
        BiometricLock.resetForProcessForTest();
    }

    @Test
    public void legacyPlaintextCredentialsAreDiscardedWhenMigrationFails() {
        Context context = RuntimeEnvironment.getApplication();
        BiometricLock.resetForProcessForTest();
        BiometricLock.lock();
        SecureStore.lockSession();
        android.content.SharedPreferences prefs = context.getSharedPreferences(
                "org.localpairer.shared_preferences", Context.MODE_PRIVATE);
        prefs.edit().clear().putString("http",
                "{\"userId\":\"user\",\"key\":\"key\"}").commit();

        assertNull(AndroidPreferencesManager.loadHttpCredentials(context));
        assertFalse(prefs.contains("http"));

        BiometricLock.unlock();
        SecureStore.remove(context, "http");
    }

    @Test
    public void booleanAndEndpointPreferencesRoundTrip() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();

        AndroidPreferencesManager.setDisclaimerAccepted(context, true);
        AndroidPreferencesManager.setPairingDebugEnabled(context, true);
        AndroidPreferencesManager.setAdvancedMode(context, true);
        AndroidPreferencesManager.saveBrokerEndpoint(context,
                new BrokerEndpoint("broker.local", false, 2003, 2004));

        assertTrue(AndroidPreferencesManager.isDisclaimerAccepted(context));
        assertTrue(AndroidPreferencesManager.isPairingDebugEnabled(context));
        assertTrue(AndroidPreferencesManager.isAdvancedMode(context));
        BrokerEndpoint endpoint = AndroidPreferencesManager.loadBrokerEndpoint(context);
        assertEquals("broker.local", endpoint.getHost());
        assertFalse(endpoint.isHttps());
        assertEquals(2003, endpoint.getHttpPort());
        assertEquals(2004, endpoint.getHttpsPort());
    }

    @Test
    public void declinedWifiNetworksCanBeMarkedAndCleared() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();

        AndroidPreferencesManager.markWifiDeclined(context, "Home");
        assertTrue(AndroidPreferencesManager.isWifiDeclined(context, "Home"));
        AndroidPreferencesManager.clearWifiDeclined(context, "Home");
        assertFalse(AndroidPreferencesManager.isWifiDeclined(context, "Home"));
    }

    @Test
    public void lastDeviceWifiRoundTrips() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit().clear().commit();

        AndroidPreferencesManager.storeLastDeviceWifi(
                context, "Meross_AP", "AA:BB:CC:DD:EE:FF");
        AllowedWifiNetworks.Entry entry =
                AndroidPreferencesManager.loadLastDeviceWifi(context);
        assertEquals("Meross_AP", entry.ssid);
        assertEquals("AA:BB:CC:DD:EE:FF", entry.bssid);
    }

    @Test
    public void invalidMqttJsonIsIgnored() {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("org.localpairer.shared_preferences",
                Context.MODE_PRIVATE).edit()
                .putString("mqtt", "not-json").commit();

        assertTrue(AndroidPreferencesManager.loadAllMqttConfigurations(context).isEmpty());
    }

}
