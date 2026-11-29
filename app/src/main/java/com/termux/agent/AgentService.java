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
            OpenCodeServer openCode = new OpenCodeServer(new OpenCodeServer.ProcessRunner());
            config = openCode.start();
            if (config == null) {
                Log.e(LOG_TAG, "OpenCode server did not start");
            }
            uiServer = new UiServer(new AssetManagerSource(this), () -> config, UiServer.DEFAULT_PORT);
            uiServer.start();
            Log.i(LOG_TAG, "UI server on port " + UiServer.DEFAULT_PORT);
        } catch (Exception e) {
            Log.e(LOG_TAG, "Boot failed", e);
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
