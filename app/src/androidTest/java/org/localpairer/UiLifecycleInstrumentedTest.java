package org.localpairer;

import static org.junit.Assert.assertFalse;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class UiLifecycleInstrumentedTest {
    @Test
    public void nullFragmentIsRejected() {
        assertFalse(UiLifecycle.isAlive(null));
    }
}
