package com.ultron.assistant;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class VoiceReceiver extends BroadcastReceiver {

    public static volatile boolean voiceActive = false;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;

        if ("com.ultron.assistant.VOICE_START".equals(intent.getAction())) {
            voiceActive = true;
        } else if ("com.ultron.assistant.VOICE_STOP".equals(intent.getAction())) {
            voiceActive = false;
        }
    }
}
