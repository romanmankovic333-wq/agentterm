package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ServiceConfigTest {

    @Test
    public void parsesStatusUrlAndPassword() {
        String json = "{\"url\":\"http://127.0.0.1:49374\",\"password\":\"abc\"}";
        ServiceConfig cfg = ServiceConfig.Companion.parse(json);
        assertEquals(Integer.valueOf(49374), cfg != null ? Integer.valueOf(cfg.getPort()) : null);
        assertEquals("abc", cfg != null ? cfg.getPassword() : null);
    }

    @Test
    public void buildsBasicAuthHeader() {
        ServiceConfig cfg = ServiceConfig.Companion.parse("{\"url\":\"http://127.0.0.1:1\",\"password\":\"abc\"}");
        assertEquals("Basic b3BlbmNvZGU6YWJj", cfg != null ? cfg.authHeader() : null);
    }

    @Test
    public void returnsNullOnGarbage() {
        assertNull(ServiceConfig.Companion.parse("not json"));
        assertNull(ServiceConfig.Companion.parse("{\"password\":\"abc\"}"));
    }
}
