package org.localpairer.merosslib;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;

/**
 * Supplies the TLS trust settings used for HTTPS broker API calls.
 *
 * Implementations live in the app module because certificate pinning needs
 * persistent storage. merosslib only applies what the policy returns.
 */
public interface TlsPolicy {
    SSLSocketFactory socketFactoryFor(String url);

    /**
     * Trust manager matching {@link #socketFactoryFor(String)}. OkHttp 5
     * requires both objects when installing an SSL socket factory.
     */
    X509TrustManager trustManagerFor(String url);

    HostnameVerifier hostnameVerifierFor(String url);
}
