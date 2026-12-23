package com.ultron.assistant;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.os.Build;
import android.os.IBinder;
import com.ultron.assistant.wakeword.OpenWakeWordEngine;

public class UltronService extends Service {
    private static final String CHANNEL_ID = "ultron_voice_channel";
    private boolean backendStarted = false;
    private boolean stopping = false;
    private boolean receiverRegistered = false;
    private OpenWakeWordEngine wakeEngine;

    private final BroadcastReceiver backendReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context context, Intent intent) {
            if (intent == null || !"com.ultron.assistant.BACKEND_EXIT".equals(intent.getAction())) return;

            android.util.Log.i("ULTRON", "Backend exited; restarting wake word");
            backendStarted = false;

            if (wakeEngine != null) {
                wakeEngine.close();
                wakeEngine = null;
            }

            if (!stopping) startWakeWord();
        }
    };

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

        registerReceiver(
            backendReceiver,
            new IntentFilter("com.ultron.assistant.BACKEND_EXIT")
        );
        receiverRegistered = true;
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "ULTRON Voice Service",
                NotificationManager.IMPORTANCE_LOW
            );
            getSystemService(NotificationManager.class)
                .createNotificationChannel(channel);
        }
    }

    private void startWakeWord() {
        if (stopping || wakeEngine != null) return;

        wakeEngine = new OpenWakeWordEngine(this);
        wakeEngine.setThreshold(0.50f);
        wakeEngine.start(new OpenWakeWordEngine.Listener() {
            @Override
            public void onDetected(float score) {
                android.util.Log.i("ULTRON", "ULTRON detected: " + score);
                if (wakeEngine != null) wakeEngine.stop();
                startBackend();
            }

            @Override
            public void onError(String message) {
                android.util.Log.e("ULTRON", "Wake-word error: " + message);

                if (wakeEngine != null) {
                    wakeEngine.close();
                    wakeEngine = null;
                }

                if (!stopping) {
                    new android.os.Handler(android.os.Looper.getMainLooper())
                        .postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                if (!stopping && wakeEngine == null) {
                                    startWakeWord();
                                }
                            }
                        }, 3000);
                }
            }
        });
    }

    private void startBackend() {
        if (backendStarted || stopping) return;

        try {
            android.util.Log.i("ULTRON", "Checking Termux launch...");
            android.content.pm.PackageManager pm = getPackageManager();

            Intent command = new Intent("com.termux.RUN_COMMAND");
            command.setClassName(
                "com.termux",
                "com.termux.app.RunCommandService"
            );

            command.putExtra(
                "com.termux.RUN_COMMAND_PATH",
                "/data/data/com.termux/files/home/ultron-service-launch.sh"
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

    private void unregisterBackendReceiver() {
        if (receiverRegistered) {
            unregisterReceiver(backendReceiver);
            receiverRegistered = false;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) {
            stopping = true;
            if (wakeEngine != null) wakeEngine.close();
            wakeEngine = null;
            unregisterBackendReceiver();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        startWakeWord();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopping = true;
        unregisterBackendReceiver();

        if (wakeEngine != null) wakeEngine.close();
        wakeEngine = null;
        VoiceReceiver.voiceActive = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
