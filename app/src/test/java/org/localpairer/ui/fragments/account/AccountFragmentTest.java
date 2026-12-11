package org.localpairer.ui.fragments.account;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class AccountFragmentTest {
    @Test
    public void logoutUsesTheBrokerOnlyOnAnAllowedNetwork() {
        assertFalse(AccountFragment.shouldLogoutOverNetwork(false));
        assertTrue(AccountFragment.shouldLogoutOverNetwork(true));
    }
}
