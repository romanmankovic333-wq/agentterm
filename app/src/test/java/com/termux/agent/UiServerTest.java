package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class UiServerTest {

    @Test
    public void proxiesWithBasicAuth() {
        ServiceConfig cfg = ServiceConfig.parse("{\"url\":\"http://127.0.0.1:1\",\"password\":\"p\"}");
        assertEquals("Basic b3BlbmNvZGU6cA==", UiServer.proxyHeaders(cfg).get("Authorization"));
    }

    @Test
    public void mapsAssetContentTypes() {
        assertEquals("text/html; charset=utf-8", UiServer.contentType("/index.html"));
        assertEquals("application/javascript", UiServer.contentType("/assets/app.js"));
        assertEquals("application/json", UiServer.contentType("/health"));
    }

    @Test
    public void unknownAssetFallsBackToIndex() {
        assertEquals("index.html", UiServer.assetPath("/some/route"));
        assertEquals("assets/app.js", UiServer.assetPath("/assets/app.js"));
    }

    @Test
    public void onlyLoopbackHostsAreAllowed() {
        assertTrue(UiServer.isAllowedHost("127.0.0.1:8787"));
        assertTrue(UiServer.isAllowedHost("localhost:8787"));
        assertTrue(UiServer.isAllowedHost("127.0.0.1"));
        assertFalse(UiServer.isAllowedHost(null));
        assertFalse(UiServer.isAllowedHost("127.0.0.1.evil.example"));
        assertFalse(UiServer.isAllowedHost("example.com"));
    }

    @Test
    public void onlyLocalOriginIsAllowed() {
        assertTrue(UiServer.isAllowedOrigin("http://127.0.0.1:8787", 8787));
        assertTrue(UiServer.isAllowedOrigin("http://localhost:8787", 8787));
        assertTrue(UiServer.isAllowedOrigin(null, 8787));
        assertFalse(UiServer.isAllowedOrigin("http://127.0.0.1:9999", 8787));
        assertFalse(UiServer.isAllowedOrigin("https://evil.example", 8787));
    }
}
