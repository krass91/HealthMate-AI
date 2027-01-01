package com.healthmate.ai;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.data.Db;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.ui.AppointmentAdapter;

import java.util.List;

public class AppointmentsActivity extends BaseActivity implements AppointmentAdapter.Listener {

    private RecyclerView rv;
    private TextView tvEmpty;
    private MaterialButton btnAdd;
    private AppointmentAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_appointments);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Прегледи");
        toolbar.setNavigationOnClickListener(v -> finish());

        rv = findViewById(R.id.rvAppts);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnAdd = findViewById(R.id.btnAddAppt);

        adapter = new AppointmentAdapter(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        btnAdd.setOnClickListener(v -> startActivity(new Intent(this, AddAppointmentActivity.class)));
        elderSize(btnAdd);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Предстоящите първо (най-близкият), след това миналите (най-скорошните).
        List<Appointment> all = Db.get(this).getAppointments();
        long now = System.currentTimeMillis();
        List<Appointment> ordered = new java.util.ArrayList<>();
        for (Appointment a : all) if (a.datetime > now) ordered.add(a);
        for (int i = all.size() - 1; i >= 0; i--) {
            Appointment a = all.get(i);
            if (a.datetime <= now) ordered.add(a);
        }
        adapter.setItems(ordered);
        tvEmpty.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
        rv.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onEdit(Appointment a) {
        Intent i = new Intent(this, AddAppointmentActivity.class);
        i.putExtra("appointmentId", a.id);
        startActivity(i);
    }

    @Override
    public void onDelete(Appointment a) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Изтриване на преглед")
                .setMessage("Сигурни ли сте, че искате да изтриете прегледа при „" + a.doctor + "“?")
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Изтрий", (d, w) -> {
                    ReminderScheduler.cancelAppointment(this, a.id);
                    Db.get(this).deleteAppointment(a.id);
                    onResume();
                })
                .show();
    }
}
