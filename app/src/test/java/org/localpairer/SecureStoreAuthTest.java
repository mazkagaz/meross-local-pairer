package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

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
public class SecureStoreAuthTest {
    private Context context;

    @Before
    public void setUp() {
        context = RuntimeEnvironment.getApplication();
        BiometricLock.resetForProcessForTest();
        BiometricLock.lock();
    }

    @After
    public void tearDown() {
        BiometricLock.unlock();
    }

    @Test
    public void secureStoreRefusesReadsAndWritesWhileLocked() {
        assertNull(SecureStore.get(context, "token"));
        assertFalse(SecureStore.put(context, "token", "secret"));
    }
}
