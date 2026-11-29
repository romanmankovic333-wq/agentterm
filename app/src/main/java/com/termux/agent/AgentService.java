package com.termux.agent;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.io.File;

/**
 * Keeps the OpenCode server and the AgentTerm UI server alive in the background.
 */
public class AgentService extends Service {

    private static final String LOG_TAG = "AgentTerm/Service";
    private static final String CHANNEL_ID = "agentterm";
    private static final int NOTIFICATION_ID = 1;

    private UiServer uiServer;
    private volatile ServiceConfig config;

    public static void start(Context context) {
        ContextCompat.startForegroundService(context, new Intent(context, AgentService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        startForeground(NOTIFICATION_ID, notification());
        new Thread(this::boot, "agentterm-boot").start();
    }

    private void boot() {
        try {
            log("boot: start");
            OpenCodeServer.ProcessRunner runner = new OpenCodeServer.ProcessRunner();
            ensureOpenCode(runner);
            OpenCodeServer openCode = new OpenCodeServer(runner);
            int port = freePort();
            log("service port: " + port);
            runner.run("opencode", "service", "set", "port", String.valueOf(port));
            config = openCode.start();
            log("opencode: " + (config == null ? "not running" : ("port " + config.getPort())));
            if (config == null) {
                log("status raw: " + new OpenCodeServer.ProcessRunner()
                    .run("opencode", "service", "status").trim());
                log("service.json: " + OpenCodeServer.readServiceJson().trim());
            }
            uiServer = new UiServer(new AssetManagerSource(this), () -> config, UiServer.DEFAULT_PORT);
            uiServer.start();
            log("ui server: started on " + UiServer.DEFAULT_PORT);
            Log.i(LOG_TAG, "UI server on port " + UiServer.DEFAULT_PORT);
        } catch (Throwable e) {
            log("boot failed: " + e);
            Log.e(LOG_TAG, "Boot failed", e);
        }
    }

    /** Installs OpenCode with npm when it is not in the runtime yet. */
    private void ensureOpenCode(OpenCodeServer.ProcessRunner runner) {
        if (AgentPaths.bin("opencode").isFile()) {
            log("opencode binary: present");
            return;
        }
        log("opencode binary: installing with npm");
        String output = runner.run("npm", "install", "-g", "--no-fund", "--no-audit",
            "@opencode/cli@2.0.31");
        log("npm install: " + output.trim());
        log("opencode binary after install: " + AgentPaths.bin("opencode").isFile());
    }

    /** Picks a free loopback port for the app's own OpenCode service. */
    private static int freePort() {
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (Exception e) {
            return 49375;
        }
    }

    /** Appends a line to files/home/.agentterm/boot.log for on-device debugging. */
    private void log(String line) {
        try {
            File dir = new File(AgentPaths.home(), ".agentterm");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, "boot.log");
            String stamp = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                .format(new java.util.Date());
            try (java.io.FileWriter writer = new java.io.FileWriter(file, true)) {
                writer.write(stamp + " " + line + "\n");
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (uiServer != null) uiServer.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "AgentTerm", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Notification notification() {
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);
        return builder
            .setContentTitle("AgentTerm")
            .setContentText("OpenCode работает")
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setOngoing(true)
            .build();
    }
}
