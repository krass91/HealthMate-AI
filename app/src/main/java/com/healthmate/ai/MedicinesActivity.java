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
import com.healthmate.ai.data.Db;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.remind.ReminderScheduler;
import com.healthmate.ai.ui.MedicineAdapter;

import java.util.List;

public class MedicinesActivity extends BaseActivity implements MedicineAdapter.Listener {

    private RecyclerView rv;
    private TextView tvEmpty;
    private MaterialButton btnAdd;
    private MedicineAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medicines);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Лекарства");
        toolbar.setNavigationOnClickListener(v -> finish());

        rv = findViewById(R.id.rvMeds);
        tvEmpty = findViewById(R.id.tvEmpty);
        btnAdd = findViewById(R.id.btnAddMed);

        adapter = new MedicineAdapter(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        btnAdd.setOnClickListener(v -> startActivity(new Intent(this, AddMedicineActivity.class)));
        elderSize(btnAdd);
    }

    @Override
    protected void onResume() {
        super.onResume();
        List<Medicine> list = Db.get(this).getMedicines(false);
        adapter.setItems(list);
        tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        rv.setVisibility(list.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onEdit(Medicine m) {
        Intent i = new Intent(this, AddMedicineActivity.class);
        i.putExtra("medicineId", m.id);
        startActivity(i);
    }

    @Override
    public void onDelete(Medicine m) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Изтриване на лекарство")
                .setMessage("Сигурни ли сте, че искате да изтриете „" + m.name + "“ и неговите напомняния?")
                .setNegativeButton("Отказ", null)
                .setPositiveButton("Изтрий", (d, w) -> {
                    ReminderScheduler.cancelMedicine(this, m.id);
                    Db.get(this).deleteMedicine(m.id);
                    onResume();
                })
                .show();
    }

    @Override
    public void onToggle(Medicine m, boolean active) {
        m.active = active;
        Db.get(this).setMedicineActive(m.id, active);
        ReminderScheduler.scheduleMedicine(this, m);
        adapter.notifyDataSetChanged();
    }
}
