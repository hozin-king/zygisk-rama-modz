package com.bench.ramamodz;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView status;
    private String pkg = "com.dts.freefiremax";

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40,40,40,40);
        root.setBackgroundColor(Color.parseColor("#0A0A18"));
        TextView title = new TextView(this);
        title.setText("RAMA MODZ — Root Injector (OB55)\nCredit fitur: RAMA MODZ / @RAMA_MODZ");
        title.setTextColor(Color.WHITE); title.setTextSize(16f); root.addView(title);
        RadioGroup rg = new RadioGroup(this);
        final int maxId = View.generateViewId();
        final int thId = View.generateViewId();
        RadioButton max = new RadioButton(this); max.setText("Free Fire MAX (com.dts.freefiremax)"); max.setTextColor(Color.WHITE); max.setId(maxId);
        RadioButton th = new RadioButton(this); th.setText("Free Fire TH (com.dts.freefireth)"); th.setTextColor(Color.WHITE); th.setId(thId);
        rg.addView(max); rg.addView(th);
        rg.check(maxId);
        rg.setOnCheckedChangeListener((g,id)-> { if (id==maxId) pkg="com.dts.freefiremax"; else if (id==thId) pkg="com.dts.freefireth"; });
        root.addView(rg);
        Button auto = new Button(this); auto.setText("AUTO (launch + inject + floating)"); root.addView(auto);
        Button dump = new Button(this); dump.setText("DUMP AC (read-only)"); root.addView(dump);
        status = new TextView(this); status.setTextColor(Color.parseColor("#9FB4FF"));
        status.setText("AUTO: launch kalau belum jalan, tunggu lobby, inject, balik ke game.\nFloating muncul sendiri setelah inject.\nDUMP AC: read-only /proc/pid/mem, tanpa ptrace.");
        ScrollView sv = new ScrollView(this); sv.addView(status); root.addView(sv);
        setContentView(root);
        if (!RootHelper.init()) { status.setText("ROOT TIDAK ADA / ditolak."); auto.setEnabled(false); dump.setEnabled(false); return; }
        auto.setOnClickListener(v->{ auto.setEnabled(false); status.setText("auto berjalan (launch + tunggu lobby)...");
            final String t=pkg; new Thread(()->{ String r=RootHelper.autoInject(getApplicationContext(),t);
                boolean ok = r!=null && (r.contains("INJECT_OK") || r.contains("ALREADY_LOADED"));
                runOnUiThread(()->{ if (ok) { if (Settings.canDrawOverlays(MainActivity.this)) { Intent svc=new Intent(MainActivity.this, OverlayService.class); if (Build.VERSION.SDK_INT>=Build.VERSION_CODES.O) startForegroundService(svc); else startService(svc); status.setText(r+"\nFloating tampil."); } else { status.setText(r+"\nIzinkan \"Draw over other apps\" untuk aplikasi ini agar floating tampil."); } } else { status.setText(r); } auto.setEnabled(true); }); }).start(); });
        dump.setOnClickListener(v->{ dump.setEnabled(false); status.setText("dump AC (read-only)...");
            final String t=pkg; new Thread(()->{ int pid=RootHelper.findPidRoot(t);
                String r = pid>0? RootHelper.dumpAC(getApplicationContext(),pid):"game belum jalan";
                runOnUiThread(()->{status.setText(r+"\nhasil: /data/local/tmp/rama_dump");dump.setEnabled(true);}); }).start(); });
    }
}
