package com.termux.agent;

import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Supplier;

/**
 * Starts the local OpenCode server or reuses the one already running.
 */
public class OpenCodeServer {

    private static final String LOG_TAG = "AgentTerm/OpenCode";
    private static final int DEFAULT_ATTEMPTS = 10;
    private static final long RETRY_DELAY_MS = 500L;
    private static final long DEFAULT_TIMEOUT_SECONDS = 20L;
    private static final long DETACHED_WAIT_SECONDS = 30L;

    private final CommandRunner runner;
    private final Supplier<String> serviceJsonText;

    public OpenCodeServer(CommandRunner runner) {
        this(runner, OpenCodeServer::readServiceJson);
    }

    public OpenCodeServer(CommandRunner runner, Supplier<String> serviceJsonText) {
        this.runner = runner;
        this.serviceJsonText = serviceJsonText;
    }

    public ServiceConfig start() {
        return start(DEFAULT_ATTEMPTS);
    }

    /**
     * Returns the running server config, starting the server when needed.
     * Returns null when the server did not come up within the given attempts.
     */
    public ServiceConfig start(int attempts) {
        ServiceConfig running = status();
        if (running != null) return running;

        runner.run("opencode", "service", "start");
        for (int i = 0; i < attempts; i++) {
            ServiceConfig cfg = status();
            if (cfg != null) return cfg;
            sleep(RETRY_DELAY_MS);
        }
        return null;
    }

    /**
     * `opencode service status` prints the URL; the password comes from
     * service.json.
     */
    public ServiceConfig status() {
        String statusText = runner.run("opencode", "service", "status");
        String passwordText = serviceJsonText.get();
        ServiceConfig config = ServiceConfig.parse(statusText, passwordText);
        Log.i(LOG_TAG, "status -> " + statusText.trim() + " / password " +
            (passwordText.isEmpty() ? "missing" : "present") + " -> " + (config == null ? "null" : config.getPort()));
        return config;
    }

    static String readServiceJson() {
        File file = AgentPaths.serviceJson();
        if (!file.isFile()) return "";
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.e(LOG_TAG, "Cannot read service.json", e);
            return "";
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Production runner: executes a binary from the AgentTerm prefix.
     * A bare command name is resolved inside the prefix because
     * ProcessBuilder does not search PATH on Android.
     * `service start` detaches a daemon that keeps stdout open, so its output
     * is discarded instead of read to EOF.
     */
    public static class ProcessRunner implements CommandRunner {

        @Override
        public String run(String... cmd) {
            if (isDetached(cmd)) return startDetached(cmd);
            return runWithTimeout(DEFAULT_TIMEOUT_SECONDS, cmd).output;
        }

        /**
         * Runs a command with an explicit timeout and returns its exit code.
         * A timed-out process is destroyed instead of being left running.
         */
        public CommandResult runWithTimeout(long timeoutSeconds, String... cmd) {
            StringBuilder output = new StringBuilder();
            Process process = null;
            boolean finished = false;
            try {
                ProcessBuilder pb = processBuilder(cmd);
                pb.redirectErrorStream(true);
                process = pb.start();
                Thread reader = readerThread(process, output);
                reader.setDaemon(true);
                reader.start();
                finished = process.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS);
                if (!finished) {
                    process.destroy();
                    if (!process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) {
                        process.destroyForcibly();
                    }
                }
                reader.join(500);
                int exitCode = finished ? process.exitValue() : -1;
                return new CommandResult(output.toString(), exitCode, !finished);
            } catch (Exception e) {
                Log.e(LOG_TAG, "Command failed: " + String.join(" ", cmd), e);
                return new CommandResult(output.toString(), -1, false);
            }
        }

        private static boolean isDetached(String... cmd) {
            return String.join(" ", cmd).contains("service start");
        }

        private static String startDetached(String... cmd) {
            try {
                ProcessBuilder pb = processBuilder(cmd);
                pb.redirectErrorStream(true);
                pb.redirectOutput(new File("/dev/null"));
                Process process = pb.start();
                process.waitFor(DETACHED_WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            } catch (Exception e) {
                Log.e(LOG_TAG, "Detached command failed: " + String.join(" ", cmd), e);
            }
            return "";
        }

        private static ProcessBuilder processBuilder(String... cmd) {
            String[] resolved = cmd.clone();
            if (!resolved[0].contains("/")) {
                resolved[0] = AgentPaths.bin(resolved[0]).getAbsolutePath();
            }
            ProcessBuilder pb = new ProcessBuilder(resolved);
            File home = new File(AgentPaths.home());
            if (home.isDirectory()) pb.directory(home);
            pb.environment().put("HOME", AgentPaths.home());
            pb.environment().put("PREFIX", AgentPaths.prefix());
            pb.environment().put("PATH", AgentPaths.prefix() + "/bin");
            pb.environment().put("TMPDIR", AgentPaths.prefix() + "/tmp");
            pb.environment().put("npm_config_prefix", AgentPaths.prefix());
            return pb;
        }

        private static Thread readerThread(Process process, StringBuilder output) {
            return new Thread(() -> {
                try (BufferedReader bufferedReader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = bufferedReader.readLine()) != null) {
                        synchronized (output) {
                            output.append(line).append('\n');
                        }
                    }
                } catch (Exception ignored) {
                }
            }, "agentterm-reader");
        }
    }
}
