package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** El resumen al llegar (ver {@link Arrival}): flota sobre el mapa, sin cuadros. En el inicio sobre el mapa deja ver el carro y la barra. */
final class ArrivalView extends View {
    interface Host { void drives(); void closed(); void replay(); }

    /** Hay camino guardado: se ofrece volver a verlo. Nunca empieza solo. */
    boolean replay;

    private static final float WIDE = 960;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Host host;
    private final boolean floating;
    private final int ink, soft, base;
    private final Trips.Sum s;
    private final double[] share;
    private final String title, when, note, linkText;
    private final int noteColor;
    private final long life;
    private Bitmap veil;
    private long from, leaving;
    final int kind;
    final Trips trips;
    final long wall;
    private float u, x0, replayW;

    ArrivalView(Context c, int kind, Trips t, long wall, boolean floating, boolean h24, int ink, int soft, int base, Host host) {
        super(c);
        this.kind = kind; trips = t; this.wall = wall;
        this.host = host; this.floating = floating; this.ink = ink; this.soft = soft; this.base = base;
        Trips.Drive d = t.last();
        s = d.total(); share = s.share();
        title = I18n.t(kind == Arrival.ARRIVED ? "Llegaste" : "Último recorrido");
        java.text.DateFormat hm = I18n.sdf(h24 ? "HH:mm" : "h:mm a");
        when = I18n.sdf("en".equals(I18n.lang) ? "EEE, MMM d" : "EEE d MMM").format(new java.util.Date(d.from)) + "  ·  " + hm.format(new java.util.Date(d.from)) + " – " + hm.format(new java.util.Date(d.to));
        linkText = I18n.t("Todos los recorridos") + "  ›";
        String n = s.litres > 0.001 ? TripsPanel.fuel(s.litres) + " " + I18n.t("de gasolina") : "";
        double a = s.avg(), m = Arrival.month(t, wall);
        int green = Main.LIGHT ? 0xFF1B7F4E : FlowView.GREEN, col = soft;
        String cmp = "";
        if (Arrival.best(t, wall)) { cmp = I18n.t("Tu mejor recorrido del mes"); col = green; }
        else if (!Double.isNaN(a) && !Double.isNaN(m)) {
            float dif = Math.abs(Units.to("L/100 km", (float) a) - Units.to("L/100 km", (float) m));
            if (dif < 1 && Units.converts("L/100 km") || dif < 0.2f) cmp = I18n.t("Igual que tu promedio del mes");
            else { cmp = String.format(I18n.num, "%.1f", dif) + " " + Units.unit("L/100 km") + " " + I18n.t(a < m ? "mejor que tu mes" : "peor que tu mes"); if (a < m) col = green; }
        }
        if (Double.isNaN(a)) cmp = I18n.t("El consumo sale cuando el carro empieza un promedio nuevo");
        note = cmp.length() == 0 ? n : n.length() == 0 ? cmp : cmp + "  ·  " + n;
        noteColor = col;
        life = kind == Arrival.ARRIVED ? 45000 : 20000;
        setContentDescription(title + ". " + TripsPanel.dist(s.km) + ", " + TripsPanel.avg(s) + ", " + TripsPanel.time(s.sec));
    }

    /** El inicio se rearmó (por ejemplo, al apagarse las luces cambia a claro): sigue donde iba el de antes. */
    void follow(ArrivalView old) { from = old.from; }

    boolean leaving() { return leaving != 0; }

    void leave() { if (leaving == 0) { leaving = SystemClock.uptimeMillis(); invalidate(); } }

    private static float ease(float v) { v = Math.max(0, Math.min(1, v)); return 1 - (1 - v) * (1 - v) * (1 - v); }
    private static float ramp(float v, float a, float b) { v = Math.max(0, Math.min(1, (v - a) / (b - a))); return v * v * (3 - 2 * v); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        u = Math.min(h / 720f, w / (floating ? 1920f : 1080f));
        x0 = floating ? 850 : (w / u - WIDE) / 2;
        // el velo: una imagen chica, agrandada. En el inicio sobre el mapa deja libres el carro, la fila de arriba y la barra
        int bw = 96, bh = 36;
        int[] px = new int[bw * bh];
        for (int y = 0; y < bh; y++) for (int x = 0; x < bw; x++) {
            float fx = (x + 0.5f) / bw * w / u, fy = (y + 0.5f) / bh * h / u;
            float a = floating ? ramp(fx, 700, 900) * ramp(fy, 40, 120) * (1 - ramp(fy, 580, 640)) : 1;
            px[y * bw + x] = Floating.alpha(base, 0.97f * a);
        }
        veil = Bitmap.createBitmap(px, bw, bh, Bitmap.Config.ARGB_8888);
    }

    private float text(Canvas c, String t, float x, float y, float size, int color, Typeface f, float a, boolean right) {
        p.setTypeface(f); p.setTextSize(size); p.setColor(Floating.alpha(color, a * ((color >>> 24) / 255f)));
        p.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(t, x, y, p);
        return p.measureText(t);
    }

