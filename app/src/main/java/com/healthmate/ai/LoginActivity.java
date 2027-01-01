package com.healthmate.ai;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

/** Екран за отключване с 4-цифрен PIN. */
public class LoginActivity extends BaseActivity {

    private final StringBuilder pin = new StringBuilder();
    private TextView tvDots, tvError;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Prefs.hasPin(this)) {
            Prefs.setLocked(this, false);
            finish();
            return;
        }
        setContentView(R.layout.activity_login);
        tvDots = findViewById(R.id.tvDots);
        tvError = findViewById(R.id.tvError);
        buildKeypad();
        updateDots();

        long wait = Prefs.lockRemainingMs(this);
        if (wait > 0) showLockout(wait);
    }

    private void buildKeypad() {
        LinearLayout keypad = findViewById(R.id.keypad);
        String[][] rows = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"", "0", "⌫"}
        };
        for (String[] row : rows) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER);
            for (String key : row) {
                MaterialButton b = new MaterialButton(this, null,
                        com.google.android.material.R.attr.materialButtonOutlinedStyle);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(72), 1f);
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                b.setLayoutParams(lp);
                b.setText(key);
                b.setTextSize(24);
                b.setTextColor(getResources().getColor(R.color.text_primary));
                b.setInsetTop(0);
                b.setInsetBottom(0);
                if (key.isEmpty()) {
                    b.setEnabled(false);
                    b.setAlpha(0f);
                } else {
                    b.setContentDescription("Бутон " + key);
                    final String k = key;
                    b.setOnClickListener(v -> onKey(k));
                }
                r.addView(b);
            }
            keypad.addView(r);
        }
    }

    private void onKey(String key) {
        if (Prefs.lockRemainingMs(this) > 0) return;
        if ("⌫".equals(key)) {
            if (pin.length() > 0) pin.deleteCharAt(pin.length() - 1);
            tvError.setText("");
            updateDots();
            return;
        }
        if (pin.length() >= 4) return;
        pin.append(key);
        updateDots();
        if (pin.length() == 4) verify();
    }

    private void updateDots() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (i > 0) sb.append(' ');
            sb.append(i < pin.length() ? '●' : '○');
        }
        tvDots.setText(sb.toString());
    }

    private void verify() {
        String entered = pin.toString();
        pin.setLength(0);
        if (Prefs.checkPin(this, entered)) {
            Prefs.resetFailedAttempts(this);
            Prefs.setLocked(this, false);
            finish();
            return;
        }
        int left = Prefs.registerFailedAttempt(this);
        updateDots();
        if (left == 0) {
            showLockout(Prefs.lockRemainingMs(this));
        } else {
            tvError.setText("Грешен PIN код. Остават " + left + " опита.");
        }
    }

    private void showLockout(long ms) {
        tvError.setText("Твърде много грешни опити. Опитайте отново след " + ((ms + 999) / 1000) + " сек.");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                long rem = Prefs.lockRemainingMs(LoginActivity.this);
                if (rem > 0) {
                    handler.postDelayed(this, 500);
                } else if (!isFinishing()) {
                    tvError.setText("");
                    updateDots();
                }
            }
        }, 500);
    }

    @Override
    public void onBackPressed() {
        // Не позволяваме заобикаляне на заключването: прибираме приложението.
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
