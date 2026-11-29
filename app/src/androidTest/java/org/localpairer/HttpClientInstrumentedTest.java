package org.localpairer;

import org.junit.Test;
import org.localpairer.merosslib.MerossHttpClient;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

import static org.junit.Assert.assertEquals;

public class HttpClientInstrumentedTest {

    @Test
    public void loginAndListDevicesOverHttp() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody(
                "{\"apiStatus\":\"0\",\"data\":{\"token\":\"token\","
                        + "\"key\":\"key\",\"userid\":\"user\",\"email\":\"a@b.c\"}}"));
        server.enqueue(new MockResponse().setBody("{\"apiStatus\":\"0\",\"data\":[]}"));
        server.start();
        try {
            String baseUrl = server.url("/").toString();
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
            MerossHttpClient client = new MerossHttpClient();
            client.login(baseUrl, "user", "password", null);
            assertEquals(0, client.listDevices().size());
        } finally {
            server.shutdown();
        }
    }
}
