package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PairingLogTest {
    private static final String SSID = "HomeNet";
    private static final String BSSID = "AA:BB:CC:DD:EE:01";
    private static final String UUID = "mss110test00000000000000000000h2";

    @Before
    public void setUp() {
        PairingLog.setEnabled(false);
        PairingLog.clear();
        ShadowLog.clear();
    }

    @After
    public void tearDown() {
        PairingLog.setEnabled(false);
        PairingLog.clear();
        ShadowLog.clear();
    }

    @Test
    public void legacyRedactionHandlesFreeText() {
        String line = "wifi selected ssid=" + SSID + " bssid=" + BSSID
                + " uuid=" + UUID + " url=https://broker.example/path"
                + " from 192.168.1.20";

        String redacted = PairingLog.redact(line);

        assertTrue(redacted.contains("ssid=<redacted>"));
        assertFalse(redacted.contains(SSID));
        assertFalse(redacted.contains(BSSID));
        assertFalse(redacted.contains(UUID));
        assertFalse(redacted.contains("broker.example"));
        assertFalse(redacted.contains("192.168.1.20"));
    }

    @Test
    public void sanitizerKeepsHarmlessContext() {
        assertEquals("wifi connected", PairingLog.redact("wifi connected"));
        assertTrue(PairingLog.redact("firmware 4.0.4 online")
                .contains("firmware 4.0.4 online"));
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

    @Test
    public void structuredEventNeverRetainsRawIdentifiers() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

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
        // A BSSID is fully tokenized, including its OUI.
        assertFalse(dump.contains("AA:BB:CC"));
    }

    @Test
    public void sameValueUsesTheSameTokenWithinASession() {
        String first = PairingLog.sensitive(PairingLog.SensitiveKind.SSID, SSID).safe();
        String second = PairingLog.sensitive(PairingLog.SensitiveKind.SSID, SSID).safe();
        String other = PairingLog.sensitive(PairingLog.SensitiveKind.SSID, "OtherNet").safe();

        assertEquals(first, second);
        assertNotEquals(first, other);
    }

    @Test
    public void differentKindsDoNotShareTokens() {
        String ssidToken = PairingLog.sensitive(
                PairingLog.SensitiveKind.SSID, SSID).safe();
        String hostToken = PairingLog.sensitive(
                PairingLog.SensitiveKind.HOST, SSID).safe();

        assertNotEquals(ssidToken, hostToken);
    }

    @Test
    public void clearRotatesTheSessionSalt() {
        String before = PairingLog.sensitive(
                PairingLog.SensitiveKind.SSID, SSID).safe();
        PairingLog.clear();
        String after = PairingLog.sensitive(
                PairingLog.SensitiveKind.SSID, SSID).safe();

        assertNotEquals(before, after);
    }

    @Test
    public void logcatIsRawOnlyInTheLocalDevVariant() {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        ShadowLog.clear();

        PairingLog.event("wifi", "selected")
                .sensitive("ssid", PairingLog.SensitiveKind.SSID, SSID)
                .sensitive("bssid", PairingLog.SensitiveKind.BSSID, BSSID)
                .log();

        String logcat = logcatFor("MerossPairing");
        String dump = PairingLog.dump();
        if (BuildConfig.RAW_PAIRING_LOGS) {
            assertTrue(logcat.contains(SSID));
            assertTrue(logcat.contains(BSSID));
            assertFalse(logcat.contains("ssid=t:"));
        } else {
            assertFalse(logcat.contains(SSID));
            assertFalse(logcat.contains(BSSID));
            assertTrue(logcat.contains("ssid=t:"));
        }
        // The copyable log is sanitized in every variant.
        assertFalse(dump.contains(SSID));
        assertFalse(dump.contains(BSSID));
        assertTrue(dump.contains("ssid=t:"));
    }

    @Test
    public void payloadSummaryKeepsDiagnosticFieldsWithoutRawValues() throws Exception {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        JSONObject payload = new JSONObject(
                "{\"system\":{\"hardware\":{\"type\":\"mss110\","
                        + "\"uuid\":\"u-12345678-1234-1234-1234-123456789abc\","
                        + "\"macAddress\":\"AA:BB:CC:DD:EE:02\"},"
                        + "\"firmware\":{\"version\":\"4.0.4\"}},"
                        + "\"wifi\":{\"ssid\":\"HomeNet\"}}");

        PairingLog.event("ble", "packet")
                .field("namespace", "Appliance.System.All")
                .payload(payload)
                .log();

        String dump = PairingLog.dump();
        assertTrue(dump.contains("type=mss110"));
        assertTrue(dump.contains("version=4.0.4"));
        assertFalse(dump.contains("HomeNet"));
        assertFalse(dump.contains("AA:BB:CC:DD:EE:02"));
        assertFalse(dump.contains("12345678-1234-1234-1234-123456789abc"));
        assertTrue(dump.contains("ssid:string"));
    }

    @Test
    public void unparsedPayloadDoesNotLeakItsContent() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.event("ble", "packet")
                .payload("{\"ssid\":\"" + SSID + "\", broken")
                .log();

        String dump = PairingLog.dump();
        assertFalse(dump.contains(SSID));
        assertTrue(dump.contains("unparsed bytes="));
    }

    @Test
    public void errorMessagesAreSanitized() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.event("pairing", "error")
                .error(new IllegalStateException(
                        "failed https://broker.example/x from 192.168.1.20 for "
                                + BSSID + " user " + UUID + " token=secret"))
                .log();

        String dump = PairingLog.dump();
        assertFalse(dump.contains("broker.example"));
        assertFalse(dump.contains("192.168.1.20"));
        assertFalse(dump.contains(BSSID));
        assertFalse(dump.contains(UUID));
        assertFalse(dump.contains("secret"));
        assertTrue(dump.contains("error=IllegalStateException"));
    }

    @Test
    public void exceptionDetailsAreSanitizedOutsideTheDevVariant() {
        ShadowLog.clear();

        PairingLog.logException("MerossPairing", "failure",
                new IllegalStateException(
                        "https://broker.example/x 192.168.1.20"));

        String logcat = logcatFor("MerossPairing");
        if (BuildConfig.RAW_PAIRING_LOGS) {
            assertTrue(logcat.contains("https://broker.example/x"));
        } else {
            assertFalse(logcat.contains("broker.example"));
            assertFalse(logcat.contains("192.168.1.20"));
        }
    }

    @Test
    public void exceptionAndWarningLinesAreRetainedInTheCopiedLog() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.logException("Pairing", "http failure",
                new IllegalStateException("https://broker.example 192.168.1.20"));
        PairingLog.logWarning("MerossBleClient", "packet assembly failed",
                new RuntimeException("ssid=" + SSID));

        String dump = PairingLog.dump();
        assertTrue(dump.contains("http failure"));
        assertTrue(dump.contains("IllegalStateException"));
        assertTrue(dump.contains("packet assembly failed"));
        assertFalse(dump.contains("broker.example"));
        assertFalse(dump.contains("192.168.1.20"));
        assertFalse(dump.contains(SSID));
    }

    @Test
    public void sanitizerHandlesRemainingSensitiveShapes() {
        String text = "mail=user@example.com v6=2001:db8:0:0:0:0:0:1 "
                + "name: " + SSID + " host: broker.example "
                + "UnknownHostException: missing.example "
                + "Invalid broker address: broker.local\r\nnext";

        String sanitized = PairingLog.sanitizeText(text);

        assertFalse(sanitized.contains("user@example.com"));
        assertFalse(sanitized.contains("2001:db8:0:0:0:0:0:1"));
        assertFalse(sanitized.contains(SSID));
        assertFalse(sanitized.contains("broker.example"));
        assertFalse(sanitized.contains("missing.example"));
        assertFalse(sanitized.contains("broker.local"));
        assertFalse(sanitized.contains("\r"));
        assertFalse(sanitized.contains("\n"));
        assertTrue(sanitized.contains("next"));
    }

    @Test
    public void payloadSummaryHandlesArraysScalarsAndNulls() throws Exception {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        JSONArray wifiList = new JSONArray()
                .put(new JSONObject().put("ssid", SSID))
                .put(new JSONObject().put("ssid", "OtherNet"));
        JSONObject payload = new JSONObject()
                .put("wifiList", wifiList)
                .put("count", 2)
                .put("online", true)
                .put("nothing", JSONObject.NULL);

        PairingLog.event("ble", "packet").payload(payload).log();

        String dump = PairingLog.dump();
        assertTrue(dump.contains("wifiList[2]"));
        assertTrue(dump.contains("count:number"));
        assertTrue(dump.contains("online=true"));
        assertTrue(dump.contains("nothing:null"));
        assertFalse(dump.contains(SSID));
        assertFalse(dump.contains("OtherNet"));
    }

    @Test
    public void payloadStringOverloadHandlesNullAndValidJson() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.event("ble", "valid")
                .payload("{\"model\":\"mss110\"}")
                .log();
        PairingLog.event("ble", "null json").payload((String) null).log();
        PairingLog.event("ble", "null object").payload((JSONObject) null).log();

        String dump = PairingLog.dump();
        assertTrue(dump.contains("model=mss110"));
        assertTrue(dump.contains("null json"));
        assertTrue(dump.contains("null object"));
        assertTrue(dump.contains("payload=null"));
    }

    @Test
    public void tokenHandlesNullAndEmptyValues() {
        assertEquals("t:none", PairingLog.token(PairingLog.SensitiveKind.SSID, null));
        assertEquals("t:none", PairingLog.token(PairingLog.SensitiveKind.SSID, ""));
        assertTrue(PairingLog.token(null, "value").startsWith("t:"));
        assertTrue(PairingLog.sensitive(PairingLog.SensitiveKind.SSID, null)
                .raw().isEmpty());
    }

    @Test
    public void nullFieldsAndDisabledCaptureAreSafe() {
        PairingLog.setEnabled(false);
        PairingLog.clear();
        PairingLog.event(null, null)
                .field(null, null)
                .fieldExact(null, "a b")
                .sensitive("missing", PairingLog.SensitiveKind.SSID, null)
                .error(null)
                .log();
        PairingLog.logException("Pairing", "disabled", new RuntimeException("keep"));
        PairingLog.logWarning("Pairing", "disabled warning", null);

        assertFalse(PairingLog.isEnabled());
        assertFalse(PairingLog.dump().contains("disabled"));
        assertFalse(PairingLog.dump().contains("a b"));
    }

    @Test
    public void eventWithNullAreaAndMessageStillRenders() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.event(null, null).log();

        assertTrue(PairingLog.dump().contains("[]"));
    }

    @Test
    public void nullLegacyMessagesAndExactValuesAreSafe() {
        PairingLog.setEnabled(true);
        PairingLog.clear();

        PairingLog.log(null, null);
        PairingLog.event("edge", "exact null")
                .fieldExact("nullValue", null)
                .log();
        PairingLog.event("edge", "deep")
                .payload("{\"l1\":{\"l2\":{\"l3\":{\"l4\":{\"secret\":\"x\"}}}}}")
                .log();
        PairingLog.event("edge", "types")
                .payload("{\"flag\":true,\"list\":[1,2],\"text\":\"ok\"}")
                .log();

        assertEquals("", PairingLog.sanitizeText(null));
        String dump = PairingLog.dump();
        assertTrue(dump.contains("nullValue="));
        assertTrue(dump.contains("..."));
        assertTrue(dump.contains("flag:boolean"));
        assertTrue(dump.contains("list[2]"));
        assertTrue(dump.contains("text:string"));
        assertFalse(dump.contains("\"secret\""));
    }

    @Test
    public void copiedLogIsBounded() {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        for (int i = 0; i < 2005; i++) {
            PairingLog.log("app", "line-" + i);
        }

        String dump = PairingLog.dump();
        assertFalse(dump.contains("line-0\n"));
        assertTrue(dump.contains("line-2004"));
    }

    @Test
    public void exactFieldsPreservePublicDiagnostics() {
        PairingLog.setEnabled(true);
        PairingLog.clear();
        String fingerprint = "0123456789abcdef0123456789abcdef"
                + "0123456789abcdef0123456789abcdef";

        PairingLog.event("tls", "pinned")
                .fieldExact("sha256", fingerprint)
                .log();

        assertTrue(PairingLog.dump().contains("sha256=" + fingerprint));
    }

    private static String logcatFor(String tag) {
        StringBuilder builder = new StringBuilder();
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            if (tag.equals(item.tag)) {
                builder.append(item.msg).append('\n');
            }
        }
        return builder.toString();
    }
}
