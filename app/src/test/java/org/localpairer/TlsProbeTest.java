package org.localpairer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.ServerSocket;
import java.net.Socket;

public class TlsProbeTest {
    @Test
    public void fingerprintComparisonIsCaseInsensitiveAndRejectsNulls() {
        assertTrue(TlsProbe.matchesFingerprint("ABC", "abc"));
        assertFalse(TlsProbe.matchesFingerprint("ABC", "DEF"));
        assertFalse(TlsProbe.matchesFingerprint(null, "abc"));
        assertFalse(TlsProbe.matchesFingerprint("ABC", null));
    }

    @Test
    public void mqttConnAckIsRecognized() {
        assertTrue(TlsProbe.isMqttConnAck(0x20));
        assertTrue(TlsProbe.isMqttConnAck(0x21));
        assertFalse(TlsProbe.isMqttConnAck(0x16));
        assertFalse(TlsProbe.isMqttConnAck(-1));
    }

    @Test
    public void closedPortIsUnreachable() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        assertEquals(TlsProbe.Result.UNREACHABLE, TlsProbe.probe("127.0.0.1", port));
    }

    @Test
    public void plainTextServerIsNotTls() throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            Thread acceptor = new Thread(() -> {
                try (Socket socket = server.accept()) {
                    socket.getInputStream().read();
                } catch (Exception ignored) {
                }
            });
            acceptor.start();
            assertNotEquals(TlsProbe.Result.OK,
                    TlsProbe.probe("127.0.0.1", server.getLocalPort()));
            acceptor.join(2000);
        }
    }
}
