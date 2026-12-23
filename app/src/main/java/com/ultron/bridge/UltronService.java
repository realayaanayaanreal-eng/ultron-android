package com.ultron.bridge;
import android.app.*; import android.content.Intent; import android.os.*; import android.speech.*; import android.speech.tts.TextToSpeech;
import java.io.*; import java.util.*;
public class UltronService extends Service {
    TextToSpeech tts; SpeechRecognizer sr; Handler h = new Handler(Looper.getMainLooper());
    boolean awake = false; long until = 0;
    File dir = new File("/sdcard/ultron"), pFile = new File(dir, "next_prompt.txt"), sFile = new File(dir, "speak_now.txt");
    @Override public void onCreate() {
        super.onCreate(); dir.mkdirs(); startForeground(1, notif());
        tts = new TextToSpeech(this, new android.speech.tts.TextToSpeech.OnInitListener() { @Override public void onInit(int s) { if (s == TextToSpeech.SUCCESS) tts.setLanguage(new Locale("hi","IN")); } });
        h.post(pollSpeak); h.post(listen);
    }
    Runnable pollSpeak = new Runnable() { public void run() {
        try { if (sFile.exists() && sFile.length() > 0) { String t = readClear(sFile); if (!t.isEmpty()) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u"); } } catch (Exception ignored) {}
        h.postDelayed(this, 900);
    }};
    Runnable listen = new Runnable() { public void run() {
        try {
            if (sr != null) sr.destroy();
            sr = SpeechRecognizer.createSpeechRecognizer(UltronService.this);
            sr.setRecognitionListener(new RecognitionListener() {
                public void onResults(Bundle r) {
                    ArrayList<String> a = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (a != null && !a.isEmpty()) {
                        String x = a.get(0).trim(), l = x.toLowerCase(Locale.ROOT); long n = System.currentTimeMillis();
                        if (l.contains("ultron") || l.contains("अल्ट्रॉन")) {
                            awake = true; until = n + 25000;
                            String cmd = x.replaceAll("(?i)\\b(ultron|अल्ट्रॉन)\\b", "").trim();
                            if (!cmd.isEmpty()) writeAtomic(cmd); else tts.speak("हाँ, बोलो", TextToSpeech.QUEUE_FLUSH, null, "w");
                        } else if (awake && n < until) writeAtomic(x);
                    }
                    h.postDelayed(listen, 350);
                }
                public void onError(int e) { h.postDelayed(listen, 600); }
                public void onReadyForSpeech(Bundle p){} public void onBeginningOfSpeech(){} public void onRmsChanged(float v){}
                public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){} public void onPartialResults(Bundle p){} public void onEvent(int t, Bundle p){}
            });
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            sr.startListening(i);
        } catch (Exception e) { h.postDelayed(listen, 1200); }
    }};
    void writeAtomic(String t) {
        try { File tmp = new File(dir, ".next_prompt.tmp"); FileOutputStream f = new FileOutputStream(tmp); f.write((t+"\n").getBytes("UTF-8")); f.close(); tmp.renameTo(pFile); } catch (Exception ignored) {}
    }
    String readClear(File f) {
        try { BufferedReader br = new BufferedReader(new FileReader(f)); StringBuilder sb = new StringBuilder(); String line; while((line=br.readLine())!=null) sb.append(line).append(" "); br.close(); new FileOutputStream(f).close(); return sb.toString().trim(); } catch (Exception e) { return ""; }
    }
    Notification notif() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("u_ch", "Ultron", NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(this, "u_ch").setContentTitle("Ultron").setContentText("Listening...").setSmallIcon(android.R.drawable.ic_btn_speak_now).build();
    }
    public IBinder onBind(Intent i) { return null; }
    public void onDestroy() { if (sr != null) sr.destroy(); if (tts != null) { tts.stop(); tts.shutdown(); } super.onDestroy(); }
}
