package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.localpairer.ui.fragments.account.AccountFragment;
import org.localpairer.ui.fragments.login.LoginFragment;
import org.localpairer.ui.fragments.pair.ConfigureMqttFragment;
import org.localpairer.ui.fragments.pair.ExecutePairingFragment;

public class SecurityDecisionsInstrumentedTest {
    @Test
    public void securityDecisionsFollowTheExpectedPolicy() {
        assertTrue(BlePairActivity.needsNetworkPermission(false));
        assertFalse(BlePairActivity.needsNetworkPermission(true));
        assertFalse(AccountFragment.shouldLogoutOverNetwork(false));
        assertTrue(AccountFragment.shouldLogoutOverNetwork(true));
        assertEquals("api", ConfigureMqttFragment.resolveExpectedPin("api", "mqtt"));
        assertEquals("mqtt", ConfigureMqttFragment.resolveExpectedPin(null, "mqtt"));
        assertNull(ConfigureMqttFragment.resolveExpectedPin(null, null));
        assertTrue(LoginFragment.requiresCertificateConfirmation(null));
        assertFalse(LoginFragment.requiresCertificateConfirmation("sha256"));
        assertFalse(ExecutePairingFragment.wifiFailureMessage("HomeNetwork")
                .contains("HomeNetwork"));
    }
}
