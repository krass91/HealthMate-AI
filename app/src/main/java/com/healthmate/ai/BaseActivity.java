package com.healthmate.ai;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Обща база: режим за възрастни (по-едър шрифт), заключване с PIN,
 * защита срещу екранни снимки и показване на цял екран (без системните ленти).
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
        enableFullscreen();
    }

    /**
     * Приложението се показва на цял екран: долната лента на телефона (навигация) и
     * лентата за състояние са скрити. Те се появяват временно само при плъзване от ръба
     * на екрана и пак се скриват. Съдържанието се допълва с отстъп, когато лентите са
     * видими (или при клавиатура/изрязване на екрана), за да не се закрива нищо.
     */
    private void enableFullscreen() {
        Window window = getWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(lp);
        }
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        View root = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            Insets cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout());
            v.setPadding(
                    Math.max(bars.left, cut.left),
                    Math.max(bars.top, cut.top),
                    Math.max(bars.right, cut.right),
                    Math.max(bars.bottom, cut.bottom));
            return insets;
        });
        hideSystemBars();
    }

    /** Скрива системните ленти (статус и навигация). */
    protected void hideSystemBars() {
        Window window = getWindow();
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        if (controller == null) return;
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // След диалог, клавиатура или връщане от друг екран лентите се скриват отново.
        if (hasFocus) hideSystemBars();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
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
