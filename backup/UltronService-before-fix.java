package com.ultron.assistant;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

public class UltronService extends Service {
    private static final String CHANNEL_ID = "ultron_voice_channel";
    private boolean backendStarted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(this, CHANNEL_ID)
            : new Notification.Builder(this);

        Notification notification = builder
            .setContentTitle("ULTRON Active")
            .setContentText("Voice assistant service is running")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build();

        startForeground(101, notification);
        VoiceReceiver.voiceActive = false;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "ULTRON Voice Service",
                NotificationManager.IMPORTANCE_LOW
            );
            getSystemService(NotificationManager.class)
                .createNotificationChannel(channel);
        }
    }

    private void startBackend() {
        if (backendStarted) return;
        try {
            Intent command = new Intent("com.termux.RUN_COMMAND");
            command.setClassName(
                "com.termux", "com.termux.app.RunCommandService"
            );
            command.putExtra(
                "com.termux.RUN_COMMAND_PATH",
                "/data/data/com.termux/files/usr/bin/python"
            );
            command.putExtra(
                "com.termux.RUN_COMMAND_ARGUMENTS",
                new String[]{"/data/data/com.termux/files/home/ultron.py"}
            );
            command.putExtra(
                "com.termux.RUN_COMMAND_WORKDIR",
                "/data/data/com.termux/files/home"
            );
            command.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            startService(command);
            backendStarted = true;
        } catch (Exception e) {
            android.util.Log.e("ULTRON", "Termux launch failed", e);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        startBackend();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        VoiceReceiver.voiceActive = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
