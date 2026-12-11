package org.localpairer.ui.fragments.login;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class LoginFragmentTest {
    @Test
    public void manualHttpsLoginRequiresAConfirmedCertificate() {
        assertTrue(LoginFragment.requiresCertificateConfirmation(null));
        assertFalse(LoginFragment.requiresCertificateConfirmation("sha256"));
    }
}
