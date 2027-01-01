package com.healthmate.ai;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.util.ScheduleUtil;

public class MainActivity extends BaseActivity {

    private TextView tvDate, tvDoseName, tvDoseWhen, tvDoseSub, tvApptName, tvApptWhen, tvStats, tvNotifWarning;
    private SwitchMaterial switchElder;
    private MaterialButton btnMeds, btnAppts, btnAssistant, btnSettings, btnCaregiver, btnLock;

    private final ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> updateNotifWarning());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvDate = findViewById(R.id.tvDate);
        tvDoseName = findViewById(R.id.tvDoseName);
        tvDoseWhen = findViewById(R.id.tvDoseWhen);
        tvDoseSub = findViewById(R.id.tvDoseSub);
        tvApptName = findViewById(R.id.tvApptName);
        tvApptWhen = findViewById(R.id.tvApptWhen);
        tvStats = findViewById(R.id.tvStats);
        tvNotifWarning = findViewById(R.id.tvNotifWarning);
        switchElder = findViewById(R.id.switchElder);
        btnMeds = findViewById(R.id.btnMeds);
        btnAppts = findViewById(R.id.btnAppts);
        btnAssistant = findViewById(R.id.btnAssistant);
        btnSettings = findViewById(R.id.btnSettings);
        btnCaregiver = findViewById(R.id.btnCaregiver);
        btnLock = findViewById(R.id.btnLock);

        btnMeds.setOnClickListener(v -> startActivity(new Intent(this, MedicinesActivity.class)));
        btnAppts.setOnClickListener(v -> startActivity(new Intent(this, AppointmentsActivity.class)));
        btnAssistant.setOnClickListener(v -> startActivity(new Intent(this, AssistantActivity.class)));
        btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        btnLock.setOnClickListener(v -> {
            if (Prefs.hasPin(this)) {
                Prefs.setLocked(this, true);
                startActivity(new Intent(this, LoginActivity.class));
            } else {
                startActivity(new Intent(this, SettingsActivity.class));
            }
        });
        btnCaregiver.setOnClickListener(v -> sendCaregiverMessage());

        switchElder.setChecked(Prefs.isElder(this));
        switchElder.setOnCheckedChangeListener((b, checked) -> {
            if (checked == Prefs.isElder(this)) return;
            Prefs.setElder(this, checked);
            if (checked) Prefs.setVoice(this, true);
            recreate();
        });

        tvNotifWarning.setOnClickListener(v -> openNotificationSettings());

        elderSize(btnMeds, btnAppts, btnAssistant, btnCaregiver, btnSettings);

        if (!Prefs.isOnboarded(this)) showWelcome();
    }

    private void showWelcome() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Добре дошли в HealthMate AI")
                .setMessage("Това е личен здравен асистент на български език.\n\n"
                        + "• Напомня ви за лекарства и прегледи.\n"
                        + "• AI асистентът изпълнява команди – записва лекарства и прегледи по ваше описание – и НЕ дава медицински съвети, диагнози или лечение. Не използва интернет.\n"
                        + "• Здравните данни се пазят шифрирани само на това устройство. Можете да ги изтриете или експортирате по всяко време от Настройки.\n"
                        + "• При спешност звънете на 112.\n\n"
                        + "Продължавайки, потвърждавате, че сте запознати с тези условия.")
                .setCancelable(false)
                .setPositiveButton("Разбрах", (d, w) -> {
                    Prefs.setOnboarded(this);
                    askNotificationPermission();
                })
                .show();
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        askExactAlarm();
    }

    private void askExactAlarm() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = getSystemService(AlarmManager.class);
            if (am != null && !am.canScheduleExactAlarms() && !Prefs.isExactAsked(this)) {
                Prefs.setExactAsked(this);
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Точни напомняния")
                        .setMessage("За да получавате напомнянията точно в избрания час, разрешете „Аларми и напомняния“ за HealthMate AI в системните настройки.")
                        .setPositiveButton("Отвори настройките", (d, w) -> {
                            try {
                                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:" + getPackageName())));
                            } catch (Exception ignored) {
                            }
                        })
                        .setNegativeButton("По-късно", null)
                        .show();
            }
        }
    }

    private void openNotificationSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        }
    }

    private void updateNotifWarning() {
        boolean enabled = NotificationManagerCompat.from(this).areNotificationsEnabled();
        tvNotifWarning.setVisibility(enabled ? View.GONE : View.VISIBLE);
    }

    private void refresh() {
        tvDate.setText(ScheduleUtil.todayLabel());
        Db db = Db.get(this);
        long now = System.currentTimeMillis();

        // Следващ прием
        Medicine best = null;
        long bestAt = -1;
        for (Medicine m : db.getMedicines(true)) {
            long at = ScheduleUtil.nextOccurrence(m.times, m.days, now);
            if (at > 0 && (bestAt < 0 || at < bestAt)) {
                bestAt = at;
                best = m;
            }
        }
        if (best == null) {
            tvDoseName.setText("Няма планирани приеми");
            tvDoseWhen.setText("");
            tvDoseSub.setText("Добавете лекарство, за да получавате напомняния.");
        } else {
            tvDoseName.setText(best.name);
            tvDoseWhen.setText(ScheduleUtil.humanFuture(bestAt) + " · " + ScheduleUtil.formatTime(bestAt));
            String sub = (best.dose.isEmpty() ? "" : best.dose + " · ") + ScheduleUtil.daysLabel(best.days);
            tvDoseSub.setText(sub);
        }

        // Следващ преглед
        Appointment next = null;
        for (Appointment a : db.getAppointments()) {
            if (a.datetime > now) {
                next = a;
                break;
            }
        }
        if (next == null) {
            tvApptName.setText("Няма насрочени прегледи");
            tvApptWhen.setText("");
        } else {
            tvApptName.setText(next.doctor.isEmpty() ? "Преглед" : next.doctor);
            tvApptWhen.setText(ScheduleUtil.humanFuture(next.datetime)
                    + (next.place.isEmpty() ? "" : " · " + next.place));
        }

        // Днешна статистика
        int[] c = db.todayCounts();
        if (c[0] == 0 && c[1] == 0) {
            tvStats.setText("Днес: още няма отбелязани приеми");
        } else {
            tvStats.setText("Днес: взети " + c[0] + " · пропуснати " + c[1]);
        }

        // Близък човек
        btnCaregiver.setVisibility(Prefs.hasCaregiverConsent(this) ? View.VISIBLE : View.GONE);

        switchElder.setChecked(Prefs.isElder(this));
        updateNotifWarning();
    }

    private void sendCaregiverMessage() {
        String phone = Prefs.getCaregiverPhone(this);
        if (phone.isEmpty()) return;
        String name = Prefs.getCaregiverName(this);
        String msg = "Здравей" + (name.isEmpty() ? "" : " " + name) + "! Съобщение от HealthMate AI: "
                + "искам да знаеш как се справям с приема на лекарствата си. Ще се свържа с теб при нужда.";
        try {
            Intent sms = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phone));
            sms.putExtra("sms_body", msg);
            startActivity(sms);
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Препланира напомнянията при всяко отваряне – така нито едно не се губи
        // след смяна на часа, рестарт или обновяване на приложението.
        ReminderScheduler.rescheduleAll(this);
        refresh();
        if (Prefs.isOnboarded(this) && !Prefs.isLocked(this)) askExactAlarm();
    }
}
