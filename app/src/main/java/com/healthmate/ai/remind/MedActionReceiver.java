package com.healthmate.ai.remind;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.NotificationManagerCompat;

import com.healthmate.ai.Prefs;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.util.ScheduleUtil;

/** Обработва бутоните „Взето“ и „Пропуснато“ директно от нотификацията. */
public class MedActionReceiver extends BroadcastReceiver {

    public static final String ACTION = "com.healthmate.ai.action.MED_ACTION";
    private static final String TAG = "MedAction";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        // Потребителят реагира – мелодията на напомнянето спира.
        ReminderSound.stop();
        long medId = intent.getLongExtra("medId", -1);
        String medName = intent.getStringExtra("medName");
        if (medName == null) medName = "";
        String status = intent.getStringExtra("status");
        if (!"taken".equals(status) && !"skipped".equals(status)) return;
        int notifId = intent.getIntExtra("notifId", -1);
        long scheduled = intent.getLongExtra("scheduled", System.currentTimeMillis());
        Log.i(TAG, "action status=" + status + " medId=" + medId + " notifId=" + notifId);

        try {
            Db.get(context).logIntake(medId, medName, status, scheduled);
        } catch (Exception e) {
            Log.e(TAG, "logIntake failed", e);
        }
        if (notifId > 0) {
            try {
                NotificationManagerCompat.from(context).cancel(notifId);
            } catch (Exception e) {
                Log.e(TAG, "cancel failed", e);
            }
        }

        boolean taken = "taken".equals(status);
        Toast.makeText(context, taken ? "Отбелязано: Взето" : "Отбелязано: Пропуснато", Toast.LENGTH_SHORT).show();

        if (!taken && Prefs.hasCaregiverConsent(context)) {
            String phone = Prefs.getCaregiverPhone(context);
            String who = Prefs.getCaregiverName(context);
            String msg = "HealthMate AI: " + medName + " НЕ е прието в " + ScheduleUtil.formatTime(scheduled)
                    + ". Моля, свържете се с " + (who.isEmpty() ? "близкия си" : who) + ".";
            if (!SmsSender.send(context, phone, msg)) {
                NotificationHelper.showCaregiverFallback(context, phone, msg);
            }
        }
    }
}
