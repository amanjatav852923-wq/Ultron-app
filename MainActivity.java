package com.ultron.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final String[] PERMS = {
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 96, 48, 48);

        TextView t = new TextView(this);
        t.setText("अल्ट्रॉन\n\"हे अल्ट्रॉन\" बोलकर काम करवाइए\n(यूट्यूब, व्हाट्सऐप, कॉल)\n");
        t.setTextSize(20);

        Button start = new Button(this);
        start.setText("चालू करो");
        start.setOnClickListener(v -> start());

        Button stop = new Button(this);
        stop.setText("बंद करो");
        stop.setOnClickListener(v -> stopService(new Intent(this, UltronService.class)));

        Button bat = new Button(this);
        bat.setText("बैटरी ऑप्टिमाइज़ेशन बंद करें");
        bat.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));

        l.addView(t);
        l.addView(start);
        l.addView(stop);
        l.addView(bat);
        setContentView(l);
    }

    private void start() {
        java.util.List<String> need = new java.util.ArrayList<>();
        for (String p : PERMS) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        }
        if (need.isEmpty()) launch();
        else requestPermissions(need.toArray(new String[0]), 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            launch();
        }
    }

    private void launch() {
        startForegroundService(new Intent(this, UltronService.class));
    }
}
