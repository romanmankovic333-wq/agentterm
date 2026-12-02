package com.termux.agent;

import android.util.Log;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoHTTPD.ResponseException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Serves the AgentTerm web UI from the APK assets and proxies /api/* to the
 * local OpenCode server, adding its basic-auth header. The password never
 * reaches the WebView.
 *
 * The server itself is protected with a separate random password. The WebView
 * gets it through {@code WebViewClient.onReceivedHttpAuthRequest}, so neither
 * password is available to JS or to other local apps.
 */
public class UiServer extends NanoHTTPD {

    private static final String LOG_TAG = "AgentTerm/UiServer";
    public static final int DEFAULT_PORT = 8787;
    static final long MAX_BODY_BYTES = 8L * 1024 * 1024;
    private static final int CONNECT_TIMEOUT_MS = 5_000;

    private final AssetSource assets;
    private final Upstream upstream;
    private final UiAuth auth;

    public interface Upstream {
        ServiceConfig get();
    }

    public UiServer(AssetSource assets, Upstream upstream, UiAuth auth, int port) {
        super("127.0.0.1", port);
        this.assets = assets;
        this.upstream = upstream;
        this.auth = auth;
    }

    public static Map<String, String> proxyHeaders(ServiceConfig cfg) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", cfg.authHeader());
        return headers;
    }

    public static String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".js") || path.endsWith(".mjs")) return "application/javascript";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    /** Maps a request URI to an asset path; unknown routes fall back to the SPA index. */
    public static String assetPath(String uri) {
        String path = uri;
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        if (path.startsWith("/assets/")) return path.substring(1);
        if (path.equals("/index.html")) return "index.html";
        return "index.html";
    }

    /** The server only accepts the loopback host it is bound to. */
    public static boolean isAllowedHost(String hostHeader) {
        if (hostHeader == null || hostHeader.isEmpty()) return false;
        String host = hostHeader.trim();
        int firstColon = host.indexOf(':');
        int lastColon = host.lastIndexOf(':');
        if (firstColon > 0 && firstColon == lastColon) {
            host = host.substring(0, firstColon);
        }
        return host.equals("127.0.0.1") || host.equals("localhost");
    }

    /**
     * Browser requests must come from the local UI origin. Requests without an
     * Origin header (native clients, WebView main frame) are allowed because the
     * Basic-auth check is the actual access control.
     */
    public static boolean isAllowedOrigin(String origin, int port) {
        if (origin == null || origin.isEmpty() || origin.equals("null")) return true;
        return origin.equals("http://127.0.0.1:" + port)
            || origin.equals("http://localhost:" + port);
    }

    private static String header(IHTTPSession session, String name) {
        for (Map.Entry<String, String> entry : session.getHeaders().entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) return entry.getValue();
        }
        return null;
    }

    private static Response withSecurityHeaders(Response response, boolean html) {
        response.addHeader("X-Content-Type-Options", "nosniff");
        response.addHeader("Referrer-Policy", "no-referrer");
        if (html) {
            response.addHeader("Content-Security-Policy",
                "default-src 'self'; connect-src 'self'; img-src 'self' data:; " +
                "style-src 'self' 'unsafe-inline'; script-src 'self'; object-src 'none'; " +
                "base-uri 'none'; frame-ancestors 'none'");
        }
        return response;
    }

    private static Response unauthorized() {
        Response response = newFixedLengthResponse(Response.Status.UNAUTHORIZED,
            "application/json", "{\"error\":\"unauthorized\"}");
        response.addHeader("WWW-Authenticate", "Basic realm=\"AgentTerm\"");
        return withSecurityHeaders(response, false);
    }

    private static Response forbidden() {
        return withSecurityHeaders(newFixedLengthResponse(Response.Status.FORBIDDEN,
            "application/json", "{\"error\":\"forbidden\"}"), false);
    }

    @Override
    public Response serve(IHTTPSession session) {
        if (!auth.verify(header(session, "authorization"))) {
            return unauthorized();
        }
        if (!isAllowedHost(header(session, "host"))) {
            return forbidden();
        }
        if (!isAllowedOrigin(header(session, "origin"), getListeningPort())) {
            return forbidden();
        }

        String uri = session.getUri();

        if (uri.equals("/health")) {
            return withSecurityHeaders(newFixedLengthResponse(Response.Status.OK,
                "application/json", "{\"ok\":true}"), false);
        }

        if (uri.startsWith("/api/")) {
            return proxy(session, uri);
        }

        String asset = assetPath(uri);
        try {
            if (!assets.exists(asset)) {
                return withSecurityHeaders(newFixedLengthResponse(Response.Status.NOT_FOUND,
                    "text/plain", "not found"), false);
            }
            InputStream in = assets.open(asset);
            String type = contentType(asset);
            return withSecurityHeaders(newChunkedResponse(Response.Status.OK, type, in),
                type.startsWith("text/html"));
        } catch (IOException e) {
            Log.e(LOG_TAG, "Asset failed: " + asset, e);
            return withSecurityHeaders(newFixedLengthResponse(Response.Status.INTERNAL_ERROR,
                "text/plain", "asset error"), false);
        }
    }

    private Response proxy(IHTTPSession session, String uri) {
        ServiceConfig cfg = upstream.get();
        if (cfg == null) {
            return withSecurityHeaders(newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE,
                "application/json", "{\"error\":\"opencode not running\"}"), false);
        }

        String contentLength = header(session, "content-length");
        if (contentLength != null) {
            try {
                if (Long.parseLong(contentLength) > MAX_BODY_BYTES) {
                    return withSecurityHeaders(newFixedLengthResponse(Response.Status.PAYLOAD_TOO_LARGE,
                        "application/json", "{\"error\":\"request body too large\"}"), false);
                }
            } catch (NumberFormatException ignored) {
                // Fall through; the parsed body length is checked below.
            }
        }

        HttpURLConnection connection = null;
        boolean returned = false;
        try {
            String target = cfg.baseUrl() + uri;
            if (session.getQueryParameterString() != null) {
                target += "?" + session.getQueryParameterString();
            }
            connection = (HttpURLConnection) new URL(target).openConnection();
            connection.setRequestMethod(session.getMethod().toString());
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(0); // SSE streams must not be cut off.
            connection.setRequestProperty("Authorization", cfg.authHeader());
            connection.setRequestProperty("Accept-Encoding", "identity");
            for (String name : new String[]{"content-type", "accept", "last-event-id", "if-none-match", "if-modified-since"}) {
                String value = header(session, name);
                if (value != null) connection.setRequestProperty(name, value);
            }

            byte[] body = readRequestBody(session);
            if (body.length > MAX_BODY_BYTES) {
                connection.disconnect();
                return withSecurityHeaders(newFixedLengthResponse(Response.Status.PAYLOAD_TOO_LARGE,
                    "application/json", "{\"error\":\"request body too large\"}"), false);
            }
            if (body.length > 0) {
                connection.setDoOutput(true);
                connection.getOutputStream().write(body);
            }

            int status = connection.getResponseCode();
            String type = connection.getContentType();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream == null) stream = new ByteArrayInputStream(new byte[0]);
            Response response = newChunkedResponse(statusOf(status), type != null ? type : "application/json",
                new UpstreamStream(stream, connection));
            for (String name : new String[]{"Cache-Control", "ETag", "Last-Modified"}) {
                String value = connection.getHeaderField(name);
                if (value != null) response.addHeader(name, value);
            }
            returned = true;
            return withSecurityHeaders(response, false);
        } catch (Exception e) {
            Log.e(LOG_TAG, "Proxy failed: " + uri, e);
            return withSecurityHeaders(newFixedLengthResponse(Response.Status.INTERNAL_ERROR,
                "application/json", "{\"error\":\"opencode proxy failed\"}"), false);
        } finally {
            if (!returned && connection != null) connection.disconnect();
        }
    }

    private static byte[] readRequestBody(IHTTPSession session) throws IOException, ResponseException {
        Map<String, String> files = new HashMap<>();
        session.parseBody(files);
        String postData = files.get("postData");
        if (postData != null) return postData.getBytes(StandardCharsets.UTF_8);
        String tempFile = files.get("content");
        if (tempFile != null) {
            File file = new File(tempFile);
            try (InputStream in = new FileInputStream(file)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
                return out.toByteArray();
            }
        }
        return new byte[0];
    }

    private static Response.Status statusOf(int code) {
        for (Response.Status status : Response.Status.values()) {
            if (status.getRequestStatus() == code) return status;
        }
        return Response.Status.OK;
    }

    /**
     * Keeps the upstream connection open for the whole response body. The
     * previous implementation disconnected in a finally block, which could cut
     * SSE streams before NanoHTTPD read them.
     */
    private static final class UpstreamStream extends FilterInputStream {

        private final HttpURLConnection connection;
        private boolean closed;

        UpstreamStream(InputStream in, HttpURLConnection connection) {
            super(in);
            this.connection = connection;
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            if (value == -1) close();
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int count = super.read(buffer, offset, length);
            if (count == -1) close();
            return count;
        }

        @Override
        public void close() throws IOException {
            if (closed) return;
            closed = true;
            try {
                super.close();
            } finally {
                connection.disconnect();
            }
        }
    }
}
