package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

public class OpenCodeServerTest {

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
    public void reusesRunningServer() {
        QueueRunner runner = new QueueRunner("{\"url\":\"http://127.0.0.1:49374\",\"password\":\"p\"}");
        ServiceConfig cfg = new OpenCodeServer(runner).start();
        assertEquals(49374, cfg.getPort());
        assertEquals(Arrays.asList("opencode service status"), runner.calls);
    }

    @Test
    public void startsServerWhenNotRunning() {
        QueueRunner runner = new QueueRunner("", "{\"url\":\"http://127.0.0.1:49374\",\"password\":\"p\"}");
        ServiceConfig cfg = new OpenCodeServer(runner).start();
        assertEquals(49374, cfg.getPort());
        assertEquals(Arrays.asList(
            "opencode service status",
            "opencode service start",
            "opencode service status"), runner.calls);
    }

    @Test
    public void returnsNullWhenServerNeverComesUp() {
        QueueRunner runner = new QueueRunner("", "", "");
        assertNull(new OpenCodeServer(runner).start(2));
    }
}
