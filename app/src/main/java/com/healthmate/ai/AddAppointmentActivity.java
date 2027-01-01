package com.healthmate.ai;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Toast;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.Calendar;

public class AddAppointmentActivity extends BaseActivity {

    private TextInputEditText etDoctor, etPlace, etNotes;
    private MaterialButton btnDate, btnTime, btnSave;
    private final Calendar when = Calendar.getInstance();
    private Appointment editing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_appointment);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        etDoctor = findViewById(R.id.etDoctor);
        etPlace = findViewById(R.id.etPlace);
        etNotes = findViewById(R.id.etNotes);
        btnDate = findViewById(R.id.btnDate);
        btnTime = findViewById(R.id.btnTime);
        btnSave = findViewById(R.id.btnSave);
        toolbar.setNavigationOnClickListener(v -> finish());

        long id = getIntent().getLongExtra("appointmentId", -1);
        if (id > 0) editing = Db.get(this).getAppointment(id);

        if (editing != null) {
            toolbar.setTitle("Редактирай преглед");
            etDoctor.setText(editing.doctor);
            etPlace.setText(editing.place);
            etNotes.setText(editing.notes);
            when.setTimeInMillis(editing.datetime);
        } else {
            toolbar.setTitle("Нов преглед");
            when.add(Calendar.DAY_OF_YEAR, 1);
            when.set(Calendar.HOUR_OF_DAY, 9);
            when.set(Calendar.MINUTE, 0);
            when.set(Calendar.SECOND, 0);
            when.set(Calendar.MILLISECOND, 0);
        }

        updateDateButton();
        updateTimeButton();

        btnDate.setOnClickListener(v -> new DatePickerDialog(this, (view, y, m, d) -> {
            when.set(Calendar.YEAR, y);
            when.set(Calendar.MONTH, m);
            when.set(Calendar.DAY_OF_MONTH, d);
            updateDateButton();
        }, when.get(Calendar.YEAR), when.get(Calendar.MONTH), when.get(Calendar.DAY_OF_MONTH)).show());

        btnTime.setOnClickListener(v -> new TimePickerDialog(this, (view, h, min) -> {
            when.set(Calendar.HOUR_OF_DAY, h);
            when.set(Calendar.MINUTE, min);
            when.set(Calendar.SECOND, 0);
            when.set(Calendar.MILLISECOND, 0);
            updateTimeButton();
        }, when.get(Calendar.HOUR_OF_DAY), when.get(Calendar.MINUTE), true).show());

        btnSave.setOnClickListener(v -> save());
        elderSize(btnSave, btnDate, btnTime);
    }

    private void updateDateButton() {
        btnDate.setText(ScheduleUtil.formatDate(when.getTimeInMillis()));
    }

    private void updateTimeButton() {
        btnTime.setText("Час: " + ScheduleUtil.formatTime(when.getTimeInMillis()));
    }

    private void save() {
        String doctor = etDoctor.getText() == null ? "" : etDoctor.getText().toString().trim();
        String place = etPlace.getText() == null ? "" : etPlace.getText().toString().trim();
        String notes = etNotes.getText() == null ? "" : etNotes.getText().toString().trim();

        if (doctor.isEmpty()) {
            etDoctor.setError("Въведете име на лекар или специалност");
            etDoctor.requestFocus();
            return;
        }

        Appointment a = editing != null ? editing : new Appointment();
        a.doctor = doctor;
        a.place = place;
        a.notes = notes;
        a.datetime = when.getTimeInMillis();

        long id = Db.get(this).saveAppointment(a);
        a.id = id;
        ReminderScheduler.scheduleAppointment(this, a);

        if (a.datetime > System.currentTimeMillis()) {
            Toast.makeText(this, "Запазено. Ще получите напомняне преди прегледа.", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Записано в историята на посещенията.", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