    private void number(Canvas c, float x, String all, String label, float a, float rise) {
        int k = all.lastIndexOf(' ');
        float w = text(c, k < 0 ? all : all.substring(0, k), x, 296 + rise, 88, ink, light, a, false);
        if (k > 0) text(c, all.substring(k + 1), x + w + 10, 296 + rise, 28, soft, regular, a, false);
        text(c, label, x + 4, 336 + rise, 22, soft, regular, a, false);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (from == 0) from = now;
        float t = now - from, out = leaving == 0 ? 1 : 1 - (now - leaving) / 300f;
        if (out <= 0) { post(new Runnable() { public void run() { host.closed(); } }); return; }
        if (leaving == 0 && t > life) { leave(); }
        float in = ease(t / 450) * out;
        p.setColor(0xFF000000); p.setAlpha(Math.round(255 * in));
        r.set(0, 0, getWidth(), getHeight());
        c.drawBitmap(veil, null, r, p);
        p.setAlpha(255);
        c.save();
        c.scale(u, u);
        c.translate(x0, 0);
        float a0 = ease((t - 120) / 500) * out;
        text(c, title, 0, 150 + 14 * (1 - a0), 52, ink, light, a0, false);
        text(c, when, 3, 190 + 14 * (1 - a0), 22, soft, regular, a0, false);
        text(c, linkText, WIDE, 150, 22, soft, medium, a0, true);
        float n1 = ease((t - 300) / 1000), n2 = ease((t - 420) / 1000), n3 = ease((t - 540) / 1000);
        double avg = s.avg();
        number(c, 0, TripsPanel.dist(s.km * n1), I18n.t("Distancia"), Math.min(1, n1 * 2) * out, 18 * (1 - n1));
        number(c, 350, Double.isNaN(avg) ? "— " + Units.unit("L/100 km") : String.format(I18n.num, "%.1f", Units.to("L/100 km", (float) avg) * n2) + " " + Units.unit("L/100 km"), I18n.t("Promedio"), Math.min(1, n2 * 2) * out, 18 * (1 - n2));
        long min = Math.round(s.sec / 60 * n3);
        number(c, 700, min < 60 ? min + " min" : min / 60 + ":" + (min % 60 < 10 ? "0" : "") + min % 60 + " h", I18n.t("Tiempo"), Math.min(1, n3 * 2) * out, 18 * (1 - n3));
        if (share != null) bar(c, t, out);
        float a4 = ease((t - 1500) / 500) * out;
        text(c, note, 2, share != null ? 556 : 420, 25, noteColor, medium, a4, false);
        if (replay) {
            float a5 = ease((t - 1700) / 500) * out;
            String b = I18n.t("Ver este recorrido");
            p.setTypeface(medium); p.setTextSize(24); replayW = p.measureText(b) + 92;
            float bx = WIDE - replayW;
            p.setColor(Floating.alpha(ink, 0.12f * a5)); r.set(bx, 520, WIDE, 580); c.drawRoundRect(r, 30, 30, p);
            p.setColor(Floating.alpha(ink, a5)); android.graphics.Path q = new android.graphics.Path(); q.moveTo(bx + 30, 538); q.lineTo(bx + 30, 562); q.lineTo(bx + 50, 550); q.close(); c.drawPath(q, p);
            text(c, b, bx + 64, 558, 24, ink, medium, a5, false);
        }
        c.restore();
        if (t < 2300 || leaving != 0) postInvalidateOnAnimation(); else postInvalidateDelayed(Math.max(16, life - (long) t + 20));
    }

    /** Cuánto del tiempo andando movió la batería, el motor o se cargó. */
    private void bar(Canvas c, float t, float out) {
        int[] col = Main.LIGHT ? new int[]{0xFF2F7FE0, 0xFFF08A24, 0xFF22A565} : new int[]{FlowView.BLUE, FlowView.AMBER, FlowView.GREEN};
        String[] nm = {"Batería", "Motor", "Cargando"};
        float grow = ease((t - 700) / 1000), x = 0, gap = 6, h = 16, y = 392;
        p.setColor(Floating.alpha(ink, 0.10f * Math.min(1, grow * 3) * out));
        r.set(0, y, WIDE, y + h); c.drawRoundRect(r, h / 2, h / 2, p);
        c.save();
        c.clipRect(0, y - 2, WIDE * grow, y + h + 2);
        for (int i = 0; i < 3; i++) {
            float w = (float) share[i] * WIDE;
            if (w >= 3) {
                p.setColor(Floating.alpha(col[i], out));
                r.set(x, y, Math.max(x + h, x + w - (x + w < WIDE - 1 ? gap : 0)), y + h); c.drawRoundRect(r, h / 2, h / 2, p);
            }
            x += w;
        }
        c.restore();
        int[] pc = percents(share);
        for (int i = 0; i < 3; i++) {
            float a = ease((t - 900 - 120 * i) / 500) * out, xx = i * 350;
            p.setColor(Floating.alpha(col[i], a)); c.drawCircle(xx + 8, 454, 7, p);
            float w = text(c, Math.round(pc[i] * grow) + "%", xx + 26, 464, 32, ink, medium, a, false);
            text(c, I18n.t(nm[i]), xx + 26 + w + 10, 464, 22, soft, regular, a, false);
        }
    }

    /** Enteros que suman 100. */
    static int[] percents(double[] v) {
        int[] n = new int[v.length];
        int sum = 0;
        for (int i = 0; i < v.length; i++) sum += n[i] = (int) Math.floor(v[i] * 100 + 1e-9);
        for (; sum < 100; sum++) {
            int k = 0;
            for (int i = 1; i < v.length; i++) if (v[i] * 100 - n[i] > v[k] * 100 - n[k]) k = i;
            n[k]++;
        }
        return n;
    }

    /** Fuera del resumen los toques siguen de largo: el carro, el mapa de arriba y la barra de apps. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / u - x0, y = e.getY() / u;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return leaving == 0 && (!floating || x > -60 && y > 90 && y < 600);
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            if (replay && x > WIDE - replayW - 20 && x < WIDE + 40 && y > 500 && y < 600) { host.replay(); return true; }
            if (x > WIDE - 330 && x < WIDE + 60 && y > 100 && y < 190) host.drives();
            leave();
        }
        return true;
    }
}
