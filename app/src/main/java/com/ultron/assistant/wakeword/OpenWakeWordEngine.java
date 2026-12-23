package com.ultron.assistant.wakeword;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import ai.onnxruntime.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

public final class OpenWakeWordEngine {
    private static final String TAG = "ULTRON-WakeWord";
    private static final int RATE = 16000;
    private static final int FRAME = 1280;
    private static final int CONTEXT = 480;
    private static final int MEL_BINS = 32;
    private static final int MEL_WINDOW = 76;
    private static final int EMBEDDING = 96;
    private static final int FEATURE_WINDOW = 16;

    public interface Listener {
        void onDetected(float score);
        void onError(String message);
    }

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());

    private OrtEnvironment env;
    private OrtSession melSession, embeddingSession, wakeSession;
    private String wakeInputName;

    private AudioRecord recorder;
    private Thread worker;
    private volatile boolean running;
    private volatile boolean detected;

    private final float[] raw = new float[RATE * 10];
    private int rawPos = 0;
    private long rawWritten = 0;

    private final List<float[]> melBuffer = new ArrayList<>();
    private final List<float[]> featureBuffer = new ArrayList<>();

    private Listener listener;
    private long lastDetection = 0;
    private int predictionCount = 0;
    private int melFramesSinceEmbedding = 0;
    private float threshold = 0.50f;

    public OpenWakeWordEngine(Context context) {
        this.context = context.getApplicationContext();
    }

    public void setThreshold(float value) {
        threshold = Math.max(0.01f, Math.min(0.99f, value));
    }

    private byte[] asset(String name) throws Exception {
        try (InputStream in = context.getAssets().open(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }

    private void logModelInfo(String label, OrtSession session) throws Exception {
        for (String name : session.getInputNames()) {
            ai.onnxruntime.ValueInfo info = session.getInputInfo().get(name).getInfo();
            Log.i(TAG, label + "_INPUT " + name + " " + info.toString());
        }
        for (String name : session.getOutputNames()) {
            ai.onnxruntime.ValueInfo info = session.getOutputInfo().get(name).getInfo();
            Log.i(TAG, label + "_OUTPUT " + name + " " + info.toString());
        }
    }

    private void loadModels() throws Exception {
        env = OrtEnvironment.getEnvironment();

        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(1);
        options.setInterOpNumThreads(1);

        melSession = env.createSession(asset("melspectrogram.onnx"), options);
        embeddingSession = env.createSession(asset("embedding_model.onnx"), options);
        wakeSession = env.createSession(asset("Ultron.onnx"), options);

        wakeInputName = wakeSession.getInputNames().iterator().next();

        Log.i(TAG, "Models loaded. Classifier input: " + wakeInputName);
        logModelInfo("MEL", melSession);
        logModelInfo("EMBEDDING", embeddingSession);
        logModelInfo("WAKE", wakeSession);
        options.close();
    }

    public synchronized void start(Listener callback) {
        if (running) return;

        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            callback.onError("Microphone permission missing");
            return;
        }

        listener = callback;
        detected = false;
        running = true;

        worker = new Thread(new Runnable() {
            public void run() {
                try {
                    if (melSession == null) loadModels();
                    initBuffers();
                    startRecorder();
                    audioLoop();
                } catch (Exception e) {
                    Log.e(TAG, "Wake engine error", e);
                    running = false;
                    final String message = e.getMessage();
                    main.post(new Runnable() {
                        public void run() {
                            if (listener != null) listener.onError(message);
                        }
                    });
                } finally {
                    releaseRecorder();
                }
            }
        }, "ULTRON-WakeWord");

        worker.start();
    }

    private void initBuffers() throws Exception {
        rawPos = 0;
        rawWritten = 0;
        melBuffer.clear();
        featureBuffer.clear();

        // Seed both buffers from the same real zero-audio mel context.
        List<float[]> seedMel = computeMel(new float[RATE * 10]);
        if (seedMel.size() < MEL_WINDOW) {
            throw new IllegalStateException("Insufficient seed mel frames: " + seedMel.size());
        }
        int seedStart = seedMel.size() - MEL_WINDOW;
        for (int i = seedStart; i < seedMel.size(); i++) {
            melBuffer.add(seedMel.get(i));
        }
        for (int i = 0; i + MEL_WINDOW <= seedMel.size(); i += 8) {
            featureBuffer.add(computeEmbedding(
                    seedMel.subList(i, i + MEL_WINDOW)));
        }

        while (featureBuffer.size() > 120)
            featureBuffer.remove(0);

        predictionCount = 0;
        melFramesSinceEmbedding = 0;
        lastDetection = 0;
    }

    private void startRecorder() throws Exception {
        int size = AudioRecord.getMinBufferSize(
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );

        if (size <= 0) throw new Exception("Invalid microphone buffer");

        recorder = new AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                Math.max(size, FRAME * 4)
        );

        if (recorder.getState() != AudioRecord.STATE_INITIALIZED)
            throw new Exception("Microphone initialization failed");

        recorder.startRecording();
    }

    private void audioLoop() throws Exception {
        short[] frame = new short[FRAME];

        int filled = 0;
        while (running && !detected) {
            int count = recorder.read(frame, filled, FRAME - filled);

            if (count < 0) throw new Exception("Microphone read error");
            if (count == 0) continue;
            filled += count;
            if (filled < FRAME) continue;
            filled = 0;

            addRaw(frame);

            if (predictionCount % 10 == 0) {
                int peak = 0;
                long sum = 0;
                for (short sample : frame) {
                    int v = Math.abs((int) sample);
                    if (v > peak) peak = v;
                    sum += (long) sample * sample;
                }
                double rms = Math.sqrt(sum / (double) frame.length);
                Log.i(TAG, "MIC peak=" + peak + " rms=" + rms);
            }

            if (rawWritten < FRAME + CONTEXT) continue;

            int audioSamples = (int) Math.min(FRAME + CONTEXT, rawWritten);
            float[] audio = lastSamples(audioSamples);
            List<float[]> newMel = computeMel(audio);
            if (newMel == null) continue;

            // Preserve the 8-MEL-frame embedding stride used during initialization.
            for (int m = 3; m < newMel.size(); m++) {
                melBuffer.add(newMel.get(m));
                while (melBuffer.size() > 970)
                    melBuffer.remove(0);

                melFramesSinceEmbedding++;
                if (melFramesSinceEmbedding < 8 || melBuffer.size() < MEL_WINDOW)
                    continue;

                melFramesSinceEmbedding -= 8;
                int start = melBuffer.size() - MEL_WINDOW;
                float[] embedding = computeEmbedding(
                        melBuffer.subList(start, melBuffer.size()));
                if (embedding == null) continue;

                featureBuffer.add(embedding);
                while (featureBuffer.size() > 120)
                    featureBuffer.remove(0);

                predictionCount++;
                if (predictionCount <= 5) continue;

                float score = predict();
                if (predictionCount % 10 == 0)
                    Log.i(TAG, "SCORE=" + score + " THRESHOLD=" + threshold);

                if (score >= threshold &&
                        System.currentTimeMillis() - lastDetection > 2000) {
                    lastDetection = System.currentTimeMillis();
                    detected = true;
                    running = false;

                    final float result = score;
                    main.post(new Runnable() {
                        public void run() {
                            if (listener != null) listener.onDetected(result);
                        }
                    });
                    break;
                }
            }
        }
    }

    private void addRaw(short[] frame) {
        for (short sample : frame) {
            raw[rawPos] = sample;
            rawPos = (rawPos + 1) % raw.length;
        }
        rawWritten += frame.length;
    }

    private float[] lastSamples(int count) {
        float[] result = new float[count];
        int available = (int) Math.min(count, Math.min(raw.length, rawWritten));
        int pos = (rawPos - available + raw.length) % raw.length;

        for (int i = 0; i < available; i++) {
            result[count - available + i] = raw[pos];
            pos = (pos + 1) % raw.length;
        }
        return result;
    }

    private List<float[]> computeMel(float[] audio) throws Exception {
        try (OnnxTensor input = OnnxTensor.createTensor(
                env, FloatBuffer.wrap(audio),
                new long[]{1, audio.length})) {

            try (OrtSession.Result result =
                         melSession.run(java.util.Collections.singletonMap("input", input))) {

                OnnxTensor output = (OnnxTensor) result.get(0);
                long[] shape = output.getInfo().getShape();
                FloatBuffer values = output.getFloatBuffer();

                int frames = (int) shape[2];
                int bins = (int) shape[3];
                if (rawWritten == 0) Log.i(TAG, "MEL_SHAPE=" + java.util.Arrays.toString(shape));
            if (rawWritten == FRAME * 2)
                Log.i(TAG, "MEL_RUNTIME_SHAPE inputSamples=" + audio.length + " shape=" + java.util.Arrays.toString(shape));

                List<float[]> resultFrames = new ArrayList<>();

                for (int f = 0; f < frames; f++) {
                    float[] row = new float[bins];
                    for (int b = 0; b < bins; b++)
                        row[b] = values.get(f * bins + b) / 10.0f + 2.0f;
                    resultFrames.add(row);
                }
                return resultFrames;
            }
        }
    }

    private float[] computeEmbedding(List<float[]> window) throws Exception {
        float[] data = new float[MEL_WINDOW * MEL_BINS];

        for (int i = 0; i < MEL_WINDOW; i++)
            System.arraycopy(window.get(i), 0, data, i * MEL_BINS, MEL_BINS);

        try (OnnxTensor input = OnnxTensor.createTensor(
                env, FloatBuffer.wrap(data),
                new long[]{1, MEL_WINDOW, MEL_BINS, 1})) {

            try (OrtSession.Result result =
                         embeddingSession.run(
                                 java.util.Collections.singletonMap("input_1", input))) {

                FloatBuffer output = ((OnnxTensor) result.get(0)).getFloatBuffer();
                float[] embedding = new float[EMBEDDING];

                for (int i = 0; i < EMBEDDING; i++)
                    embedding[i] = output.get(i);

                return embedding;
            }
        }
    }

    private float predict() throws Exception {
        if (featureBuffer.size() < FEATURE_WINDOW) return 0f;

        float[] data = new float[FEATURE_WINDOW * EMBEDDING];
        int start = featureBuffer.size() - FEATURE_WINDOW;

        for (int i = 0; i < FEATURE_WINDOW; i++)
            System.arraycopy(featureBuffer.get(start + i), 0,
                    data, i * EMBEDDING, EMBEDDING);

        try (OnnxTensor input = OnnxTensor.createTensor(
                env, FloatBuffer.wrap(data),
                new long[]{1, FEATURE_WINDOW, EMBEDDING})) {

            try (OrtSession.Result result =
                         wakeSession.run(
                                 java.util.Collections.singletonMap(wakeInputName, input))) {

                return ((OnnxTensor) result.get(0)).getFloatBuffer().get(0);
            }
        }
    }

    public synchronized void stop() {
        running = false;

        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
        }

        if (worker != null && worker != Thread.currentThread()) {
            try { worker.join(2000); } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        worker = null;
        releaseRecorder();
    }

    private synchronized void releaseRecorder() {
        if (recorder != null) {
            try { recorder.stop(); } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
    }

    public synchronized void close() {
        stop();

        try { if (wakeSession != null) wakeSession.close(); } catch (Exception ignored) {}
        try { if (embeddingSession != null) embeddingSession.close(); } catch (Exception ignored) {}
        try { if (melSession != null) melSession.close(); } catch (Exception ignored) {}

        wakeSession = null;
        embeddingSession = null;
        melSession = null;
    }
}
