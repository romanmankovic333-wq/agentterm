package com.termux.agent;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ProcessRunnerTest {

    private static final String SH = new File("/bin/sh").exists() ? "/bin/sh" : "/system/bin/sh";

    @Test
    public void capturesOutputAndExitCode() {
        CommandResult result = new OpenCodeServer.ProcessRunner()
            .runWithTimeout(10, SH, "-c", "echo hello");

        assertEquals(0, result.exitCode);
        assertFalse(result.timedOut);
        assertTrue(result.ok());
        assertTrue(result.output.contains("hello"));
    }

    @Test
    public void destroysProcessOnTimeout() {
        long started = System.currentTimeMillis();
        CommandResult result = new OpenCodeServer.ProcessRunner()
            .runWithTimeout(1, SH, "-c", "read line");

        assertTrue(result.timedOut);
        assertFalse(result.ok());
        assertTrue("timeout took too long", System.currentTimeMillis() - started < 4_000);
    }
}
