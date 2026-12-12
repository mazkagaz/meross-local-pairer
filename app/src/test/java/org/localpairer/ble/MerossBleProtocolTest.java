package org.localpairer.ble;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MerossBleProtocolTest {
    @Test
    public void md5MatchesTheStandardVector() {
        assertEquals("5d41402abc4b2a76b9719d911017c592",
                MerossBleProtocol.md5Hex("hello"));
    }

    @Test
    public void packetCarriesTheBleHeader() throws Exception {
        JSONObject payload = new JSONObject().put("value", 1);
        JSONObject packet = MerossBleProtocol.packet(
                "Appliance.Control.ToggleX", "SET", payload);
        JSONObject header = packet.getJSONObject("header");

        assertEquals("", header.getString("from"));
        assertEquals("SET", header.getString("method"));
        assertEquals("Appliance.Control.ToggleX",
                header.getString("namespace"));
        assertEquals(1, header.getInt("payloadVersion"));
        assertEquals("AndroidLocal", header.getString("triggerSrc"));
        assertEquals(32, header.getString("messageId").length());
        assertEquals(32, header.getString("sign").length());
        assertEquals(1, packet.getJSONObject("payload").getInt("value"));
    }

    @Test
    public void nullPayloadBecomesAnEmptyObject() throws Exception {
        JSONObject packet = MerossBleProtocol.packet(
                "Appliance.System.All", "GET", null);
        assertNotNull(packet.getJSONObject("payload"));
    }

    @Test
    public void wifiPasswordEncryptionIsDeterministicAndBase64() {
        String first = MerossBleProtocol.encryptWifiPassword(
                "secret", "WPA2", "uuid", "AA:BB");
        String second = MerossBleProtocol.encryptWifiPassword(
                "secret", "WPA2", "uuid", "AA:BB");
        String other = MerossBleProtocol.encryptWifiPassword(
                "secret", "WPA", "uuid", "AA:BB");

        assertEquals(first, second);
        assertFalse(first.equals(other));
        assertTrue(first.matches("^[A-Za-z0-9+/]+=*$"));
    }

    @Test
    public void parsesWifiEntriesAndSkipsEmptySsids() throws Exception {
        JSONArray wifiList = new JSONArray();
        wifiList.put(new JSONObject()
                .put("ssid", java.util.Base64.getEncoder().encodeToString(
                        "Home".getBytes(StandardCharsets.UTF_8)))
                .put("bssid", "AA:BB:CC:DD:EE:FF")
                .put("channel", 6)
                .put("signal", -42)
                .put("encryption", 2)
                .put("cipher", 3));
        wifiList.put(new JSONObject()
                .put("ssid", "")
                .put("bssid", "00:00:00:00:00:00")
                .put("channel", 1)
                .put("encryption", 0)
                .put("cipher", 0));

        List<MerossBleProtocol.WifiEntry> entries =
                MerossBleProtocol.parseWifiList(
                        new JSONObject().put("wifiList", wifiList));

        assertEquals(1, entries.size());
        assertEquals("Home", entries.get(0).ssid);
        assertEquals(6, entries.get(0).channel);
        assertEquals(-42, entries.get(0).signal);
    }

    @Test
    public void sixEntryCapturePreservesOrderAndSecurityFields() throws Exception {
        String[] ssids = {"Home1", "Home2", "Home3", "Home4", "Home5", "Home6"};
        int[] channels = {11, 11, 1, 6, 6, 6};
        int[] encryptions = {6, 6, 13, 6, 8, 6};
        int[] ciphers = {3, 3, 6, 3, 4, 3};
        JSONArray wifiList = new JSONArray();
        for (int i = 0; i < ssids.length; i++) {
            wifiList.put(new JSONObject()
                    .put("ssid", java.util.Base64.getEncoder().encodeToString(
                            ssids[i].getBytes(StandardCharsets.UTF_8)))
                    .put("bssid", "AA:BB:CC:DD:EE:" + String.format("%02X", i))
                    .put("channel", channels[i])
                    .put("signal", i == 2 ? 99 : 100 - i)
                    .put("encryption", encryptions[i])
                    .put("cipher", ciphers[i]));
        }

        List<MerossBleProtocol.WifiEntry> entries =
                MerossBleProtocol.parseWifiList(
                        new JSONObject().put("wifiList", wifiList));

        assertEquals(6, entries.size());
        for (int i = 0; i < ssids.length; i++) {
            assertEquals(ssids[i], entries.get(i).ssid);
            assertEquals(channels[i], entries.get(i).channel);
            assertEquals(encryptions[i], entries.get(i).encryption);
            assertEquals(ciphers[i], entries.get(i).cipher);
        }
        assertEquals(99, entries.get(2).signal);
    }

    @Test
    public void wifiEntryBuildsTheExpectedPayload() throws Exception {
        MerossBleProtocol.WifiEntry entry = new MerossBleProtocol.WifiEntry(
                "Home", "AA:BB", 6, -40, 2, 3);
        JSONObject payload = entry.toPayload("ciphertext");
        assertEquals("AA:BB", payload.getString("bssid"));
        assertEquals(6, payload.getInt("channel"));
        assertEquals(2, payload.getInt("encryption"));
        assertEquals(3, payload.getInt("cipher"));
        assertEquals("ciphertext", payload.getString("password"));
        assertEquals("Home", new String(java.util.Base64.getDecoder().decode(
                payload.getString("ssid")), StandardCharsets.UTF_8));
    }
}
