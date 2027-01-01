package com.healthmate.ai.remind;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** Гласово напомняне чрез вградения Text-to-Speech механизъм (локално, без интернет). */
public final class TtsSpeaker {

    private TtsSpeaker() {
    }

    public static void speak(Context ctx, String text, Runnable onDone) {
        final TextToSpeech[] holder = new TextToSpeech[1];
        final boolean[] finished = {false};
        final Runnable finish = () -> {
            if (finished[0]) return;
            finished[0] = true;
            try {
                if (holder[0] != null) holder[0].shutdown();
            } catch (Exception ignored) {
            }
            if (onDone != null) onDone.run();
        };

        try {
            holder[0] = new TextToSpeech(ctx.getApplicationContext(), status -> {
                try {
                    TextToSpeech tts = holder[0];
                    if (tts == null || status != TextToSpeech.SUCCESS) {
                        finish.run();
                        return;
                    }
                    int res = tts.setLanguage(new Locale("bg", "BG"));
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        // Няма български глас на устройството – опитваме с езика по подразбиране.
                        tts.setLanguage(Locale.getDefault());
                    }
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(String utteranceId) {
                        }

                        @Override
                        public void onDone(String utteranceId) {
                            finish.run();
                        }

                        @Override
                        public void onError(String utteranceId) {
                            finish.run();
                        }
                    });
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "hm_" + System.nanoTime());
                } catch (Exception e) {
                    finish.run();
                }
            });
        } catch (Exception e) {
            finish.run();
        }
    }
}
