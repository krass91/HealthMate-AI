package com.healthmate.ai;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.healthmate.ai.ai.CommandEngine;
import com.healthmate.ai.ui.ChatAdapter;

/**
 * Команден асистент: изпълнява команди за записване/справки в приложението.
 * Не дава медицински съвети и не използва интернет.
 */
public class AssistantActivity extends BaseActivity {

    private ChatAdapter adapter;
    private RecyclerView rvChat;
    private EditText etMsg;
    private MaterialButton btnSend;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean busy = false;

    private static final String GREETING =
            "Здравейте! Аз съм командният асистент на HealthMate AI. Изпълнявам команди в приложението – не давам медицински съвети.\n\n"
                    + "Напишете какво да запиша, например:\n"
                    + "• „Напомни ми за Магнезий 400 мг всеки ден в 09:00“\n"
                    + "• „Запиши преглед при д-р Петрова утре в 10:30“\n"
                    + "• „Покажи лекарствата ми“\n"
                    + "Или докоснете пример по-горе.";

    private static final String[] CHIPS = {
            "Напомни ми за Магнезий 400 мг всеки ден в 09:00",
            "Запиши преглед при д-р Петрова утре в 10:30",
            "Покажи лекарствата ми",
            "Покажи прегледите",
            "Какво имам днес",
            "Изтрий лекарството Магнезий",
            "Помощ"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assistant);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("AI асистент – команди");
        toolbar.setNavigationOnClickListener(v -> finish());

        rvChat = findViewById(R.id.rvChat);
        etMsg = findViewById(R.id.etMsg);
        btnSend = findViewById(R.id.btnSend);

        adapter = new ChatAdapter();
        LinearLayoutManager lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rvChat.setLayoutManager(lm);
        rvChat.setAdapter(adapter);
        adapter.add(new ChatAdapter.Msg(GREETING, false));

        buildChips();

        btnSend.setOnClickListener(v -> sendFromInput());
        etMsg.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendFromInput();
                return true;
            }
            return false;
        });

        elderSize(btnSend);
    }

    private void buildChips() {
        LinearLayout row = findViewById(R.id.chipRow);
        for (String text : CHIPS) {
            Chip chip = new Chip(this);
            chip.setText(text);
            chip.setCheckable(false);
            chip.setClickable(true);
            chip.setOnClickListener(v -> sendText(text));
            row.addView(chip);
        }
    }

    private void sendFromInput() {
        String text = etMsg.getText() == null ? "" : etMsg.getText().toString().trim();
        if (text.isEmpty()) return;
        etMsg.setText("");
        sendText(text);
    }

    private void sendText(String text) {
        if (busy) return;
        adapter.add(new ChatAdapter.Msg(text, true));
        scrollDown();
        busy = true;
        final String command = text;
        handler.postDelayed(() -> {
            String answer;
            try {
                answer = CommandEngine.handle(AssistantActivity.this, command);
            } catch (Exception e) {
                answer = "Командата не можа да бъде изпълнена. Опитайте с пример от списъка или проверете данните в съответния екран.";
            }
            adapter.add(new ChatAdapter.Msg(answer, false));
            busy = false;
            scrollDown();
        }, 350);
    }

    private void scrollDown() {
        rvChat.postDelayed(() -> {
            if (adapter.getItemCount() > 0) rvChat.smoothScrollToPosition(adapter.getItemCount() - 1);
        }, 60);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
