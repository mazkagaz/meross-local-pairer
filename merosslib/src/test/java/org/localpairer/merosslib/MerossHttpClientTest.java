package org.localpairer.merosslib;

import com.sun.net.httpserver.HttpServer;
import org.junit.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class MerossHttpClientTest {

    @Test
    public void loginAndListDevicesUseTheOkHttpClient() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/Auth/signIn", exchange -> respond(exchange,
                "{\"apiStatus\":\"0\",\"data\":{\"token\":\"token\","
                        + "\"key\":\"key\",\"userid\":\"user\",\"email\":\"a@b.c\"}}"));
        server.createContext("/v1/Device/devList", exchange -> respond(exchange,
                "{\"apiStatus\":\"0\",\"data\":[]}"));
        server.start();
        try {
            MerossHttpClient client = new MerossHttpClient();
            client.login("http://127.0.0.1:" + server.getAddress().getPort(),
                    "user", "password", null);

            List<?> devices = client.listDevices();
            assertEquals(0, devices.size());
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void malformedJsonDoesNotLeakAnInvalidDeviceList() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/Auth/signIn", exchange -> respond(exchange,
                "{\"apiStatus\":\"0\",\"data\":{\"token\":\"token\","
                        + "\"key\":\"key\",\"userid\":\"user\",\"email\":\"a@b.c\"}}"));
        server.createContext("/v1/Device/devList", exchange -> respond(exchange, "not json"));
        server.start();
        try {
            MerossHttpClient client = new MerossHttpClient();
            client.login("http://127.0.0.1:" + server.getAddress().getPort(),
                    "user", "password", null);
            try {
                client.listDevices();
                assertTrue("Expected a parsing failure", false);
            } catch (Exception expected) {
                assertTrue(expected.getMessage() == null
                        || !expected.getMessage().contains("token"));
            }
        } finally {
            server.stop(0);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body)
            throws java.io.IOException {
        exchange.getRequestBody().close();
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
