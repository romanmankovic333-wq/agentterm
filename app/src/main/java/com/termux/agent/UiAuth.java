package com.termux.agent;

import android.util.Base64;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Basic-auth password for the AgentTerm UI server.
 *
 * The password is generated once per install and kept in the app's private
 * home directory. The WebView receives it through
 * {@code WebViewClient.onReceivedHttpAuthRequest}, so it never reaches JS.
 */
public final class UiAuth {

    public static final String USER = "agentterm";
    private static final int PASSWORD_BYTES = 32;

    private final String password;

    public UiAuth(String password) {
        this.password = password;
    }

    public String getPassword() {
        return password;
    }

    public String authHeader() {
        String raw = USER + ":" + password;
        return "Basic " + Base64.encodeToString(raw.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    /** Constant-time check of an {@code Authorization} header value. */
    public boolean verify(String authorizationHeader) {
        if (authorizationHeader == null) return false;
        return MessageDigest.isEqual(
            authorizationHeader.getBytes(StandardCharsets.UTF_8),
            authHeader().getBytes(StandardCharsets.UTF_8));
    }

    /** Reads the stored password or creates a new random one. */
    public static synchronized UiAuth loadOrCreate(File file) throws IOException {
        if (file.isFile()) {
            String stored = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            if (!stored.isEmpty()) return new UiAuth(stored);
        }

        byte[] bytes = new byte[PASSWORD_BYTES];
        new SecureRandom().nextBytes(bytes);
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) hex.append(String.format("%02x", value & 0xff));
        String password = hex.toString();

        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        Files.write(file.toPath(), password.getBytes(StandardCharsets.UTF_8));
        restrictToOwner(file);
        return new UiAuth(password);
    }

    private static void restrictToOwner(File file) {
        file.setReadable(false, false);
        file.setReadable(true, true);
        file.setWritable(false, false);
        file.setWritable(true, true);
    }
}
