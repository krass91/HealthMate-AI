package com.healthmate.ai;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Intake;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.remind.SmsSender;
import com.healthmate.ai.util.ScheduleUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

public class SettingsActivity extends BaseActivity {

    private SwitchMaterial swPin, swScreenshot, swElder, swVoice;
    private MaterialButton btnChangePin, btnSaveCaregiver, btnTestCaregiver, btnExport, btnPrivacy, btnDeleteAll;
    private TextInputEditText etCgName, etCgPhone;
    private MaterialCheckBox cbConsent;
    private boolean binding = true;

    private final ActivityResultLauncher<String> smsPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                saveCaregiverNow(granted);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Настройки");
        toolbar.setNavigationOnClickListener(v -> finish());

        swPin = findViewById(R.id.swPin);
        swScreenshot = findViewById(R.id.swScreenshot);
        swElder = findViewById(R.id.swElder);
        swVoice = findViewById(R.id.swVoice);
        btnChangePin = findViewById(R.id.btnChangePin);
        btnSaveCaregiver = findViewById(R.id.btnSaveCaregiver);
        btnTestCaregiver = findViewById(R.id.btnTestCaregiver);
        btnExport = findViewById(R.id.btnExport);
        btnPrivacy = findViewById(R.id.btnPrivacy);
        btnDeleteAll = findViewById(R.id.btnDeleteAll);
        etCgName = findViewById(R.id.etCgName);
        etCgPhone = findViewById(R.id.etCgPhone);
        cbConsent = findViewById(R.id.cbConsent);

        // ---- Сигурност ----
        swPin.setOnCheckedChangeListener((b, checked) -> {
            if (binding) return;
            if (checked) {
                pinDialog(0, () -> Toast.makeText(this, "PIN кодът е зададен.", Toast.LENGTH_SHORT).show());
            } else {
                pinDialog(2, () -> Toast.makeText(this, "Заключването с PIN е изключено.", Toast.LENGTH_SHORT).show());
            }
        });
        btnChangePin.setOnClickListener(v -> pinDialog(1, () -> Toast.makeText(this, "PIN кодът е сменен.", Toast.LENGTH_SHORT).show()));

        swScreenshot.setOnCheckedChangeListener((b, checked) -> {
            if (binding) return;
            Prefs.setScreenshotLock(this, checked);
            recreate();
        });

        // ---- Режим за възрастни ----
        swElder.setOnCheckedChangeListener((b, checked) -> {
            if (binding) return;
            Prefs.setElder(this, checked);
            if (checked) Prefs.setVoice(this, true);
            recreate();
        });
        swVoice.setOnCheckedChangeListener((b, checked) -> {
            if (binding) return;
            Prefs.setVoice(this, checked);
            if (checked && !Prefs.isElder(this)) {
                Toast.makeText(this, "Гласовите напомняния се използват в режим за възрастни хора.", Toast.LENGTH_LONG).show();
            }
        });

        // ---- Близък човек ----
        btnSaveCaregiver.setOnClickListener(v -> onSaveCaregiver());
        btnTestCaregiver.setOnClickListener(v -> sendTestSms());
        cbConsent.setOnCheckedChangeListener((b, checked) -> refreshCaregiverButtons());

        // ---- Данни ----
        btnExport.setOnClickListener(v -> confirmExport());
        btnPrivacy.setOnClickListener(v -> startActivity(new Intent(this, PrivacyActivity.class)));
        btnDeleteAll.setOnClickListener(v -> confirmDeleteAll());

