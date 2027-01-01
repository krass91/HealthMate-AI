package com.healthmate.ai.remind;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.telephony.SmsManager;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;

/** Изпращане на SMS до близък човек – само след изрично съгласие и разрешение. */
public final class SmsSender {

    private SmsSender() {
    }

    public static boolean canSend(Context c) {
        return ContextCompat.checkSelfPermission(c, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Връща true, ако SMS е предадено на телефонията. */
    public static boolean send(Context c, String phone, String message) {
        if (!canSend(c)) return false;
        try {
            SmsManager sm = SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(message);
            if (parts.size() > 1) {
                sm.sendMultipartTextMessage(phone, null, parts, null, null);
            } else {
                sm.sendTextMessage(phone, null, message, null, null);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
