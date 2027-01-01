package com.healthmate.ai;

import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.ArrayList;
import java.util.List;

public class AddMedicineActivity extends BaseActivity {

    private static final String[] DAY_NAMES = {"", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Нд"};
    private static final int MAX_TIMES = 8;

    private TextInputEditText etName, etDose, etNotes;
    private LinearLayout containerTimes, containerDays;
    private MaterialButton btnSave;
    private final List<int[]> times = new ArrayList<>();
    private final boolean[] days = {false, true, true, true, true, true, true, true};
    private Medicine editing;
    private boolean loading = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_medicine);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        etName = findViewById(R.id.etName);
        etDose = findViewById(R.id.etDose);
        etNotes = findViewById(R.id.etNotes);
        containerTimes = findViewById(R.id.containerTimes);
        containerDays = findViewById(R.id.containerDays);
        btnSave = findViewById(R.id.btnSave);
        toolbar.setNavigationOnClickListener(v -> finish());

        long id = getIntent().getLongExtra("medicineId", -1);
        if (id > 0) {
            editing = Db.get(this).getMedicine(id);
        }
        if (editing != null) {
            toolbar.setTitle("Редактирай лекарство");
            etName.setText(editing.name);
            etDose.setText(editing.dose);
            etNotes.setText(editing.notes);
            times.addAll(ScheduleUtil.parseTimes(editing.times));
            boolean[] d = ScheduleUtil.parseDays(editing.days);
            System.arraycopy(d, 0, days, 0, 8);
        } else {
            toolbar.setTitle("Ново лекарство");
        }
        if (times.isEmpty()) times.add(new int[]{8, 0});

        buildTimeRows();
        buildDayRows();

        findViewById(R.id.btnAddTime).setOnClickListener(v -> {
            if (times.size() >= MAX_TIMES) {
                Toast.makeText(this, "Максимум " + MAX_TIMES + " приема на ден", Toast.LENGTH_SHORT).show();
                return;
            }
            int[] last = times.get(times.size() - 1);
            times.add(new int[]{(last[0] + 4) % 24, last[1]});
            buildTimeRows();
        });

        btnSave.setOnClickListener(v -> save());
        elderSize(btnSave);
        loading = false;
    }

    private int primary() {
        return ContextCompat.getColor(this, R.color.primary);
    }

    private int outline() {
        return ContextCompat.getColor(this, R.color.outline);
    }

    private void buildTimeRows() {
        containerTimes.removeAllViews();
        for (int i = 0; i < times.size(); i++) {
            final int idx = i;
            int[] t = times.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            MaterialButton timeBtn = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(0, dp(4), dp(8), dp(4));
            timeBtn.setLayoutParams(lp);
            timeBtn.setText(ScheduleUtil.timeStr(t[0], t[1]));
            timeBtn.setTextSize(18);
            timeBtn.setContentDescription("Час за прием " + ScheduleUtil.timeStr(t[0], t[1]) + ", докоснете за промяна");
            timeBtn.setOnClickListener(v -> new TimePickerDialog(this, (view, h, m) -> {
                times.set(idx, new int[]{h, m});
                buildTimeRows();
            }, t[0], t[1], true).show());

            MaterialButton del = new MaterialButton(this, null,
                    com.google.android.material.R.attr.borderlessButtonStyle);
            del.setText("✕");
            del.setContentDescription("Премахни този час");
            del.setTextColor(ContextCompat.getColor(this, R.color.danger));
            del.setEnabled(times.size() > 1);
            del.setAlpha(times.size() > 1 ? 1f : 0.3f);
            del.setOnClickListener(v -> {
                if (times.size() > 1) {
                    times.remove(idx);
                    buildTimeRows();
                }
            });

            row.addView(timeBtn);
            row.addView(del);
            containerTimes.addView(row);
        }
    }

    private void buildDayRows() {
        containerDays.removeAllViews();
        int[][] rows = {{1, 2, 3, 4}, {5, 6, 7}};
        for (int[] rowDef : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int d : rowDef) {
                MaterialButton b = new MaterialButton(this, null,
                        com.google.android.material.R.attr.materialButtonOutlinedStyle);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                b.setLayoutParams(lp);
                b.setText(DAY_NAMES[d]);
                b.setContentDescription("Ден " + DAY_NAMES[d]);
                b.setInsetTop(0);
                b.setInsetBottom(0);
                final int day = d;
                b.setOnClickListener(v -> {
                    days[day] = !days[day];
                    buildDayRows();
                });
                styleDay(b, days[d]);
                row.addView(b);
            }
            containerDays.addView(row);
        }
    }

    private void styleDay(MaterialButton b, boolean selected) {
        if (selected) {
            b.setBackgroundTintList(ColorStateList.valueOf(primary()));
            b.setTextColor(ContextCompat.getColor(this, R.color.white));
            b.setStrokeColor(ColorStateList.valueOf(primary()));
        } else {
            b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.surface)));
            b.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            b.setStrokeColor(ColorStateList.valueOf(outline()));
        }
    }

    private void save() {
        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        String dose = etDose.getText() == null ? "" : etDose.getText().toString().trim();
        String notes = etNotes.getText() == null ? "" : etNotes.getText().toString().trim();

        if (name.isEmpty()) {
            etName.setError("Въведете име на лекарството");
            etName.requestFocus();
            return;
        }
        if (times.isEmpty()) {
            Toast.makeText(this, "Добавете поне един час за прием", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean anyDay = false;
        for (int i = 1; i <= 7; i++) anyDay |= days[i];
        if (!anyDay) {
            Toast.makeText(this, "Изберете поне един ден от седмицата", Toast.LENGTH_SHORT).show();
            return;
        }

        Medicine m = editing != null ? editing : new Medicine();
        m.name = name;
        m.dose = dose;
        m.times = ScheduleUtil.timesToCsv(times);
        m.days = ScheduleUtil.daysToCsv(days);
        m.notes = notes;
        if (editing == null) m.active = true;

        long id = Db.get(this).saveMedicine(m);
        m.id = id;
        ReminderScheduler.scheduleMedicine(this, m);

        Toast.makeText(this, "Запазено. Напомнянията са планирани.", Toast.LENGTH_SHORT).show();
        finish();
    }
}
