package com.healthmate.ai.remind;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.healthmate.ai.MedicinesActivity;
import com.healthmate.ai.R;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.util.ScheduleUtil;

/** Изграждане на нотификациите за лекарства и прегледи. */
public final class NotificationHelper {

    public static final String CH_MEDS = "meds_reminders_v2";
    public static final String CH_APPTS = "appts_reminders_v2";
    public static final String CH_CARE = "caregiver_v2";

    private static final int COLOR = 0xFF0E7C66;

    private NotificationHelper() {
    }

    public static void createChannels(Context ctx) {
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null) return;

        // Премахва старите канали (от версии без мелодия), за да не остават излишни в настройките.
        nm.deleteNotificationChannel("meds_reminders");
        nm.deleteNotificationChannel("appts_reminders");
        nm.deleteNotificationChannel("caregiver");

        // Каналите за лекарства и прегледи са без собствен звук: мелодията се пуска отделно
        // от ReminderSound на алармения звуков канал, за да се чува и в безшумен режим, и да
        // се повтаря, докато потребителят не реагира.
        NotificationChannel meds = new NotificationChannel(CH_MEDS, "Напомняния за лекарства", NotificationManager.IMPORTANCE_HIGH);
        meds.setDescription("Известия кога е време да вземете лекарството си. При напомняне приложението пуска мелодия.");
        meds.setSound(null, null);
        meds.enableVibration(true);
        meds.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
        meds.setLockscreenVisibility(android.app.Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(meds);

        NotificationChannel appts = new NotificationChannel(CH_APPTS, "Напомняния за прегледи", NotificationManager.IMPORTANCE_HIGH);
        appts.setDescription("Известия за предстоящи медицински прегледи. При напомняне приложението пуска мелодия.");
        appts.setSound(null, null);
        appts.enableVibration(true);
        appts.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
        appts.setLockscreenVisibility(android.app.Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannel(appts);

        // Каналът за близък човек ползва същата мелодия като звук на известието.
        Uri chime = Uri.parse("android.resource://" + ctx.getPackageName() + "/" + R.raw.reminder_chime);
        AudioAttributes alarmAttrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        NotificationChannel care = new NotificationChannel(CH_CARE, "Уведомяване на близък", NotificationManager.IMPORTANCE_DEFAULT);
        care.setDescription("Напомняне да уведомите близък човек.");
        care.setSound(chime, alarmAttrs);
        nm.createNotificationChannel(care);
    }

    private static int medNotifId(long medId, int timeIdx) {
        return 10000 + (int) medId * 10 + timeIdx;
    }

    /** Публична версия без здравна информация – показва се само на заключен екран. */
    private static NotificationCompat.Builder publicVersion(Context ctx, String title) {
        return new NotificationCompat.Builder(ctx, CH_MEDS)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(COLOR)
                .setContentTitle("HealthMate AI")
                .setContentText("Имате напомняне. Отворете приложението, за да го видите.");
    }

    public static void showMedReminder(Context ctx, Medicine m, int timeIdx, long scheduled) {
        Intent open = new Intent(ctx, MedicinesActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent taken = new Intent(ctx, MedActionReceiver.class).setAction(MedActionReceiver.ACTION)
                .putExtra("medId", m.id).putExtra("medName", m.name)
                .putExtra("status", "taken").putExtra("notifId", medNotifId(m.id, timeIdx))
                .putExtra("scheduled", scheduled).putExtra("timeIdx", timeIdx);
        PendingIntent piTaken = PendingIntent.getBroadcast(ctx, 20000 + (int) m.id * 10 + timeIdx, taken,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent skipped = new Intent(ctx, MedActionReceiver.class).setAction(MedActionReceiver.ACTION)
                .putExtra("medId", m.id).putExtra("medName", m.name)
                .putExtra("status", "skipped").putExtra("notifId", medNotifId(m.id, timeIdx))
                .putExtra("scheduled", scheduled).putExtra("timeIdx", timeIdx);
        PendingIntent piSkipped = PendingIntent.getBroadcast(ctx, 30000 + (int) m.id * 10 + timeIdx, skipped,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String text = m.name + (m.dose.isEmpty() ? "" : " — " + m.dose);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CH_MEDS)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(COLOR)
                .setContentTitle("Време е за лекарство")
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text + "\nЧас: " + ScheduleUtil.formatTime(scheduled)))
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion(ctx, "Време е за лекарство").build())
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .addAction(0, "Взето", piTaken)
                .addAction(0, "Пропуснато", piSkipped);

        notifySafe(ctx, medNotifId(m.id, timeIdx), b.build());
    }

    public static void showApptReminder(Context ctx, Appointment a, boolean dayBefore) {
        int notifId = 700000 + (int) a.id * 2 + (dayBefore ? 0 : 1);
        Intent open = new Intent(ctx, MedicinesActivity.class); // резервно
        Intent appts = new Intent(ctx, com.healthmate.ai.AppointmentsActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 2, appts,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String title = dayBefore ? "Преглед утре" : "Преглед след 1 час";
        String text = a.doctor + " · " + ScheduleUtil.formatDateTime(a.datetime)
                + (a.place.isEmpty() ? "" : "\n" + a.place);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CH_APPTS)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(COLOR)
                .setContentTitle(title)
                .setContentText(a.doctor + " · " + ScheduleUtil.formatDateTime(a.datetime))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion(ctx, title).build())
                .setContentIntent(openPi)
                .setAutoCancel(true);

        notifySafe(ctx, notifId, b.build());
    }

    /** Уведомление с бутон за отваряне на SMS до близък (когато няма разрешение за пряко изпращане). */
    public static void showCaregiverFallback(Context ctx, String phone, String message) {
        Intent sms = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:" + phone))
                .putExtra("sms_body", message);
        PendingIntent pi = PendingIntent.getActivity(ctx, 3, sms,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CH_CARE)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(COLOR)
                .setContentTitle("Уведомете близкия си")
                .setContentText("Натиснете, за да изпратите SMS със съобщение за пропуснат прием.")
                .setContentIntent(pi)
                .setAutoCancel(true);
        notifySafe(ctx, 9001, b.build());
    }

    private static void notifySafe(Context ctx, int id, android.app.Notification n) {
        try {
            if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return;
            NotificationManagerCompat.from(ctx).notify(id, n);
        } catch (SecurityException ignored) {
            // Няма разрешение за известия – потребителят ще види напомнянето в приложението.
        }
    }
}
