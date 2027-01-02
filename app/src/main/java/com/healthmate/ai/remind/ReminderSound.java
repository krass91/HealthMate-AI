package com.healthmate.ai.remind;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import com.healthmate.ai.R;

/**
 * Пуска мелодията за напомняне (res/raw/reminder_chime.wav) на алармения звуков канал.
 *
 * Използва USAGE_ALARM, за да се чува и когато телефонът е в безшумен режим, и я повтаря,
 * докато потребителят не натисне „Взето“/„Пропуснато“ или не отвори приложението.
 * След изтичане на зададеното време мелодията спира сама.
 */
public final class ReminderSound {

    private static final String TAG = "ReminderSound";
    public static final long MED_DURATION_MS = 25_000L;
    public static final long APPT_DURATION_MS = 15_000L;

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static final Runnable stopper = ReminderSound::stop;
    private static MediaPlayer player;

    private ReminderSound() {
    }

    /** Пуска мелодията (повтаряща се) за най-много maxMs милисекунди. */
    public static synchronized void start(Context context, long maxMs) {
        start(context, maxMs, 1f);
    }

    /** Пуска мелодията с избрана сила на звука (0..1) за най-много maxMs милисекунди. */
    public static synchronized void start(Context context, long maxMs, float volume) {
        final Context app = context.getApplicationContext();
        handler.removeCallbacks(stopper);
        stop();
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK);
            try (AssetFileDescriptor afd = app.getResources().openRawResourceFd(R.raw.reminder_chime)) {
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            }
            mp.setLooping(true);
            mp.setOnErrorListener((m, what, extra) -> {
                Log.w(TAG, "player error " + what + "/" + extra);
                stop();
                return true;
            });
            mp.prepare();
            float v = Math.max(0f, Math.min(1f, volume));
            mp.setVolume(v, v);
            mp.start();
            player = mp;
            handler.postDelayed(stopper, maxMs);
        } catch (Exception e) {
            Log.e(TAG, "cannot play reminder sound", e);
            stop();
        }
    }

    /** Променя силата на звука на текущата мелодия (напр. след като гласовото напомняне приключи). */
    public static synchronized void setVolume(float volume) {
        MediaPlayer mp = player;
        if (mp == null) return;
        try {
            float v = Math.max(0f, Math.min(1f, volume));
            mp.setVolume(v, v);
        } catch (Exception ignored) {
        }
    }

    /** Спира мелодията (ако свири). */
    public static synchronized void stop() {
        handler.removeCallbacks(stopper);
        MediaPlayer mp = player;
        player = null;
        if (mp != null) {
            try {
                if (mp.isPlaying()) mp.stop();
            } catch (Exception ignored) {
            }
            try {
                mp.release();
            } catch (Exception ignored) {
            }
        }
    }
}
