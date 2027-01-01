package com.healthmate.ai;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Настройки и защитни флагове. Всичко остава само на устройството. */
public final class Prefs {

    private static final String FILE = "hm_prefs";
    private static final String K_PIN_HASH = "pin_hash";
    private static final String K_PIN_SALT = "pin_salt";
    private static final String K_LOCKED = "locked";
    private static final String K_ELDER = "elder";
    private static final String K_VOICE = "voice";
    private static final String K_CG_NAME = "cg_name";
    private static final String K_CG_PHONE = "cg_phone";
    private static final String K_CG_CONSENT = "cg_consent";
    private static final String K_SCREENSHOT_LOCK = "screenshot_lock";
    private static final String K_FAIL_COUNT = "fail_count";
    private static final String K_LOCK_UNTIL = "lock_until";
    private static final String K_ONBOARDED = "onboarded";
    private static final String K_EXACT_ASKED = "exact_asked";

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---------- Заключване с PIN ----------

    public static boolean hasPin(Context c) {
        return sp(c).contains(K_PIN_HASH);
    }

    private static String pbkdf2(String pin, byte[] salt) {
        String[] algs = {"PBKDF2WithHmacSHA256", "PBKDF2WithHmacSHA1"};
        for (String alg : algs) {
            try {
                SecretKeyFactory f = SecretKeyFactory.getInstance(alg);
                PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 120000, 256);
                return android.util.Base64.encodeToString(f.generateSecret(spec).getEncoded(), android.util.Base64.NO_WRAP);
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    public static void setPin(Context c, String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP);
        sp(c).edit()
                .putString(K_PIN_HASH, pbkdf2(pin, salt))
                .putString(K_PIN_SALT, saltB64)
                .putInt(K_FAIL_COUNT, 0)
                .putLong(K_LOCK_UNTIL, 0)
                .putBoolean(K_LOCKED, false)
                .apply();
    }

    public static void clearPin(Context c) {
        sp(c).edit().remove(K_PIN_HASH).remove(K_PIN_SALT)
                .putInt(K_FAIL_COUNT, 0).putLong(K_LOCK_UNTIL, 0).putBoolean(K_LOCKED, false).apply();
    }

    public static boolean checkPin(Context c, String pin) {
        String hash = sp(c).getString(K_PIN_HASH, null);
        String saltB64 = sp(c).getString(K_PIN_SALT, null);
        if (hash == null || saltB64 == null) return false;
        byte[] salt = android.util.Base64.decode(saltB64, android.util.Base64.NO_WRAP);
        return Arrays.equals(hash.getBytes(), pbkdf2(pin, salt).getBytes());
    }

    /** Колко милисекунди остават до края на блокировката след грешни опити. */
    public static long lockRemainingMs(Context c) {
        long until = sp(c).getLong(K_LOCK_UNTIL, 0);
        return Math.max(0, until - System.currentTimeMillis());
    }

    /** Записва грешен опит. Връща оставащи опити до временно блокиране. */
    public static int registerFailedAttempt(Context c) {
        int fails = sp(c).getInt(K_FAIL_COUNT, 0) + 1;
        SharedPreferences.Editor e = sp(c).edit().putInt(K_FAIL_COUNT, fails);
        if (fails >= 5) {
            long until = System.currentTimeMillis() + 30_000L;
            e.putLong(K_LOCK_UNTIL, until).putInt(K_FAIL_COUNT, 0);
            e.apply();
            return 0;
        }
        e.apply();
        return 5 - fails;
    }

    public static void resetFailedAttempts(Context c) {
        sp(c).edit().putInt(K_FAIL_COUNT, 0).putLong(K_LOCK_UNTIL, 0).apply();
    }

    public static boolean isLocked(Context c) {
        return sp(c).getBoolean(K_LOCKED, true);
    }

    public static void setLocked(Context c, boolean locked) {
        sp(c).edit().putBoolean(K_LOCKED, locked).apply();
    }

    public static boolean isScreenshotLock(Context c) {
        return sp(c).getBoolean(K_SCREENSHOT_LOCK, true);
    }

    public static void setScreenshotLock(Context c, boolean v) {
        sp(c).edit().putBoolean(K_SCREENSHOT_LOCK, v).apply();
    }

    // ---------- Режим за възрастни хора ----------

    public static boolean isElder(Context c) {
        return sp(c).getBoolean(K_ELDER, false);
    }

    public static void setElder(Context c, boolean v) {
        sp(c).edit().putBoolean(K_ELDER, v).apply();
    }

    public static boolean isVoice(Context c) {
        return sp(c).getBoolean(K_VOICE, true);
    }

    public static void setVoice(Context c, boolean v) {
        sp(c).edit().putBoolean(K_VOICE, v).apply();
    }

    // ---------- Близък човек (само с изрично съгласие) ----------

    public static String getCaregiverName(Context c) {
        return sp(c).getString(K_CG_NAME, "");
    }

    public static String getCaregiverPhone(Context c) {
        return sp(c).getString(K_CG_PHONE, "");
    }

    public static boolean hasCaregiverConsent(Context c) {
        return sp(c).getBoolean(K_CG_CONSENT, false)
                && !getCaregiverPhone(c).trim().isEmpty();
    }

    public static void setCaregiver(Context c, String name, String phone, boolean consent) {
        sp(c).edit()
                .putString(K_CG_NAME, name == null ? "" : name.trim())
                .putString(K_CG_PHONE, phone == null ? "" : phone.trim())
                .putBoolean(K_CG_CONSENT, consent)
                .apply();
    }

    // ---------- Първо стартиране ----------

    public static boolean isOnboarded(Context c) {
        return sp(c).getBoolean(K_ONBOARDED, false);
    }

    public static void setOnboarded(Context c) {
        sp(c).edit().putBoolean(K_ONBOARDED, true).apply();
    }

    public static boolean isExactAsked(Context c) {
        return sp(c).getBoolean(K_EXACT_ASKED, false);
    }

    public static void setExactAsked(Context c) {
        sp(c).edit().putBoolean(K_EXACT_ASKED, true).apply();
    }
}
