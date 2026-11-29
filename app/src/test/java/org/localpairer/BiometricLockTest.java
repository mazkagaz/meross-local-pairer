package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BiometricLockTest {
    @Test
    public void lockAndUnlockToggleTheGate() {
        BiometricLock.unlock();
        assertFalse(BiometricLock.isLockedForTest());
        BiometricLock.lock();
        assertTrue(BiometricLock.isLockedForTest());
        BiometricLock.unlock();
    }
}
