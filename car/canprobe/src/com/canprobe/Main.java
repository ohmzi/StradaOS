package com.canprobe;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Map;

public class Main extends Activity {
    private static final int ORANGE = 0xFFFFA726, GREEN = 0xFF66BB6A, GREY = 0xFF9E9E9E;
    private final Handler h = new Handler(Looper.getMainLooper());
    private App app;
    private TextView head, body, big, small, list;
    private Button startB;
    private android.widget.ProgressBar bar2;
    private View live, guided, batt;
    private TextView bSmall, bBig, bSay, bList, bMoving;
    private LinearLayout bRow, bBars;
    private Button bStart, bCount;
    private int bars = 5;
    private LinearLayout row, hold, marks;
    private Button other, hybrid;
    private final Button[] markB = new Button[Sensing.MARKS.length];
    private long openAt;               // the passenger's buttons, open since; 0 is locked
    private final Runnable tick = new Runnable() { public void run() { draw(); h.postDelayed(this, 300); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        app = (App) getApplication();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        android.widget.FrameLayout both = new android.widget.FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);
        int p = (int) (10 * getResources().getDisplayMetrics().density);
        root.setPadding(p, p, p, p);
        LinearLayout bar = new LinearLayout(this);
        for (final String s : new String[]{"STOPPED", "BATTERY", "HYBRID", "ENGINE", "CHARGING", "OTHER"}) button(bar, s, new Runnable() {
            public void run() { app.mark(s); Toast.makeText(Main.this, "Marked " + s, Toast.LENGTH_SHORT).show(); } });
        button(bar, "Save log", new Runnable() { public void run() {
            String m;
            try { m = "Saved in Downloads: " + app.export(); } catch (Throwable e) { m = "Not saved: " + e; }
            Toast.makeText(Main.this, m, Toast.LENGTH_LONG).show();
            app.log("EXPORT " + m);
        } });
        button(bar, "Clear", new Runnable() { public void run() { app.clear(); draw(); } });
        root.addView(bar);
        head = text(16);
        root.addView(head);
        body = text(16);
        body.setTypeface(Typeface.MONOSPACE);
        ScrollView sv = new ScrollView(this);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        button(bar, "Guided test", new Runnable() { public void run() { show(true); } });
        live = root;
        both.addView(root); both.addView(guided = guide()); both.addView(batt = battery());
        batt.setVisibility(View.GONE);
        setContentView(both);
        show(true);
        extras(getIntent());
        if (android.os.Build.VERSION.SDK_INT >= 23 && checkSelfPermission("android.permission.ACCESS_FINE_LOCATION") != 0)
            requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"}, 1);
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { app.speed(); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); extras(i); }

    private void extras(Intent i) {
        String a = i == null ? null : i.getStringExtra("actions");
        if (i != null && i.hasExtra("go")) app.go(i.getIntExtra("go", 0));
        if (i != null && i.hasExtra("start")) app.start();
        if (i != null && i.hasExtra("sensing")) app.sensing(i.getBooleanExtra("sensing", true));
        if (i != null && i.hasExtra("drive")) { if (i.getBooleanExtra("drive", true)) app.startDrive(); else app.stopDrive(); }
        if (i != null && i.hasExtra("battery")) { show(2); if (i.getBooleanExtra("battery", true)) app.startBattery(); else app.stopBattery(); }
        if (i != null && i.hasExtra("bars")) app.bars(i.getIntExtra("bars", 0));
        if (a != null) for (String s : a.split(",")) app.listen(s);
    }

    private void show(boolean g) { show(g ? 1 : 0); }

    /** 0 live view, 1 guided tests, 2 hybrid battery. */
    private void show(int n) {
        live.setVisibility(n == 0 ? View.VISIBLE : View.GONE); guided.setVisibility(n == 1 ? View.VISIBLE : View.GONE); batt.setVisibility(n == 2 ? View.VISIBLE : View.GONE);
    }