        elderSize(btnSaveCaregiver, btnTestCaregiver, btnExport, btnPrivacy, btnDeleteAll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    private void refreshUi() {
        binding = true;
        swPin.setChecked(Prefs.hasPin(this));
        btnChangePin.setVisibility(Prefs.hasPin(this) ? View.VISIBLE : View.GONE);
        swScreenshot.setChecked(Prefs.isScreenshotLock(this));
        swElder.setChecked(Prefs.isElder(this));
        swVoice.setChecked(Prefs.isVoice(this));

        etCgName.setText(Prefs.getCaregiverName(this));
        etCgPhone.setText(Prefs.getCaregiverPhone(this));
        cbConsent.setChecked(Prefs.hasCaregiverConsent(this));
        refreshCaregiverButtons();
        binding = false;
    }

    // ---------------- PIN диалози ----------------

    /**
     * mode 0 = задай нов PIN (нов + потвърди), 1 = смени (стар + нов + потвърди), 2 = изключи (само стар).
     */
    private void pinDialog(int mode, Runnable onOk) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(22);
        box.setPadding(pad, dp(8), pad, 0);

        EditText oldPin = null, newPin = null, confirmPin = null;
        if (mode == 1 || mode == 2) {
            oldPin = pinField("Текущ PIN");
            box.addView(oldPin);
        }
        if (mode == 0 || mode == 1) {
            newPin = pinField("Нов PIN (4 цифри)");
            confirmPin = pinField("Повтори новия PIN");
            box.addView(newPin);
            box.addView(confirmPin);
        }

        String title = mode == 0 ? "Задай PIN код" : mode == 1 ? "Смени PIN кода" : "Изключи заключването";
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Потвърди", null)
                .create();

        final EditText fOld = oldPin, fNew = newPin, fConf = confirmPin;
        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (fOld != null) {
                long remain = Prefs.lockRemainingMs(this);
                if (remain > 0) {
                    fOld.setError("Опитайте отново след " + ((remain + 999) / 1000) + " сек.");
                    return;
                }
                if (!Prefs.checkPin(this, fOld.getText().toString())) {
                    int left = Prefs.registerFailedAttempt(this);
                    fOld.setError(left > 0 ? "Грешен PIN. Остават " + left + " опита." : "Твърде много грешни опити.");
                    return;
                }
                Prefs.resetFailedAttempts(this);
            }
            if (mode == 0 || mode == 1) {
                String n = fNew.getText().toString();
                String c = fConf.getText().toString();
                if (n.length() != 4) {
                    fNew.setError("PIN кодът трябва да е точно 4 цифри.");
                    return;
                }
                if (!n.equals(c)) {
                    fConf.setError("Двата PIN кода не съвпадат.");
                    return;
                }
                Prefs.setPin(this, n);
            } else {
                Prefs.clearPin(this);
            }
            dialog.dismiss();
            refreshUi();
            if (onOk != null) onOk.run();
        }));
        dialog.setOnCancelListener(d -> refreshUi());
        dialog.show();
    }

    private EditText pinField(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        et.setTextSize(20);
        et.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        lp.bottomMargin = dp(6);
        et.setLayoutParams(lp);
        return et;
    }

    // ---------------- Близък човек ----------------

    private void refreshCaregiverButtons() {
        boolean has = Prefs.hasCaregiverConsent(this);
        btnTestCaregiver.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void onSaveCaregiver() {
        String name = etCgName.getText() == null ? "" : etCgName.getText().toString().trim();
        String phone = etCgPhone.getText() == null ? "" : etCgPhone.getText().toString().trim();
        boolean consent = cbConsent.isChecked();

        if (consent && phone.isEmpty()) {
            etCgPhone.setError("Въведете телефон на близкия човек.");
            return;
        }
        if (consent && !SmsSender.canSend(this)) {
            smsPermission.launch(Manifest.permission.SEND_SMS);
            return;
        }
        saveCaregiverNow(SmsSender.canSend(this));
    }

    private void saveCaregiverNow(boolean smsGranted) {
        String name = etCgName.getText() == null ? "" : etCgName.getText().toString().trim();
        String phone = etCgPhone.getText() == null ? "" : etCgPhone.getText().toString().trim();
        boolean consent = cbConsent.isChecked();
        if (consent && phone.isEmpty()) {
            etCgPhone.setError("Въведете телефон на близкия човек.");
            return;
        }
        Prefs.setCaregiver(this, name, phone, consent);
        refreshUi();
        if (consent && !smsGranted) {
            Toast.makeText(this, "Запазено. Без разрешение за SMS при пропуснат прием ще получавате известие, за да изпратите съобщението ръчно.", Toast.LENGTH_LONG).show();
        } else if (consent) {
            Toast.makeText(this, "Запазено. При пропуснат прием близкият ще получи SMS.", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "Запазено. Споделянето с близък е изключено.", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendTestSms() {
        String phone = Prefs.getCaregiverPhone(this);
        if (phone.isEmpty()) return;
        String msg = "HealthMate AI: Това е тестово съобщение. Ако получите SMS при пропуснат прием на лекарство, значи уведомяването на близък работи.";
        try {
            startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phone)).putExtra("sms_body", msg));
        } catch (Exception ignored) {
        }
    }

    // ---------------- GDPR: експорт и изтриване ----------------

    private void confirmExport() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Експорт на данни")
                .setMessage("Ще бъде създаден файл с вашите лекарства, прегледи и дневник в ЧЕТИМ вид. Споделяйте го само с хора и приложения, на които имате доверие.")
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Продължи", (d, w) -> doExport())
                .show();
    }

    private void doExport() {
        try {
            Db db = Db.get(this);
            JSONObject root = new JSONObject();
            root.put("app", "HealthMate AI");
            root.put("version", "1.0.3");
            root.put("exportedAt", new Date().toString());

            JSONArray meds = new JSONArray();
            for (Medicine m : db.getMedicines(false)) {
                JSONObject o = new JSONObject();
                o.put("name", m.name);
                o.put("dose", m.dose);
                o.put("times", m.times);
                o.put("days", m.days);
                o.put("notes", m.notes);
                o.put("active", m.active);
                meds.put(o);
            }
            root.put("medicines", meds);

            JSONArray appts = new JSONArray();
            for (Appointment a : db.getAppointments()) {
                JSONObject o = new JSONObject();
                o.put("doctor", a.doctor);
                o.put("place", a.place);
                o.put("notes", a.notes);
                o.put("datetime", ScheduleUtil.formatDateTime(a.datetime));
                appts.put(o);
            }
            root.put("appointments", appts);

            JSONArray intakes = new JSONArray();
            List<Intake> list = db.getIntakes(500);
            for (Intake i : list) {
                JSONObject o = new JSONObject();
                o.put("medicine", i.medName);
                o.put("status", "taken".equals(i.status) ? "взето" : "пропуснато");
                o.put("scheduled", ScheduleUtil.formatDateTime(i.scheduled));
                o.put("recorded", ScheduleUtil.formatDateTime(i.ts));
                intakes.put(o);
            }
            root.put("intakes", intakes);

            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            String name = "healthmate-export-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(new Date()) + ".json";
            File file = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }

            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "HealthMate AI – експорт на данни");
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "Сподели експорта"));
        } catch (Exception e) {
            Toast.makeText(this, "Експортът не успя: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void confirmDeleteAll() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Изтриване на всички здравни данни")
                .setMessage("Това ще изтрие завинаги всички лекарства, прегледи, напомняния и дневник на приемите. Действието не може да бъде отменено.")
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Изтрий всичко", (d, w) -> {
                    Db db = Db.get(this);
                    for (Medicine m : db.getMedicines(false)) ReminderScheduler.cancelMedicine(this, m.id);
                    for (Appointment a : db.getAppointments()) ReminderScheduler.cancelAppointment(this, a.id);
                    db.deleteAll();
                    Toast.makeText(this, "Всички здравни данни са изтрити.", Toast.LENGTH_LONG).show();
                })
                .show();
    }
}
