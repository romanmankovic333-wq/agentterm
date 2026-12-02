package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import fi.iki.elonen.NanoHTTPD;

/**
 * End-to-end checks for the UI server: authentication, proxying and streaming.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class UiServerIntegrationTest {

    private FakeUpstream upstream;
    private UiServer server;
    private UiAuth auth;

    @Before
    public void setUp() throws Exception {
        upstream = new FakeUpstream();
        upstream.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
        auth = new UiAuth("testpass");
        ServiceConfig config = new ServiceConfig(upstream.getListeningPort(), "upstreampass");
        server = new UiServer(new NoAssets(), () -> config, auth, 0);
        server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false);
    }

    @After
    public void tearDown() {
        if (server != null) server.stop();
        if (upstream != null) upstream.stop();
    }

    @Test
    public void rejectsRequestsWithoutAuth() throws Exception {
        HttpURLConnection connection = open("/health", null, null);
        assertEquals(401, connection.getResponseCode());
        assertNotNull(connection.getHeaderField("WWW-Authenticate"));
    }

    @Test
    public void acceptsRequestsWithAuth() throws Exception {
        HttpURLConnection connection = open("/health", auth.authHeader(), null);
        assertEquals(200, connection.getResponseCode());
    }

    @Test
    public void rejectsForeignOrigin() throws Exception {
        int port = server.getListeningPort();
        try (Socket socket = new Socket("127.0.0.1", port)) {
            OutputStream out = socket.getOutputStream();
            String request = "GET /health HTTP/1.1\r\n"
                + "Host: 127.0.0.1:" + port + "\r\n"
                + "Authorization: " + auth.authHeader() + "\r\n"
                + "Origin: http://evil.example\r\n"
                + "Connection: close\r\n\r\n";
            out.write(request.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            String response = read(socket.getInputStream());
            assertTrue("expected 403, got: " + firstLine(response), response.startsWith("HTTP/1.1 403"));
        }
    }

    private static String firstLine(String response) {
        int end = response.indexOf('\n');
        return end < 0 ? response : response.substring(0, end).trim();
    }

    @Test
    public void proxiesToUpstreamWithItsOwnPassword() throws Exception {
        HttpURLConnection connection = open("/api/echo", auth.authHeader(), null);
        assertEquals(200, connection.getResponseCode());
        assertEquals("echo", read(connection.getInputStream()));
        assertEquals(new ServiceConfig(0, "upstreampass").authHeader(), upstream.lastAuth.get());
    }

    @Test
    public void streamsWholeUpstreamBody() throws Exception {
        HttpURLConnection connection = open("/api/event", auth.authHeader(), null);
        assertEquals(200, connection.getResponseCode());
        String body = read(connection.getInputStream());
        assertTrue("missing first chunk: " + body, body.contains("one"));
        assertTrue("missing second chunk: " + body, body.contains("two"));
    }

    private HttpURLConnection open(String path, String authorization, String origin) throws Exception {
        URL url = new URL("http://127.0.0.1:" + server.getListeningPort() + path);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(5000);
        if (authorization != null) connection.setRequestProperty("Authorization", authorization);
        if (origin != null) connection.setRequestProperty("Origin", origin);
        return connection;
    }

    private static String read(InputStream in) throws IOException {
        StringBuilder text = new StringBuilder();
        byte[] buffer = new byte[1024];
        int count;
        while ((count = in.read(buffer)) != -1) {
            text.append(new String(buffer, 0, count, StandardCharsets.UTF_8));
        }
        return text.toString();
    }

    private static final class NoAssets implements AssetSource {
        @Override
        public boolean exists(String path) {
            return false;
        }

        @Override
        public InputStream open(String path) {
            return new ByteArrayInputStream(new byte[0]);
        }
    }

    private static final class FakeUpstream extends NanoHTTPD {

        final AtomicReference<String> lastAuth = new AtomicReference<>();

        FakeUpstream() {
            super("127.0.0.1", 0);
        }

        @Override
        public Response serve(IHTTPSession session) {
            for (Map.Entry<String, String> entry : session.getHeaders().entrySet()) {
                if (entry.getKey().equalsIgnoreCase("authorization")) {
                    lastAuth.set(entry.getValue());
                }
            }
            if (session.getUri().equals("/api/event")) {
                return newChunkedResponse(Response.Status.OK, "text/event-stream", new TwoChunkStream());
            }
            return newFixedLengthResponse(Response.Status.OK, "text/plain", "echo");
        }
    }

    /** Emits two chunks with a pause so the proxy cannot collapse them by accident. */
    private static final class TwoChunkStream extends InputStream {

        private final byte[][] chunks = {"one\n".getBytes(StandardCharsets.UTF_8),
            "two\n".getBytes(StandardCharsets.UTF_8)};
        private int index;
        private int offset;

        @Override
        public int read() throws IOException {
            if (index >= chunks.length) return -1;
            if (offset >= chunks[index].length) {
                index++;
                offset = 0;
                if (index >= chunks.length) return -1;
                sleep();
            }
            return chunks[index][offset++] & 0xff;
        }

        private static void sleep() {
            try {
                Thread.sleep(30);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
