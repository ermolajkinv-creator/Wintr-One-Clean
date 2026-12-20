package dev.rustfish.chess;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import java.util.Set;

/** Only speak the latest completed message, using an installed offline Russian voice. */
final class BotVoice {
    private final Context context;
    private final Runnable unavailable;
    private final Handler main = new Handler(Looper.getMainLooper());
    private TextToSpeech speaker;
    private String pending;
    private boolean ready;
    private int generation;

    BotVoice(Context context, Runnable unavailable) {
        this.context = context.getApplicationContext();
        this.unavailable = unavailable;
    }

    void speak(String text) {
        if (text.isEmpty()) return;
        pending = text.substring(0, Math.min(700, text.length()));
        if (ready) { play(); return; }
        if (speaker != null) return;
        final int request = ++generation;
        try {
            speaker = new TextToSpeech(context, status -> main.post(() -> {
                if (request != generation || speaker == null) return;
                if (status != TextToSpeech.SUCCESS || !selectRussian()) {
                    fail();
                    return;
                }
                ready = true;
                play();
            }));
        } catch (RuntimeException e) { fail(); }
    }

    private boolean selectRussian() {
        try {
            Set<Voice> voices = speaker.getVoices();
            if (voices == null) return false;
            for (Voice v : voices) {
                if ("ru".equals(v.getLocale().getLanguage()) && !v.isNetworkConnectionRequired()
                        && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                        && speaker.setVoice(v) == TextToSpeech.SUCCESS) return true;
            }
        } catch (RuntimeException ignored) {}
        return false;
    }

    private void play() {
        if (pending == null) return;
        if (speaker.speak(pending, TextToSpeech.QUEUE_FLUSH, null, "rustfish") == TextToSpeech.ERROR) {
            fail();
        }
        pending = null;
    }

    private void fail() {
        boolean notify = pending != null;
        close();
        if (notify) unavailable.run();
    }

    void stop() {
        pending = null;
        if (ready) speaker.stop();
    }

    void close() {
        ++generation;
        stop();
        if (speaker != null) speaker.shutdown();
        speaker = null;
        ready = false;
    }
}
