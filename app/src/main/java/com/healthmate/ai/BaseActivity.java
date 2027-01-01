package com.healthmate.ai;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

/**
 * Обща база: прилага режима за възрастни (по-едър шрифт), заключването с PIN
 * и защитата срещу екранни снимки.
 */
public class BaseActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        if (Prefs.isElder(newBase)) {
            Configuration cfg = new Configuration(newBase.getResources().getConfiguration());
            cfg.fontScale = Math.max(cfg.fontScale, 1.3f);
            super.attachBaseContext(newBase.createConfigurationContext(cfg));
        } else {
            super.attachBaseContext(newBase);
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Prefs.isScreenshotLock(this)) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                    WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!(this instanceof LoginActivity) && Prefs.hasPin(this) && Prefs.isLocked(this)) {
            startActivity(new Intent(this, LoginActivity.class));
        }
    }

    /** Увеличава минималната височина на ключови бутони в режим за възрастни. */
    protected void elderSize(View... views) {
        if (!Prefs.isElder(this)) return;
        for (View v : views) {
            if (v == null) continue;
            v.setMinimumHeight(dp(76));
        }
    }

    protected int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
