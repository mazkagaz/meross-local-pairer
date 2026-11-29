package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AndroidUtilsTest {
    @Test
    public void baseUrlValidationAcceptsHttpHttpsHostAndPort() {
        assertTrue(AndroidUtils.validateBaseUrl("http://broker.local"));
        assertTrue(AndroidUtils.validateBaseUrl("https://broker.local:2004"));
        assertTrue(AndroidUtils.validateBaseUrl("https://192.168.1.10:2004"));
        assertFalse(AndroidUtils.validateBaseUrl("broker.local"));
        assertFalse(AndroidUtils.validateBaseUrl("ftp://broker.local"));
        assertFalse(AndroidUtils.validateBaseUrl("https://broker.local/path"));
    }
}
