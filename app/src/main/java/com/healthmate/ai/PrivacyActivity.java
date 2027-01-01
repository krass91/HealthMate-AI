package com.healthmate.ai;

import android.os.Bundle;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Показва политиката за поверителност и регулаторната информация. */
public class PrivacyActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_privacy);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle("Поверителност");
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView tv = findViewById(R.id.tvPrivacy);
        StringBuilder sb = new StringBuilder();
        try (InputStream is = getAssets().open("privacy_bg.txt");
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception e) {
            sb.append("Политиката не можа да бъде заредена.");
        }
        tv.setText(sb.toString());
    }
}
