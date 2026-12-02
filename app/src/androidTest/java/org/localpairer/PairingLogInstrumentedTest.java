package org.localpairer;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class PairingLogInstrumentedTest {
    private static final String SSID = "HomeNet";
    private static final String BSSID = "AA:BB:CC:DD:EE:01";
    private static final String UUID = "12345678-1234-1234-1234-123456789abc";

    @Before
    public void setUp() {
        PairingLog.setEnabled(false);
        PairingLog.clear();
    }

    @After
    public void tearDown() {
        PairingLog.setEnabled(false);
        PairingLog.clear();
    }

    @Test
    public void copiedLogIsSanitizedOnDevice() {
        PairingLog.setEnabled(true);

        PairingLog.event("wifi", "selected")
                .sensitive("ssid", PairingLog.SensitiveKind.SSID, SSID)
                .sensitive("bssid", PairingLog.SensitiveKind.BSSID, BSSID)
                .sensitive("uuid", PairingLog.SensitiveKind.UUID, UUID)
                .log();

        String dump = PairingLog.dump();
        assertFalse(dump.contains(SSID));
        assertFalse(dump.contains(BSSID));
        assertFalse(dump.contains(UUID));
        assertTrue(dump.contains("ssid=t:"));
        assertTrue(dump.contains("bssid=t:"));
        assertTrue(dump.contains("uuid=t:"));
    }
}
