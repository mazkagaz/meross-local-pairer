package org.localpairer;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.KeyStore;
import java.security.cert.Certificate;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

import okhttp3.tls.HeldCertificate;

public class TlsProbeInstrumentedTest {
    @Test
    public void mqttConnAckIsAcceptedOverTls() throws Exception {
        assertEquals(TlsProbe.Result.OK,
                probeAgainst(new byte[]{0x20, 0x02, 0x00, 0x00}));
    }

    @Test
    public void tlsEndpointWithoutMqttIsRejected() throws Exception {
        assertEquals(TlsProbe.Result.NOT_MQTT,
                probeAgainst("HTTP".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
    }

    private static TlsProbe.Result probeAgainst(byte[] response) throws Exception {
        HeldCertificate certificate = new HeldCertificate.Builder()
                .addSubjectAlternativeName("localhost")
                .build();
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        keyStore.load(null, null);
        keyStore.setKeyEntry("server", certificate.keyPair().getPrivate(),
                new char[0], new Certificate[]{certificate.certificate()});
        KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(
                KeyManagerFactory.getDefaultAlgorithm());
        keyManagers.init(keyStore, new char[0]);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyManagers.getKeyManagers(), null, null);
        SSLServerSocket server = (SSLServerSocket)
                context.getServerSocketFactory().createServerSocket(0);
        Thread responder = new Thread(() -> {
            try (SSLSocket socket = (SSLSocket) server.accept()) {
                socket.setSoTimeout(3000);
                socket.startHandshake();
                InputStream input = socket.getInputStream();
                input.read(new byte[32]);
                OutputStream output = socket.getOutputStream();
                output.write(response);
                output.flush();
            } catch (Exception ignored) {
            }
        });
        responder.start();
        try {
            return TlsProbe.probe("127.0.0.1", server.getLocalPort());
        } finally {
            responder.join(3000);
            server.close();
        }
    }
}
