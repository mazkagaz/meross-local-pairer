package org.localpairer.ui.fragments.pair;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ExecutePairingFragmentTest {
    @Test
    public void wifiFailureMessageDoesNotEchoTheSsid() {
        String message = ExecutePairingFragment.wifiFailureMessage("HomeNetwork");
        assertTrue(message.contains("requested Wi-Fi network"));
        assertFalse(message.contains("HomeNetwork"));
    }
}
