package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Pantalla del computador de viaje: una tarjeta por vista y la lista de recorridos (ver {@link Trips}). */
final class TripsPanel extends FrameLayout {
    interface Host { Trips trips(); void save(); void close(); boolean hasTrack(long id); void replay(Trips.Drive d); boolean hasYear(); void year(); boolean routes(); }

    private static final int LIST = 60;
    private final float k;
    private final Host host;
    private final boolean h24;
    private final TextView[] km = new TextView[Trips.VIEWS], avg = new TextView[Trips.VIEWS], more = new TextView[Trips.VIEWS], act = new TextView[Trips.VIEWS];
    private final Share[] share = new Share[Trips.VIEWS];
    private final LinearLayout list;
    private int listed = -1;
    private TextView nowRow;

    /** Barra con la parte de batería, motor y carga. */
    static final class Share extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private double[] v;
        Share(Context c) { super(c); }
        void set(double[] x) { v = x; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), x = 0, gap = h * 0.5f;
            int[] col = {FlowView.BLUE, FlowView.AMBER, FlowView.GREEN};
            if (v == null) { p.setColor(0x1FFFFFFF); r.set(0, 0, w, h); c.drawRoundRect(r, h / 2, h / 2, p); return; }
            for (int i = 0; i < 3; i++) {
                float q = (float) (v[i] * w);
                if (q < 1) continue;
                p.setColor(col[i]);
                r.set(x, 0, Math.max(x + h * 0.6f, x + q - (x + q < w - 1 ? gap : 0)), h);
                c.drawRoundRect(r, h / 2, h / 2, p);
                x += q;
            }
        }
    }

    TripsPanel(Context c, float k, boolean vertical, boolean h24, Host host) {
        super(c);
        this.k = k; this.host = host; this.h24 = h24;
        setClickable(true);
        setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF0A0C11, 0xFF11141B, 0xFF0B0D12}));
        LinearLayout root = col(c);
        root.setPadding(px(34), px(20), px(34), 0);
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text("Viajes", 26, FlowView.INK, true);
        top.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (host.hasYear()) {
            TextView yr = button("Tu año");
            yr.setOnClickListener(new OnClickListener() { public void onClick(View v) { TripsPanel.this.host.year(); } });
            LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-2, px(50));
            yp.rightMargin = px(12);
            top.addView(yr, yp);
        }
        TextView x = button("Cerrar");
        x.setOnClickListener(new OnClickListener() { public void onClick(View v) { TripsPanel.this.host.close(); } });
        top.addView(x, new LinearLayout.LayoutParams(-2, px(50)));
        root.addView(top);

        LinearLayout body = new LinearLayout(c);
        body.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout grid = col(c);
        int cols = vertical ? 2 : 3;
        for (int i = 0; i < Trips.VIEWS; i += cols) {
            LinearLayout row = new LinearLayout(c);
            for (int j = i; j < i + cols; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
                if (j > i) lp.leftMargin = px(12);
                row.addView(card(c, j), lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, 0, 1);
            rp.topMargin = px(12);
            grid.addView(row, rp);
        }
        list = col(c);
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        LinearLayout side = col(c);
        TextView h = text("Recorridos", 16, FlowView.SOFT, false);
        h.setPadding(0, px(14), 0, px(6));
        side.addView(h);
        side.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        body.addView(grid, vertical ? new LinearLayout.LayoutParams(-1, 0, 1.5f) : new LinearLayout.LayoutParams(0, -1, 2.1f));
        LinearLayout.LayoutParams sp = vertical ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(0, -1, 1);
        if (!vertical) sp.leftMargin = px(28);
        body.addView(side, sp);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout key = new LinearLayout(c);
        key.setGravity(Gravity.CENTER_VERTICAL);
        key.setPadding(0, px(8), 0, px(10));
        String[] kn = {"Batería", "Motor", "Cargando"};
        int[] kc = {FlowView.BLUE, FlowView.AMBER, FlowView.GREEN};
        for (int i = 0; i < 3; i++) {
            View dot = new View(c);
            dot.setBackground(round(kc[i], 5));
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(px(10), px(10));
            if (i > 0) dp.leftMargin = px(18);
            key.addView(dot, dp);
            TextView l = text(kn[i], 13, FlowView.SOFT, false);
            l.setPadding(px(6), 0, 0, 0);
            key.addView(l);
        }
        TextView note = text(host.routes() ? "Estimado. Tus rutas se guardan solo en esta pantalla" : "Estimado. No se guardan lugares ni rutas", 13, FlowView.SOFT, false);
        note.setGravity(Gravity.RIGHT);
        key.addView(note, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(key);
        addView(root, new LayoutParams(-1, -1));
        show();
    }

    private int px(float v) { return Math.round(v * k); }
    private static LinearLayout col(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private GradientDrawable round(int color, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r * k); return d; }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(getContext());
        v.setText(I18n.t(s));
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * k);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private TextView button(String s) {
        TextView x = text(s, 16, FlowView.INK, true);
        x.setGravity(Gravity.CENTER);
        x.setPadding(px(22), 0, px(22), 0);
        GradientDrawable b = round(0x1FFFFFFF, 26);
        b.setStroke(Math.max(1, px(1)), 0x2EFFFFFF);
        x.setBackground(b);
        return x;
    }

    private View card(Context c, final int i) {
        LinearLayout l = col(c);
        l.setPadding(px(18), px(4), px(18), px(14));
        GradientDrawable b = round(i == Trips.DRIVE ? 0x1F4DA3FF : 0x12FFFFFF, 18);
        b.setStroke(Math.max(1, px(1)), i == Trips.DRIVE ? 0x4D4DA3FF : 0x14FFFFFF);
        l.setBackground(b);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(text(Trips.NAMES[i], 15, FlowView.SOFT, false), new LinearLayout.LayoutParams(0, -2, 1));
        if (i >= Trips.REFUELED && i <= Trips.B) {
            act[i] = text("", 16, FlowView.BLUE, true);
            act[i].setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            act[i].setPadding(px(28), 0, 0, 0);
            act[i].setOnClickListener(new OnClickListener() { public void onClick(View v) {
                Trips t = host.trips();
                if (t == null) return;
                if (t.canUndo(i)) t.undo(i); else t.reset(i, System.currentTimeMillis());
                host.save();
                show();
            }});
        }
        if (act[i] != null) head.addView(act[i], new LinearLayout.LayoutParams(-2, -1));
        l.addView(head, new LinearLayout.LayoutParams(-1, px(48)));
        LinearLayout big = new LinearLayout(c);
        big.setGravity(Gravity.BOTTOM);
        km[i] = text("", 40, FlowView.INK, false);
        km[i].setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        avg[i] = text("", 24, FlowView.INK, false);
        avg[i].setGravity(Gravity.RIGHT);
        big.addView(km[i], new LinearLayout.LayoutParams(0, -2, 1.2f));
        big.addView(avg[i], new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, 0, 1);
        l.addView(big, bp);
        big.setGravity(Gravity.CENTER_VERTICAL);
        more[i] = text("", 14, FlowView.SOFT, false);
        l.addView(more[i]);
        share[i] = new Share(c);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, px(7));
        sp.topMargin = px(11);
        l.addView(share[i], sp);
        return l;
    }

    // ───────────────────────── valores ─────────────────────────

    static String dist(double km) {
        double v = Units.converts("km") ? km / Units.MI : km;
        return (v < 1000 ? String.format(I18n.num, "%.1f", v) : I18n.integer(Math.round(v))) + " " + Units.unit("km");
    }

    static String avg(Trips.Sum s) {
        double a = s.avg();
        return Double.isNaN(a) ? "— " + Units.unit("L/100 km") : String.format(I18n.num, "%.1f", Units.to("L/100 km", (float) a)) + " " + Units.unit("L/100 km");
    }

    static String fuel(double litres) {
        boolean l = !Units.converts("L/100 km");
        return String.format(I18n.num, "%.2f", l ? litres : litres / (Units.cons == 2 ? Units.GAL_UK : Units.GAL_US)) + " " + (l ? "L" : "gal");
    }

    static String time(double sec) {
        long m = Math.round(sec / 60);
        return m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min";
    }

    private static String line(Trips.Sum s) {
        String v = (s.litres > 0 ? fuel(s.litres) + "  ·  " : "") + time(s.sec);
        return Double.isNaN(s.kmh()) ? v : v + "  ·  " + I18n.integer(Math.round(Units.to("km/h", (float) s.kmh()))) + " " + Units.unit("km/h");
    }

    private String day(long t) {
        return I18n.sdf("en".equals(I18n.lang) ? "EEE, MMM d" : "EEE d MMM").format(new java.util.Date(t)) + "  ·  " + I18n.sdf(h24 ? "HH:mm" : "h:mm a").format(new java.util.Date(t));
    }

    private static void set(TextView v, String s) { if (!s.contentEquals(v.getText())) v.setText(s); }

    private final Runnable tick = new Runnable() { public void run() { show(); postDelayed(this, 1000); } };

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(tick);
        if (v == VISIBLE) post(tick);
    }

    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

    private void show() {
        Trips t = host.trips();
        if (t == null) return;
        long wall = System.currentTimeMillis();
        for (int i = 0; i < Trips.VIEWS; i++) {
            Trips.Sum s = t.view(i, wall);
            set(km[i], dist(s.km));
            set(avg[i], avg(s));
            Trips.Sum tank = i == Trips.REFUELED && s.km < 15 ? t.lastTank() : null;     // recién cargado: el tanque que terminó, para compararlo con el surtidor
            set(more[i], tank != null && tank.km > 1 ? I18n.t("Tanque anterior") + ": " + dist(tank.km) + (tank.litres > 0 ? "  ·  " + fuel(tank.litres) : "") : line(s));
            share[i].set(s.share());
            if (act[i] != null) set(act[i], I18n.t(t.canUndo(i) ? "Deshacer" : i == Trips.REFUELED ? "Ya cargué" : "Reiniciar"));
        }
        if (listed != t.drives.size()) fill(t);
        else if (nowRow != null) set(nowRow, dist(t.last().total().km) + "  ·  " + avg(t.last().total()));
    }

    private void fill(Trips t) {
        listed = t.drives.size();
        list.removeAllViews();
        nowRow = null;
        if (listed == 0) {
            TextView e = text("Aquí van a salir tus recorridos", 15, FlowView.SOFT, false);
            e.setPadding(0, px(10), 0, 0);
            list.addView(e);
        }
        for (int i = listed - 1; i >= Math.max(0, listed - LIST); i--) {
            final Trips.Drive d = t.drives.get(i);
            Trips.Sum s = d.total();
            LinearLayout r = col(getContext());
            r.setPadding(0, px(10), 0, px(12));
            if (host.hasTrack(d.id)) {
                LinearLayout h = new LinearLayout(getContext());
                h.setGravity(Gravity.CENTER_VERTICAL);
                h.addView(text(day(d.from), 13, FlowView.SOFT, false), new LinearLayout.LayoutParams(0, -2, 1));
                h.addView(text("▶  Ver", 14, FlowView.BLUE, true));
                r.addView(h);
                r.setOnClickListener(new OnClickListener() { public void onClick(View v) { host.replay(d); } });
            } else r.addView(text(day(d.from), 13, FlowView.SOFT, false));
            TextView v = text("", 18, FlowView.INK, false);
            v.setText(dist(s.km) + "  ·  " + avg(s));
            v.setPadding(0, px(5), 0, px(5));
            r.addView(v);
            if (i == listed - 1) nowRow = v;
            TextView m = text("", 13, FlowView.SOFT, false);
            m.setText(line(s));
            r.addView(m);
            Share b = new Share(getContext());
            b.set(s.share());
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, px(5));
            bp.topMargin = px(8);
            r.addView(b, bp);
            list.addView(r);
        }
    }
}
