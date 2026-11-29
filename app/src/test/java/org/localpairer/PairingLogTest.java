package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PairingLogTest {
    @Test
    public void copiedLogRedactsNetworkIdentifiers() {
        String line = "wifi selected ssid=Home bssid=AA:BB:CC:DD:EE:01 "
                + "uuid=20072954362882251h5448e1e927d636";

        String redacted = PairingLog.redact(line);

        assertTrue(redacted.contains("ssid=<redacted>"));
        assertFalse(redacted.contains("Home"));
        assertFalse(redacted.contains("AA:BB:CC:DD:EE:01"));
        assertFalse(redacted.contains("20072954362882251h5448e1e927d636"));
    }

    @Test
    public void copiedLogKeepsHarmlessContext() {
        assertTrue(PairingLog.redact("wifi connected")
                .contains("wifi connected"));
    }
    @Test
    public void enabledLogCanBeDumpedAndCleared() {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        PairingLog.log("app", "started");
        assertTrue(PairingLog.dump().contains("started"));
        PairingLog.clear();
        assertFalse(PairingLog.dump().contains("started"));
        PairingLog.setEnabled(false);
    }

}
