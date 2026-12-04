package org.localpairer.ble;

import static org.junit.Assert.assertEquals;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MerossBleClientFrameTest {
    @Test
    public void frameCarriesLengthJsonAndTrailer() throws Exception {
        JSONObject packet = new JSONObject().put("value", 7);
        byte[] json = packet.toString().getBytes(StandardCharsets.UTF_8);
        byte[] framed = MerossBleClient.frame(packet);

        assertEquals(0x55, framed[0] & 0xFF);
        assertEquals(0xAA, framed[1] & 0xFF);
        int length = ((framed[2] & 0xFF) << 8) | (framed[3] & 0xFF);
        assertEquals(json.length, length);
        assertEquals(json.length + 10, framed.length);
        assertEquals(0xAA, framed[framed.length - 2] & 0xFF);
        assertEquals(0x55, framed[framed.length - 1] & 0xFF);
    }

    @Test
    public void frameIsDeterministic() throws Exception {
        JSONObject packet = new JSONObject().put("channel", 0);
        assertEquals(new String(MerossBleClient.frame(packet), StandardCharsets.UTF_8),
                new String(MerossBleClient.frame(packet), StandardCharsets.UTF_8));
    }
}