    /** The hybrid battery: the search for its level in the box's messages. */
    private View battery() {
        LinearLayout r = new LinearLayout(this);
        r.setBackgroundColor(0xFF0B0D12);
        r.setFitsSystemWindows(true);
        int p = (int) (18 * getResources().getDisplayMetrics().density);
        r.setPadding(p, p, p, p);
        LinearLayout a = new LinearLayout(this);
        a.setOrientation(LinearLayout.VERTICAL);
        bSmall = text(18); bSmall.setTextColor(0xFFB4BDCB); a.addView(bSmall);
        bBig = text(60); a.addView(bBig);
        bSay = text(20); bSay.setTextColor(0xFFB4BDCB);
        ScrollView say = new ScrollView(this); say.addView(bSay);
        a.addView(say, new LinearLayout.LayoutParams(-1, 0, 1));
        bMoving = text(26); bMoving.setTextColor(ORANGE); bMoving.setText("The car is moving: nothing to touch"); a.addView(bMoving);
        bBars = new LinearLayout(this);
        big(bBars, "\u2212", 1, 0xFF333A46, new Runnable() { public void run() { bars = Math.max(0, bars - 1); } });
        bCount = big(bBars, "", 3, 0xFF1F5FA8, new Runnable() { public void run() { app.bars(bars); Toast.makeText(Main.this, "Marked " + bars, Toast.LENGTH_SHORT).show(); } });
        big(bBars, "+", 1, 0xFF333A46, new Runnable() { public void run() { bars = Math.min(20, bars + 1); } });
        a.addView(bBars);
        bRow = new LinearLayout(this);
        bStart = big(bRow, "", 2, 0xFF2E7D32, new Runnable() { public void run() { if (app.battOn) app.stopBattery(); else app.startBattery(); } });
        big(bRow, "Back", 1, 0xFF333A46, new Runnable() { public void run() { show(1); } });
        a.addView(bRow);
        r.addView(a, new LinearLayout.LayoutParams(0, -1, 1.7f));
        bList = text(15);
        ScrollView sv = new ScrollView(this); sv.setPadding(p, 0, 0, 0); sv.addView(bList);
        r.addView(sv, new LinearLayout.LayoutParams(0, -1, 1));
        return r;
    }

    private void drawBattery() {
        boolean raw = app.linked(), moving = app.moving(), on = app.battOn;
        double g = app.byBars.guess();
        bSmall.setText("HYBRID BATTERY. Tried in one car with CAN type 21: not found.\n" + app.link() + (on ? "\nRecording by itself, " + (android.os.SystemClock.elapsedRealtime() - app.driveAt) / 60000 + " min, marks: " + app.byBars.count() : ""));
        bSmall.setTextColor(app.mute() ? ORANGE : 0xFFB4BDCB);
        boolean has = !Double.isNaN(g);
        bBig.setText(has ? "GUESS: " + Math.max(0, Math.round(g)) + " bars" : on ? "Searching" : "Battery level"); bBig.setTextColor(has ? GREEN : Color.WHITE);
        bSay.setText(on ? "Stay parked, A/C on.\n1. Open each of the stereo's own car pages for 30 seconds, then come back\n2. When the battery bars on the dash change, set the number and tap it. 8 marks or more, going up and down"
            : (app.saved.startsWith("canprobe-battery") ? "Saved in Downloads: " + app.saved + "\n" : app.saved.startsWith("NOT SAVED") ? app.saved + "\n" : "")
                + "Looks for the hybrid battery level in what the CAN box sends. Park outdoors, car ON (READY), then tap START.");
        bMoving.setVisibility(moving ? View.VISIBLE : View.GONE);
        bRow.setVisibility(moving ? View.GONE : View.VISIBLE);
        bBars.setVisibility(on && !moving ? View.VISIBLE : View.GONE);
        bCount.setText("Dash shows " + bars + (bars == 1 ? " bar" : " bars") + ": mark it");
        bStart.setText(on ? "Stop and save" : "START"); bStart.setVisibility(on || !app.recording && raw ? View.VISIBLE : View.INVISIBLE);
        ((android.graphics.drawable.GradientDrawable) bStart.getBackground()).setColor(on ? 0xFF9C2B1B : 0xFF2E7D32);
        SpannableStringBuilder b = new SpannableStringBuilder();
        add(b, "Does the CAN box send the level?\n\n", Color.WHITE);
        String s = app.found, n = app.news;
        add(b, (s.length() > 0 ? s : on ? "Waiting for marks" : "Not in the messages recorded so far.") + "\n\n", s.contains("GUESS") ? GREEN : GREY);
        if (on || n.length() > 0) { add(b, "New from the box\n\n", Color.WHITE); add(b, n.length() > 0 ? n : "Nothing new so far", n.length() > 0 ? GREEN : GREY); }
        bList.setText(b);
    }

