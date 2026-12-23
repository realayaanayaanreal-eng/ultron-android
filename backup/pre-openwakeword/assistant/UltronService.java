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
            android.util.Log.i("ULTRON", "Checking Termux launch...");

            android.content.pm.PackageManager pm = getPackageManager();
            android.content.Intent command = new android.content.Intent(
                "com.termux.RUN_COMMAND"
            );

            command.setClassName(
                "com.termux",
                "com.termux.app.RunCommandService"
            );

            command.putExtra(
                "com.termux.RUN_COMMAND_PATH",
                "/data/data/com.termux/files/home/ultron-launch.sh"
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

            int permission = pm.checkPermission(
                "com.termux.permission.RUN_COMMAND",
                getPackageName()
            );

            android.util.Log.i("ULTRON", "RUN_COMMAND permission=" + permission);

            android.content.ComponentName result = startService(command);

            if (result != null) {
                backendStarted = true;
                android.util.Log.i("ULTRON", "Termux accepted: " + result);
            } else {
                android.util.Log.e("ULTRON", "Termux returned NULL");
            }

        } catch (Exception e) {
            android.util.Log.e("ULTRON", "Backend launch failed", e);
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
