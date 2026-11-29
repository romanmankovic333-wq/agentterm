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
        ServiceConfig cfg = ServiceConfig.parse("{\"url\":\"http://127.0.0.1:49374\",\"password\":\"abc\"}");
        assertEquals(49374, cfg.getPort());
        assertEquals("abc", cfg.getPassword());
    }

    @Test
    public void buildsBasicAuthHeader() {
        ServiceConfig cfg = ServiceConfig.parse("{\"url\":\"http://127.0.0.1:1\",\"password\":\"abc\"}");
        assertEquals("Basic b3BlbmNvZGU6YWJj", cfg.authHeader());
    }

    @Test
    public void returnsNullOnGarbage() {
        assertNull(ServiceConfig.parse("not json"));
        assertNull(ServiceConfig.parse("{\"password\":\"abc\"}"));
    }
}