    /** One instruction at a time, readable from the driver's seat. */
    private View guide() {
        LinearLayout r = new LinearLayout(this);
        r.setBackgroundColor(0xFF0B0D12);
        r.setFitsSystemWindows(true);
        int p = (int) (18 * getResources().getDisplayMetrics().density);
        r.setPadding(p, p, p, p);
        LinearLayout a = new LinearLayout(this);
        a.setOrientation(LinearLayout.VERTICAL);
        small = text(20); small.setTextColor(0xFFB4BDCB);
        a.addView(small);
        big = text(62);
        big.setGravity(android.view.Gravity.CENTER_VERTICAL);
        a.addView(big, new LinearLayout.LayoutParams(-1, 0, 1));
        bar2 = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar2.setMax(1000);
        a.addView(bar2, new LinearLayout.LayoutParams(-1, p));
        LinearLayout b = row = new LinearLayout(this);
        startB = big(b, "START", 2, 0xFF2E7D32, new Runnable() { public void run() { if (app.sensing && app.step >= app.steps.size()) { openAt = 0; app.startDrive(); } else app.start(); } });
        big(b, "Back", 1, 0xFF333A46, new Runnable() { public void run() { app.go(app.phase >= 0 ? app.step : app.step - 1); } });
        big(b, "Skip", 1, 0xFF333A46, new Runnable() { public void run() { app.go(app.step + 1); } });
        big(b, "Save file", 1, 0xFF1F5FA8, new Runnable() { public void run() { app.save(); Toast.makeText(Main.this, "Downloads: " + app.saved, Toast.LENGTH_LONG).show(); } });
        big(b, "Live view", 1, 0xFF333A46, new Runnable() { public void run() { show(false); } });
        a.addView(b);
        // while the drive records: one button that needs a long press, so a stray touch does nothing
        hold = new LinearLayout(this);
        Button k = big(hold, "Passenger, or parked: hold here", 1, 0xFF333A46, new Runnable() { public void run() { } });
        k.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { openAt = android.os.SystemClock.elapsedRealtime(); drawGuide(); return true; } });
        a.addView(hold);
        marks = new LinearLayout(this);
        for (int m = 0; m < markB.length; m++) {
            final int n = m;
            markB[m] = big(marks, "", 2, 0xFF333A46, new Runnable() { public void run() { openAt = android.os.SystemClock.elapsedRealtime(); app.markSensing(n, app.watch.state[n] != 1); } });
        }
        big(marks, "Parked: stop and save", 2, 0xFF9C2B1B, new Runnable() { public void run() { openAt = 0; app.stopDrive(); } });
        a.addView(marks);
        r.addView(a, new LinearLayout.LayoutParams(0, -1, 1.7f));
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(p, 0, 0, 0);
        LinearLayout top = new LinearLayout(this);
        other = big(top, "", 1, 0xFF333A46, new Runnable() { public void run() { app.sensing(!app.sensing); } });
        side.addView(top);
        LinearLayout second = new LinearLayout(this);
        hybrid = big(second, "Hybrid battery", 1, 0xFF333A46, new Runnable() { public void run() { show(2); } });
        side.addView(second);
        list = text(15);
        ScrollView sv = new ScrollView(this);
        sv.setPadding(0, p, 0, 0);
        sv.addView(list);
        side.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        r.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
        return r;
    }

    private Button big(LinearLayout l, String s, int w, int color, final Runnable r) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(20); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        float d = getResources().getDisplayMetrics().density;
        g.setColor(color); g.setCornerRadius(16 * d); b.setBackground(g);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); draw(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (72 * d), w);
        lp.setMargins((int) (4 * d), (int) (10 * d), (int) (4 * d), 0);
        l.addView(b, lp);
        return b;
    }

    private void drawGuide() {
        int n = app.steps.size(), k = app.step;
        boolean raw = app.raw != null && "listening".equals(app.raw.state);
        String link = app.link();
        small.setTextColor(app.mute() ? ORANGE : 0xFFB4BDCB);
        boolean rec = app.recording;
        if (openAt > 0 && android.os.SystemClock.elapsedRealtime() - openAt > 60000) openAt = 0;       // locks itself again
        row.setVisibility(rec ? View.GONE : View.VISIBLE);
        hold.setVisibility(rec && openAt == 0 ? View.VISIBLE : View.GONE);
        marks.setVisibility(rec && openAt > 0 ? View.VISIBLE : View.GONE);
        other.setVisibility(rec ? View.INVISIBLE : View.VISIBLE);
        hybrid.setVisibility(rec ? View.INVISIBLE : View.VISIBLE);
        other.setText(app.sensing ? "Back to the body test" : "Honda Sensing (not tested yet)");
        startB.setText(app.sensing && k >= n ? "START THE DRIVE" : "START");
        if (app.sensing && k >= n) { drawDrive(link, raw, rec); return; }
        if (k >= n) { small.setText(link); big.setText("All done. Thank you!\n\nFile in Downloads:\n" + app.saved); bar2.setProgress(1000); startB.setVisibility(View.INVISIBLE); }
        else {
            Guide.Step s = app.steps.get(k);
            startB.setVisibility(app.phase < 0 ? View.VISIBLE : View.INVISIBLE);
            if (app.phase < 0) {
                small.setText((app.sensing ? "NOT TESTED YET. Only useful once the camera is repaired and the dash shows no warning.\n" : "") + link + (app.sensing && app.moving() ? "   The car is moving: park first" : "") + "\nStep " + (k + 1) + " of " + n + (s.extra ? "  (extra: helps, but you can stop here)" : "") + (app.saved.length() > 0 ? "\nSaved so far: " + app.saved : ""));
                big.setText(s.name + "\n"); SpannableStringBuilder b = new SpannableStringBuilder(s.name + "\n");
                int at = b.length(); b.append(s.result.equals(App.NO_DATA) ? "No data came from the CAN box, so this step does not count. Wait until the top line is no longer orange, then tap START again." : s.prepare + ". Then tap START."); b.setSpan(new android.text.style.RelativeSizeSpan(0.45f), at, b.length(), 0); b.setSpan(new ForegroundColorSpan(0xFFB4BDCB), at, b.length(), 0);
                big.setText(b); big.setTextColor(Color.WHITE); bar2.setProgress(0);
            } else {
                Guide.Phase p = s.phases[Math.min(app.phase, s.phases.length - 1)];
                long t = android.os.SystemClock.elapsedRealtime() - app.phaseAt;
                small.setText(link + "\n" + s.name + "  -  part " + (app.phase + 1) + " of " + s.phases.length);
                big.setText(p.say + "\n" + Math.max(0, (app.phaseMs - t + 999) / 1000)); big.setTextColor(p.on ? GREEN : ORANGE);
                bar2.setProgress((int) (1000 * t / Math.max(1, app.phaseMs)));
            }
        }
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int i = 0; i < n; i++) {
            Guide.Step s = app.steps.get(i);
            boolean none = s.result.startsWith("nothing"), lost = s.result.equals(App.NO_DATA);
            add(b, (i == k ? "> " : "   ") + s.name + (s.result.length() == 0 ? "" : lost ? ": no data" : none ? ": nothing changed" : i == 0 ? ": done" : ": FOUND") + "\n", i == k ? Color.WHITE : s.result.length() == 0 ? GREY : none || lost ? ORANGE : GREEN);
            if (s.result.length() > 0 && !none && !lost && i > 0) add(b, "      " + s.result.replace("\n", "\n      ") + "\n", GREY);
        }
        list.setText(b);
    }

    /** The drive: big and still, so there is no reason to look at it. */
    private void drawDrive(String link, boolean raw, boolean rec) {
        long now = android.os.SystemClock.elapsedRealtime();
        String s, t;
        if (!rec) {
            s = app.watch == null ? "The drive" : "Drive saved";
            t = app.watch == null ? "Tap START while parked, then drive as usual for 15 minutes or more, with cruise and lane keeping if the road allows. It records by itself: do not touch the screen."
                : "In Downloads:\n" + app.saved + "\nSend that file, whatever it says.";
            if (!raw) t = "The CAN box is not connected, so there is nothing to record.";
            else if (app.moving()) t = "The car is moving. Park first.";
            else if (app.mute()) t = "No data comes from the CAN box. Wait until it says connected.";
            startB.setVisibility(raw && !app.moving() ? View.VISIBLE : View.INVISIBLE);
            bar2.setProgress(0);
        } else {
            long m = (now - app.driveAt) / 60000;
            s = "Recording by itself";
            t = openAt > 0 ? "Passenger: tap when the dash shows it, and again when it goes away." : "Driver: nothing to do here. It saves by itself when you stop.\n" + m + " min";
            bar2.setProgress(0);
            for (int i = 0; i < markB.length; i++) {
                boolean on = app.watch.state[i] == 1;
                markB[i].setText(Sensing.MARKS[i] + (on ? ": ON" : ": off"));
                ((android.graphics.drawable.GradientDrawable) markB[i].getBackground()).setColor(on ? 0xFF2E7D32 : 0xFF333A46);
            }
        }
        small.setText("NOT TESTED YET. Only useful once the camera is repaired and the dash shows no warning.\n" + link);
        SpannableStringBuilder b = new SpannableStringBuilder(s + "\n");
        int at = b.length(); b.append(t); b.setSpan(new android.text.style.RelativeSizeSpan(0.42f), at, b.length(), 0); b.setSpan(new ForegroundColorSpan(0xFFB4BDCB), at, b.length(), 0);
        big.setText(b); big.setTextColor(rec ? GREEN : Color.WHITE);
        SpannableStringBuilder l = new SpannableStringBuilder();
        for (Guide.Step x : app.steps) add(l, "   " + x.name + (x.result.length() == 0 ? "" : x.result.equals(App.NO_DATA) ? ": no data" : x.result.startsWith("nothing") ? ": nothing changed" : x == app.steps.get(0) ? ": done" : ": FOUND") + "\n", GREY);
        add(l, "> The drive\n", Color.WHITE);
        if (app.watch != null) {
            String n = app.watch.news(), k = app.watch.links(now);
            add(l, "\n" + (n.length() == 0 ? "Nothing new from the box so far" : "Worth a look:\n" + n) + "\n", n.length() == 0 ? GREY : GREEN);
            if (k.length() > 0) add(l, "\nFollows the marks:\n" + k + "\n", GREEN);
        }
        list.setText(l);
    }

    private TextView text(int sp) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        return t;
    }

    private void button(LinearLayout bar, String s, final Runnable r) {
        Button b = new Button(this);
        b.setText(s);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); } });
        bar.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
    }

    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }

    private static void add(SpannableStringBuilder b, String s, int color) {
        int at = b.length();
        b.append(s);
        b.setSpan(new ForegroundColorSpan(color), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void draw() {
        if (batt.getVisibility() == View.VISIBLE) { drawBattery(); return; }
        if (guided.getVisibility() == View.VISIBLE) { drawGuide(); return; }
        SpannableStringBuilder b = new SpannableStringBuilder();
        synchronized (app) {
            head.setText(app.link() + "   Speed: " + (app.kmh < 0 ? "-" : Math.round(app.kmh / 1.609344f) + " mph")
                + "   Tap what the dash power flow shows\nMessages: " + app.total + "   Frame types: " + app.rows.size()
                + "   Orange = byte that has changed\nLog: " + app.file);
            if (app.rows.isEmpty()) add(b, "No CAN frames yet. Engine on, then open a door or press the A/C buttons.\n\n", ORANGE);
            for (Frames.Row r : app.rows.values()) {
                add(b, r.key + "  x" + r.count + "\n", GREY);
                for (int i = 0; i < r.last.length; i++) add(b, Frames.hex(r.last[i]) + " ", r.varies(i) ? ORANGE : Color.WHITE);
                if (r.key.contains("NEW") || r.key.contains("HYBRID")) add(b, "  <- not used by the unit's app", GREEN);
                b.append("\n");
                String g = Frames.guess(r.last);
                if (g != null) add(b, g + "\n", GREEN);
                b.append("\n");
            }
            for (Map.Entry<String, String> e : app.other.entrySet()) add(b, e.getKey() + " = " + e.getValue() + "\n", GREY);
            b.append("\n");
            for (String s : app.info) add(b, s + "\n", GREY);
        }
        body.setText(b);
    }
}
