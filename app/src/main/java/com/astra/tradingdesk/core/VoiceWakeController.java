package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Foreground-only IRIS wake-word listener.
 * Uses Android's on-device speech recognizer when available.
 * The microphone is active only while the user has enabled wake mode
 * and the IRIS assistant screen is visible.
 */
public final class VoiceWakeController {
    public interface Listener {
        void onWakeWord();
        void onCommand(String command);
        void onUnavailable(String reason);
    }

    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean enabled = false;
    private boolean commandMode = false;
    private boolean restarting = false;

    public VoiceWakeController(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    public boolean isAvailable() {
        return SpeechRecognizer.isRecognitionAvailable(context)
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(context);
    }

    public void start() {
        stopRecognizer();
        if (!isAvailable()) {
            listener.onUnavailable("Bu cihazda çevrimdışı ses tanıma hizmeti bulunamadı.");
            return;
        }
        try {
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) { }
                @Override public void onBeginningOfSpeech() { }
                @Override public void onRmsChanged(float rmsdB) { }
                @Override public void onBufferReceived(byte[] buffer) { }
                @Override public void onEndOfSpeech() { }
                @Override public void onEvent(int eventType, Bundle params) { }

                @Override public void onError(int error) {
                    if (!enabled) return;
                    if (commandMode) {
                        commandMode = false;
                        scheduleWakeListening();
                    } else {
                        scheduleWakeListening();
                    }
                }

                @Override public void onResults(Bundle results) {
                    if (!enabled) return;
                    ArrayList<String> matches = results == null ? null
                            : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String spoken = matches == null || matches.isEmpty() ? "" : matches.get(0);
                    if (commandMode) {
                        commandMode = false;
                        if (!spoken.trim().isEmpty()) listener.onCommand(spoken.trim());
                        scheduleWakeListening();
                    } else if (containsWakeWord(spoken)) {
                        commandMode = true;
                        listener.onWakeWord();
                    } else {
                        scheduleWakeListening();
                    }
                }

                @Override public void onPartialResults(Bundle partialResults) {
                    if (!enabled || commandMode || partialResults == null) return;
                    ArrayList<String> matches = partialResults.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty() && containsWakeWord(matches.get(0))) {
                        commandMode = true;
                        try { recognizer.stopListening(); } catch (Exception ignored) { }
                        listener.onWakeWord();
                    }
                }
            });
            enabled = true;
            commandMode = false;
            listen();
        } catch (Exception error) {
            enabled = false;
            stopRecognizer();
            listener.onUnavailable("Çevrimdışı ses tanıma başlatılamadı: " + error.getMessage());
        }
    }

    public void listenForCommand() {
        if (!enabled || recognizer == null) return;
        commandMode = true;
        listen();
    }

    public void stop() {
        enabled = false;
        commandMode = false;
        main.removeCallbacksAndMessages(null);
        stopRecognizer();
    }

    private void listen() {
        if (!enabled || recognizer == null) return;
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR");
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
            recognizer.startListening(intent);
        } catch (Exception error) {
            scheduleWakeListening();
        }
    }

    private void scheduleWakeListening() {
        if (!enabled || restarting) return;
        restarting = true;
        main.postDelayed(() -> {
            restarting = false;
            if (enabled) {
                commandMode = false;
                listen();
            }
        }, 650);
    }

    private boolean containsWakeWord(String phrase) {
        if (phrase == null) return false;
        String normalized = phrase.toLowerCase(Locale.ROOT)
                .replace('ı', 'i').replace('İ', 'i');
        return normalized.matches(".*\\biris\\b.*")
                || normalized.startsWith("iris")
                || normalized.contains(" hey iris")
                || normalized.contains("ey iris");
    }

    private void stopRecognizer() {
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) { }
            try { recognizer.destroy(); } catch (Exception ignored) { }
            recognizer = null;
        }
    }
}
