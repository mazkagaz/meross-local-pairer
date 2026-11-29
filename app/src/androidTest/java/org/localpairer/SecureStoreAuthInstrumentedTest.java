package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class SecureStoreAuthInstrumentedTest {
    @After
    public void tearDown() {
        BiometricLock.unlock();
    }

    @Test
    public void secureStoreIsUnavailableWhileLocked() {
        Context context = ApplicationProvider.getApplicationContext();
        BiometricLock.lock();
        assertNull(SecureStore.get(context, "token"));
        assertFalse(SecureStore.put(context, "token", "secret"));
    }
}
