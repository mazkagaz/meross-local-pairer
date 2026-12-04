package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class SecureStoreTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        BiometricLock.resetForProcessForTest();
        BiometricLock.unlock();
        SecureStore.remove(context, "test-secret");
        SecureStore.remove(context, "bad-secret");
    }

    @After
    public void tearDown() {
        SecureStore.remove(context, "test-secret");
        SecureStore.remove(context, "bad-secret");
        SecureStore.lockSession();
        BiometricLock.resetForProcessForTest();
    }

    @Test
    public void missingSecretIsReturnedAsNull() {
        assertNull(SecureStore.get(context, "test-secret"));
        SecureStore.remove(context, "test-secret");
    }

    @Test
    public void malformedStoredSecretIsIgnored() {
        context.getSharedPreferences("org.localpairer.secure_prefs_v3",
                Context.MODE_PRIVATE).edit()
                .putString("bad-secret", "not-an-encrypted-value").commit();

        assertNull(SecureStore.get(context, "bad-secret"));
    }

    @Test
    public void incompleteAuthenticationIsRejected() {
        assertFalse(SecureStore.completeAuthentication(context, null, null));
    }
}
