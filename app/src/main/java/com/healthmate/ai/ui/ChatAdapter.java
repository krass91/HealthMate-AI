package com.healthmate.ai.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.healthmate.ai.R;

import java.util.ArrayList;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.VH> {

    public static class Msg {
        public final String text;
        public final boolean user;

        public Msg(String text, boolean user) {
            this.text = text;
            this.user = user;
        }
    }

    private final List<Msg> items = new ArrayList<>();

    public void add(Msg m) {
        items.add(m);
        notifyItemInserted(items.size() - 1);
    }

    public void replace(int index, Msg m) {
        if (index < 0 || index >= items.size()) return;
        items.set(index, m);
        notifyItemChanged(index);
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).user ? 1 : 0;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == 1 ? R.layout.item_chat_user : R.layout.item_chat_ai;
        return new VH(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        holder.tv.setText(items.get(position).text);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tv;

        VH(@NonNull View v) {
            super(v);
            tv = v.findViewById(R.id.tvMsg);
        }
    }
}
