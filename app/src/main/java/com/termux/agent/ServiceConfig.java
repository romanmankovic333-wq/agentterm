package com.termux.agent;

import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port and password of the locally running OpenCode server.
 */
public class ServiceConfig {

    private static final Pattern URL_PORT = Pattern.compile("127\\.0\\.0\\.1:(\\d+)");
    private static final Pattern PASSWORD = Pattern.compile("\"password\"\\s*:\\s*\"([^\"]+)\"");

    private final int port;
    private final String password;

    public ServiceConfig(int port, String password) {
        this.port = port;
        this.password = password;
    }

    public int getPort() {
        return port;
    }

    public String getPassword() {
        return password;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    public String authHeader() {
        String raw = "opencode:" + password;
        return "Basic " + Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    /**
     * Parses `opencode service status` output or `service.json`.
     * Returns null when the port or the password is missing.
     */
    public static ServiceConfig parse(String json) {
        if (json == null) return null;
        Matcher portMatcher = URL_PORT.matcher(json);
        if (!portMatcher.find()) return null;
        Matcher passwordMatcher = PASSWORD.matcher(json);
        if (!passwordMatcher.find()) return null;
        try {
            return new ServiceConfig(Integer.parseInt(portMatcher.group(1)), passwordMatcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
