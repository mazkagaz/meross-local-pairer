package org.localpairer.ui.fragments.pair;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ConfigureMqttFragmentTest {
    @Test
    public void apiPinTakesPrecedenceOverTheMqttPin() {
        assertEquals("api", ConfigureMqttFragment.resolveExpectedPin("api", "mqtt"));
        assertEquals("mqtt", ConfigureMqttFragment.resolveExpectedPin(null, "mqtt"));
        assertNull(ConfigureMqttFragment.resolveExpectedPin(null, null));
    }
}
