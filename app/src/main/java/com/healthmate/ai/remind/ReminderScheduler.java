package com.healthmate.ai.remind;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.List;

/** Планиране на точни напомняния през AlarmManager. */
public final class ReminderScheduler {

    public static final String ACTION_REMIND = "com.healthmate.ai.action.REMIND";
    public static final int REQ_MED_BASE = 10000;
    public static final int REQ_APPT_BASE = 700000;
    private static final int MAX_TIMES = 10;

    private ReminderScheduler() {
    }

    private static AlarmManager am(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }

    private static void setAlarm(Context c, int req, long at, Intent intent) {
        AlarmManager mgr = am(c);
        if (mgr == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, req, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            boolean exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || mgr.canScheduleExactAlarms();
            if (exact) {
                mgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            try {
                mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } catch (Exception ignored) {
            }
        }
    }

    private static void cancelAlarm(Context c, int req, Intent intent) {
        AlarmManager mgr = am(c);
        if (mgr == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, req, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            mgr.cancel(pi);
            pi.cancel();
        }
    }

    private static Intent medIntent(Context c, long medId, int timeIdx, long scheduled) {
        return new Intent(c, ReminderReceiver.class)
                .setAction(ACTION_REMIND)
                .putExtra("type", "med")
                .putExtra("medId", medId)
                .putExtra("timeIdx", timeIdx)
                .putExtra("scheduled", scheduled);
    }

    private static Intent apptIntent(Context c, long apptId, boolean dayBefore) {
        return new Intent(c, ReminderReceiver.class)
                .setAction(ACTION_REMIND)
                .putExtra("type", "appt")
                .putExtra("apptId", apptId)
                .putExtra("dayBefore", dayBefore);
    }

    public static void cancelMedicine(Context c, long medId) {
        for (int i = 0; i < MAX_TIMES; i++) {
            cancelAlarm(c, REQ_MED_BASE + (int) medId * 10 + i, medIntent(c, medId, i, 0));
        }
    }

    public static void scheduleMedicine(Context c, Medicine m) {
        cancelMedicine(c, m.id);
        if (!m.active) return;
        List<int[]> times = ScheduleUtil.parseTimes(m.times);
        boolean[] days = ScheduleUtil.parseDays(m.days);
        long now = System.currentTimeMillis();
        Db db = Db.get(c);
        for (int i = 0; i < times.size() && i < MAX_TIMES; i++) {
            int[] t = times.get(i);
            long next = ScheduleUtil.nextFor(t[0], t[1], days, now);
            // Ако приемът вече е отбелязан (напр. взет по-рано с бутона „Взето“),
            // пропускаме го и планираме напомняне за следващия.
            for (int guard = 0; guard < 12 && next > 0 && db.getIntakeFor(m.id, next) != null; guard++) {
                next = ScheduleUtil.nextFor(t[0], t[1], days, next);
            }
            if (next > 0) {
                setAlarm(c, REQ_MED_BASE + (int) m.id * 10 + i, next,
                        medIntent(c, m.id, i, next));
            }
        }
    }

    public static void cancelAppointment(Context c, long apptId) {
        cancelAlarm(c, REQ_APPT_BASE + (int) apptId * 2, apptIntent(c, apptId, true));
        cancelAlarm(c, REQ_APPT_BASE + (int) apptId * 2 + 1, apptIntent(c, apptId, false));
    }

    public static void scheduleAppointment(Context c, Appointment a) {
        cancelAppointment(c, a.id);
        long now = System.currentTimeMillis();
        if (a.datetime <= now) return;
        long dayBefore = a.datetime - 24L * 3600_000L;
        long hourBefore = a.datetime - 3600_000L;
        if (dayBefore > now) {
            setAlarm(c, REQ_APPT_BASE + (int) a.id * 2, dayBefore, apptIntent(c, a.id, true));
        }
        if (hourBefore > now) {
            setAlarm(c, REQ_APPT_BASE + (int) a.id * 2 + 1, hourBefore, apptIntent(c, a.id, false));
        }
    }

    public static void rescheduleAll(Context c) {
        Db db = Db.get(c);
        for (Medicine m : db.getMedicines(false)) scheduleMedicine(c, m);
        for (Appointment a : db.getAppointments()) scheduleAppointment(c, a);
    }
}
