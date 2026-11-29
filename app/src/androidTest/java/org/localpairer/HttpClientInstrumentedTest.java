package org.localpairer;

import org.junit.After;
import org.junit.Test;
import org.localpairer.merosslib.MerossHttpClient;
import org.localpairer.merosslib.TlsPolicy;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.tls.HandshakeCertificates;
import okhttp3.tls.HeldCertificate;

import static org.junit.Assert.assertEquals;

public class HttpClientInstrumentedTest {

    private final MockWebServer server = new MockWebServer();

    @After
    public void tearDown() throws Exception {
        MerossHttpClient.setTlsPolicy(null);
        server.shutdown();
    }

    @Test
    public void loginAndListDevicesOverPinnedHttps() throws Exception {
        HeldCertificate certificate = new HeldCertificate.Builder()
                .addSubjectAlternativeName("localhost")
                .build();
        HandshakeCertificates certificates = new HandshakeCertificates.Builder()
                .heldCertificate(certificate)
                .addTrustedCertificate(certificate.certificate())
                .build();
        server.useHttps(certificates.sslSocketFactory(), false);
        server.enqueue(new MockResponse().setBody(
                "{\"apiStatus\":\"0\",\"data\":{\"token\":\"token\","
                        + "\"key\":\"key\",\"userid\":\"user\",\"email\":\"a@b.c\"}}"));
        server.enqueue(new MockResponse().setBody("{\"apiStatus\":\"0\",\"data\":[]}"));
        server.start();

        MerossHttpClient.setTlsPolicy(new TlsPolicy() {
            @Override
            public SSLSocketFactory socketFactoryFor(String url) {
                return certificates.sslSocketFactory();
            }

            @Override
            public X509TrustManager trustManagerFor(String url) {
                return certificates.trustManager();
            }

            @Override
            public HostnameVerifier hostnameVerifierFor(String url) {
                return (hostname, session) -> true;
            }
        });

        String baseUrl = server.url("/").toString();
        baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        MerossHttpClient client = new MerossHttpClient();
        client.login(baseUrl, "user", "password", null);
        assertEquals(0, client.listDevices().size());
    }
}
