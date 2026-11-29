package com.termux.agent;

import android.util.Log;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoHTTPD.ResponseException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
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
 */
public class UiServer extends NanoHTTPD {

    private static final String LOG_TAG = "AgentTerm/UiServer";
    public static final int DEFAULT_PORT = 8787;

    private final AssetSource assets;
    private final Upstream upstream;

    public interface Upstream {
        ServiceConfig get();
    }

    public UiServer(AssetSource assets, Upstream upstream, int port) {
        super("127.0.0.1", port);
        this.assets = assets;
        this.upstream = upstream;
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

    @Override
    public Response serve(IHTTPSession session) {
        String uri = session.getUri();

        if (uri.equals("/health")) {
            return newFixedLengthResponse(Response.Status.OK, "application/json", "{\"ok\":true}");
        }

        if (uri.startsWith("/api/")) {
            return proxy(session, uri);
        }

        String asset = assetPath(uri);
        try {
            if (!assets.exists(asset)) {
                return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "not found");
            }
            InputStream in = assets.open(asset);
            return newChunkedResponse(Response.Status.OK, contentType(asset), in);
        } catch (IOException e) {
            Log.e(LOG_TAG, "Asset failed: " + asset, e);
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", "asset error");
        }
    }

    private Response proxy(IHTTPSession session, String uri) {
        ServiceConfig cfg = upstream.get();
        if (cfg == null) {
            return newFixedLengthResponse(Response.Status.SERVICE_UNAVAILABLE, "application/json",
                "{\"error\":\"opencode not running\"}");
        }

        HttpURLConnection connection = null;
        try {
            String target = cfg.baseUrl() + uri;
            if (session.getQueryParameterString() != null) {
                target += "?" + session.getQueryParameterString();
            }
            connection = (HttpURLConnection) new URL(target).openConnection();
            connection.setRequestMethod(session.getMethod().toString());
            connection.setRequestProperty("Authorization", cfg.authHeader());
            for (Map.Entry<String, String> header : session.getHeaders().entrySet()) {
                String name = header.getKey();
                if (name.equalsIgnoreCase("content-type") || name.equalsIgnoreCase("accept")) {
                    connection.setRequestProperty(name, header.getValue());
                }
            }

            byte[] body = readRequestBody(session);
            if (body.length > 0) {
                connection.setDoOutput(true);
                connection.getOutputStream().write(body);
            }

            int status = connection.getResponseCode();
            String type = connection.getContentType();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream == null) stream = new ByteArrayInputStream(new byte[0]);
            Response response = newChunkedResponse(statusOf(status), type != null ? type : "application/json", stream);
            String cacheControl = connection.getHeaderField("Cache-Control");
            if (cacheControl != null) response.addHeader("Cache-Control", cacheControl);
            return response;
        } catch (Exception e) {
            Log.e(LOG_TAG, "Proxy failed: " + uri, e);
            return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "application/json",
                "{\"error\":\"opencode proxy failed\"}");
        } finally {
            if (connection != null) connection.disconnect();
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
}
