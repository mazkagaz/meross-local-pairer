package org.localpairer.merosslib;

import org.junit.After;
import org.junit.Test;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.tls.HandshakeCertificates;
import okhttp3.tls.HeldCertificate;

import static org.junit.Assert.assertEquals;

public class PinnedHttpsTest {
    private final MockWebServer server = new MockWebServer();

    @After
    public void tearDown() throws Exception {
        MerossHttpClient.setTlsPolicy(null);
        server.shutdown();
    }

    @Test
    public void pinnedHttpsClientTrustsOnlyTheProvidedCertificate() throws Exception {
        HeldCertificate cert = new HeldCertificate.Builder()
                .addSubjectAlternativeName("localhost").build();
        HandshakeCertificates certificates = new HandshakeCertificates.Builder()
                .heldCertificate(cert)
                .addTrustedCertificate(cert.certificate())
                .build();
        server.useHttps(certificates.sslSocketFactory(), false);
        server.enqueue(new MockResponse().setBody("{\"apiStatus\":\"0\",\"data\":"
                + "{\"token\":\"token\",\"key\":\"key\",\"userid\":\"user\","
                + "\"email\":\"a@b.c\"}}"));
        server.enqueue(new MockResponse().setBody("{\"apiStatus\":\"0\",\"data\":[]}"));
        server.start();
        MerossHttpClient.setTlsPolicy(new TlsPolicy() {
            public SSLSocketFactory socketFactoryFor(String url) {
                return certificates.sslSocketFactory();
            }
            public X509TrustManager trustManagerFor(String url) {
                return certificates.trustManager();
            }
            public HostnameVerifier hostnameVerifierFor(String url) {
                return (hostname, session) -> true;
            }
        });
        String base = server.url("/").toString().replaceAll("/$", "");
        MerossHttpClient client = new MerossHttpClient();
        client.login(base, "user", "password", null);
        assertEquals(0, client.listDevices().size());
    }
}
