package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class BiometricLockInstrumentedTest {
    @Test
    public void gateCanBeLockedAndUnlocked() {
        BiometricLock.lock();
        assertTrue(BiometricLock.isLockedForTest());
        BiometricLock.unlock();
        assertFalse(BiometricLock.isLockedForTest());
    }
}
