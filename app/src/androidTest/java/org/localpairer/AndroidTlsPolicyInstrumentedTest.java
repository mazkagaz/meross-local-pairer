package org.localpairer;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Test;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

import javax.net.ssl.X509TrustManager;

import okhttp3.tls.HeldCertificate;

public class AndroidTlsPolicyInstrumentedTest {
    private static final String URL = "https://broker.local:2004";

    @After
    public void tearDown() {
        AndroidTlsPolicy.clearPin(
                ApplicationProvider.getApplicationContext(), URL);
    }

    @Test
    public void trustManagerAcceptsThePinAndRejectsAChangedCertificate() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        HeldCertificate pinned = new HeldCertificate.Builder()
                .addSubjectAlternativeName("broker.local")
                .build();
        HeldCertificate changed = new HeldCertificate.Builder()
                .addSubjectAlternativeName("broker.local")
                .build();
        X509TrustManager trustManager =
                new AndroidTlsPolicy(context).trustManagerFor(URL);

        trustManager.checkServerTrusted(
                new X509Certificate[]{pinned.certificate()}, "RSA");
        trustManager.checkServerTrusted(
                new X509Certificate[]{pinned.certificate()}, "RSA");
        try {
            trustManager.checkServerTrusted(
                    new X509Certificate[]{changed.certificate()}, "RSA");
            fail("A changed certificate must be rejected");
        } catch (CertificateException expected) {
            assertTrue(expected.getMessage().contains(AndroidTlsPolicy.PIN_MISMATCH));
        }
    }
}
