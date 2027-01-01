package com.healthmate.ai.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.healthmate.ai.R;
import com.healthmate.ai.data.Medicine;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.ArrayList;
import java.util.List;

public class MedicineAdapter extends RecyclerView.Adapter<MedicineAdapter.VH> {

    public interface Listener {
        void onEdit(Medicine m);

        void onDelete(Medicine m);

        void onToggle(Medicine m, boolean active);
    }

    private final List<Medicine> items = new ArrayList<>();
    private final Listener listener;

    public MedicineAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Medicine> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_medicine, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Medicine m = items.get(position);
        h.name.setText(m.name);
        h.dose.setText(m.dose.isEmpty() ? "Доза: не е указана" : m.dose);
        h.dose.setVisibility(View.VISIBLE);
        StringBuilder times = new StringBuilder();
        for (int[] t : ScheduleUtil.parseTimes(m.times)) {
            if (times.length() > 0) times.append("  ·  ");
            times.append(ScheduleUtil.timeStr(t[0], t[1]));
        }
        h.times.setText(times + "\n" + ScheduleUtil.daysLabel(m.days));
        if (m.notes.isEmpty()) {
            h.notes.setVisibility(View.GONE);
        } else {
            h.notes.setVisibility(View.VISIBLE);
            h.notes.setText("Бележка: " + m.notes);
        }
        h.sw.setOnCheckedChangeListener(null);
        h.sw.setChecked(m.active);
        h.sw.setOnCheckedChangeListener((b, checked) -> listener.onToggle(m, checked));
        h.itemView.setAlpha(m.active ? 1f : 0.6f);
        h.edit.setOnClickListener(v -> listener.onEdit(m));
        h.delete.setOnClickListener(v -> listener.onDelete(m));
        h.itemView.setOnClickListener(v -> listener.onEdit(m));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView name, dose, times, notes, edit, delete;
        SwitchMaterial sw;

        VH(@NonNull View v) {
            super(v);
            name = v.findViewById(R.id.tvMedName);
            dose = v.findViewById(R.id.tvMedDose);
            times = v.findViewById(R.id.tvMedTimes);
            notes = v.findViewById(R.id.tvMedNotes);
            edit = v.findViewById(R.id.btnEdit);
            delete = v.findViewById(R.id.btnDelete);
            sw = v.findViewById(R.id.swActive);
        }
    }
}
