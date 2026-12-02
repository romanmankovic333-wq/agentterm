package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class OpenCodeServerTest {

    private static final Supplier<String> PASSWORD = () -> "{\"password\":\"p\"}";

    private static class QueueRunner implements CommandRunner {
        final Deque<String> outputs;
        final List<String> calls = new ArrayList<>();

        QueueRunner(String... outputs) {
            this.outputs = new ArrayDeque<>(Arrays.asList(outputs));
        }

        @Override
        public String run(String... cmd) {
            calls.add(String.join(" ", cmd));
            return outputs.isEmpty() ? "" : outputs.poll();
        }
    }

    @Test
    public void reusesRunningServerUsingPasswordFromConfig() {
        QueueRunner runner = new QueueRunner("http://127.0.0.1:49374");
        ServiceConfig cfg = new OpenCodeServer(runner, PASSWORD).start();
        assertEquals(49374, cfg.getPort());
        assertEquals("p", cfg.getPassword());
        assertEquals(Arrays.asList("opencode service status"), runner.calls);
    }

    @Test
    public void startsServerWhenNotRunning() {
        QueueRunner runner = new QueueRunner("", "", "http://127.0.0.1:49374");
        ServiceConfig cfg = new OpenCodeServer(runner, PASSWORD).start();
        assertEquals(49374, cfg.getPort());
        assertEquals(Arrays.asList(
            "opencode service status",
            "opencode service start",
            "opencode service status"), runner.calls);
    }

    @Test
    public void returnsNullWithoutPassword() {
        QueueRunner runner = new QueueRunner("http://127.0.0.1:49374");
        assertNull(new OpenCodeServer(runner, () -> "").start(1));
    }
}
