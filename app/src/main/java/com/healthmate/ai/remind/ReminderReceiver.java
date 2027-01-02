package com.healthmate.ai.remind;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.healthmate.ai.Prefs;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.util.ScheduleUtil;

/** Получава alarm сигналите и показва напомняне (и гласово, ако е включен режим за възрастни). */
public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String type = intent.getStringExtra("type");
        Db db = Db.get(context);

        if ("med".equals(type)) {
            long medId = intent.getLongExtra("medId", -1);
            int idx = intent.getIntExtra("timeIdx", 0);
            long scheduled = intent.getLongExtra("scheduled", System.currentTimeMillis());
            Medicine m = db.getMedicine(medId);
            if (m == null || !m.active) return;

            // Ако приемът вече е отбелязан (взет/пропуснат), не показваме напомняне,
            // а само планираме следващото.
            try {
                if (db.getIntakeFor(medId, scheduled) != null) {
                    ReminderScheduler.scheduleMedicine(context, m);
                    return;
                }
            } catch (Exception ignored) {
            }

            NotificationHelper.showMedReminder(context, m, idx, scheduled);
            // Планира следващото сработване за това лекарство.
            ReminderScheduler.scheduleMedicine(context, m);

            if (Prefs.isElder(context) && Prefs.isVoice(context)) {
                final PendingResult pending = goAsync();
                String spoken = "Време е за вашето лекарство. " + m.name
                        + (m.dose.isEmpty() ? "" : ", " + m.dose) + ".";
                TtsSpeaker.speak(context, spoken, pending::finish);
            }
        } else if ("appt".equals(type)) {
            long apptId = intent.getLongExtra("apptId", -1);
            boolean dayBefore = intent.getBooleanExtra("dayBefore", false);
            Appointment a = db.getAppointment(apptId);
            if (a == null || a.datetime <= System.currentTimeMillis() - 60_000L) return;
            NotificationHelper.showApptReminder(context, a, dayBefore);

            if (Prefs.isElder(context) && Prefs.isVoice(context)) {
                final PendingResult pending = goAsync();
                String spoken = (dayBefore ? "Утре имате преглед при " : "След един час имате преглед при ")
                        + a.doctor + ", " + ScheduleUtil.formatDateTime(a.datetime) + ".";
                TtsSpeaker.speak(context, spoken, pending::finish);
            }
        }
    }
}
