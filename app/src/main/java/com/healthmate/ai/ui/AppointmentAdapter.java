package com.healthmate.ai.ui;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.healthmate.ai.R;
import com.healthmate.ai.data.Appointment;
import com.healthmate.ai.util.ScheduleUtil;

import java.util.ArrayList;
import java.util.List;

public class AppointmentAdapter extends RecyclerView.Adapter<AppointmentAdapter.VH> {

    public interface Listener {
        void onEdit(Appointment a);

        void onDelete(Appointment a);
    }

    private final List<Appointment> items = new ArrayList<>();
    private final Listener listener;

    public AppointmentAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<Appointment> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_appointment, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Appointment a = items.get(position);
        boolean upcoming = a.datetime > System.currentTimeMillis();
        h.when.setText(ScheduleUtil.formatDate(a.datetime) + " · " + ScheduleUtil.formatTime(a.datetime));
        h.doctor.setText(a.doctor.isEmpty() ? "Преглед" : a.doctor);
        if (a.place.isEmpty()) {
            h.place.setVisibility(View.GONE);
        } else {
            h.place.setVisibility(View.VISIBLE);
            h.place.setText(a.place);
        }
        if (a.notes.isEmpty()) {
            h.notes.setVisibility(View.GONE);
        } else {
            h.notes.setVisibility(View.VISIBLE);
            h.notes.setText("Бележка: " + a.notes);
        }
        int bg = upcoming
                ? ContextCompat.getColor(h.itemView.getContext(), R.color.primary_container)
                : ContextCompat.getColor(h.itemView.getContext(), R.color.chip_off);
        h.status.setBackgroundTintList(ColorStateList.valueOf(bg));
        h.status.setText(upcoming ? "Предстои" : "Минал");
        h.status.setTextColor(upcoming
                ? ContextCompat.getColor(h.itemView.getContext(), R.color.primary_dark)
                : ContextCompat.getColor(h.itemView.getContext(), R.color.text_secondary));
        h.card.setAlpha(upcoming ? 1f : 0.75f);
        h.edit.setOnClickListener(v -> listener.onEdit(a));
        h.delete.setOnClickListener(v -> listener.onDelete(a));
        h.itemView.setOnClickListener(v -> listener.onEdit(a));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView when, doctor, place, notes, status, edit, delete;
        MaterialCardView card;

        VH(@NonNull View v) {
            super(v);
            card = (MaterialCardView) v;
            when = v.findViewById(R.id.tvApptWhen);
            doctor = v.findViewById(R.id.tvApptDoctor);
            place = v.findViewById(R.id.tvApptPlace);
            notes = v.findViewById(R.id.tvApptNotes);
            status = v.findViewById(R.id.tvApptStatus);
            edit = v.findViewById(R.id.btnEdit);
            delete = v.findViewById(R.id.btnDelete);
        }
    }
}
