package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/** El resumen del año (ver {@link YearStats}): cinco páginas cortas con tu carro girando al lado. Se toca a la derecha o a la izquierda para pasar. */
final class YearView extends FrameLayout {
    interface Host { void close(); }

    private static final int INK = 0xFFF4F6FA, DIM = 0xFFA4ADBC, BG = 0xFF08090C, GREY = 0xFF5C6575;
    private static final float LEG = 5200;
    private final YearStats y;
    private final CarView car;
    private final Host host;
    private final View words;
    private final int accent, days;
    private final Track.Points way;
    private final int[] pages;
    private float u = 1, clock = -400, yaw = 24, out;
    private long seen;
    private boolean leaving, closed;
    /** Solo pruebas: quieta en ese instante. */
    float freeze = -1;

    /** way: por dónde fue el recorrido más largo, o null. */
    YearView(Context c, YearStats y, Track.Points way, long wall, float[] color, int accent, Host host) {
        super(c);
        this.y = y; this.way = way; this.host = host; this.accent = accent; days = y.days(wall);
        int n = 0; int[] l = new int[5];
        l[n++] = 0;
        if (!Double.isNaN(y.all.avg())) l[n++] = 1;
        if (y.all.share() != null) l[n++] = 2;
        if (y.longest != null) l[n++] = 3;
        l[n++] = 4;
        pages = java.util.Arrays.copyOf(l, n);
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        car = new CarView(c, 720f * m.widthPixels / Math.max(1, m.heightPixels), 720, 1.15f, true);
        car.color(color[0], color[1], color[2]);
        addView(new Back(c), new LayoutParams(-1, -1)); addView(car, new LayoutParams(-1, -1));
        words = new Words(c); addView(words, new LayoutParams(-1, -1));
        setClickable(true);
        setAlpha(0); animate().alpha(1).setDuration(500);
        setContentDescription(I18n.t("Tu año"));
    }

    private static float cl(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float ease(float v) { v = cl(v); return 1 - (1 - v) * (1 - v) * (1 - v); }
    private static float ramp(float t, float a, float b) { float v = cl((t - a) / (b - a)); return v * v * (3 - 2 * v); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); u = h / 720f; }

    private int page() { return Math.max(0, Math.min(pages.length - 1, (int) (Math.max(0, clock) / LEG))); }

    private void leave() { if (leaving) return; leaving = true; animate().alpha(0).setDuration(350).withEndAction(new Runnable() { public void run() { if (!closed) { closed = true; host.close(); } } }); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float x = e.getX() / u, yy = e.getY() / u, W = getWidth() / u;
        if (x > W - 130 && yy < 120) { leave(); return true; }
        if (page() == pages.length - 1 && x < 340 && yy > 510) { leave(); return true; }
        int n = page() + (x < W * 0.3f ? -1 : 1);
        if (n >= pages.length) leave(); else clock = Math.max(0, n) * LEG;
        words.invalidate();
        return true;
    }

    private static final class Back extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Back(Context c) { super(c); }
        private Shader floor, halo;
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            floor = new LinearGradient(0, h * 0.54f, 0, h, new int[]{BG, 0xFF15181F, 0xFF0A0B0F}, null, Shader.TileMode.CLAMP);
            halo = new RadialGradient(w * 0.73f, h * 0.55f, h, new int[]{0x3A6E8BB8, 0x166E8BB8, 0}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c) { c.drawColor(BG); p.setShader(floor); c.drawRect(0, getHeight() * 0.54f, getWidth(), getHeight(), p); p.setShader(halo); c.drawRect(0, 0, getWidth(), getHeight(), p); p.setShader(null); }
    }

    private final class Words extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        Words(Context c) { super(c); }

        private float text(Canvas c, String s, float x, float yy, float size, float room, int color, Typeface f, float a, Paint.Align al) {
            if (a <= 0) return 0;
            p.setTypeface(f); p.setTextSize(size); p.setTextAlign(al);
            float w = p.measureText(s);
            if (w > room) { p.setTextSize(size * room / w); w = room; }
            p.setColor(Floating.alpha(color, a)); c.drawText(s, x, yy, p);
            return w;
        }
        private void head(Canvas c, String s, float a) { text(c, s, 110, 160 + 18 * (1 - a), 34, 760, DIM, regular, a, Paint.Align.LEFT); }
        private void big(Canvas c, String n, String k, float a) { float w = text(c, n, 104, 300, 150, 620, INK, light, a, Paint.Align.LEFT); text(c, k, 122 + w, 300, 40, 820 - w, DIM, regular, a, Paint.Align.LEFT); }
        private void line(Canvas c, String s, float yy, float a) { text(c, s, 110, yy + 18 * (1 - a), 29, 760, INK, regular, a, Paint.Align.LEFT); }
        private String unit(String all) { return all.substring(all.lastIndexOf(' ') + 1); }
        private String num(double km, float grow) { double v = Units.converts("km") ? km / Units.MI : km; return v < 100 ? String.format(I18n.num, "%.1f", v * grow) : I18n.integer(Math.round(v * grow)); }
        private String gas(double l) { String v = TripsPanel.fuel(l); double n = Units.converts("L/100 km") ? l / (Units.cons == 2 ? Units.GAL_UK : Units.GAL_US) : l; return n < 10 ? v.substring(0, v.lastIndexOf(' ')) : I18n.integer(Math.round(n)); }
        private String cons(double a, float grow) { return String.format(I18n.num, "%.1f", Units.to("L/100 km", (float) a) * grow); }
        private String date(String f, String es, long t) { String s = I18n.sdf("en".equals(I18n.lang) ? f : es).format(new java.util.Date(t)); return s.substring(0, 1).toUpperCase(I18n.loc) + s.substring(1); }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = seen == 0 ? 16 : Math.min(55, now - seen);
            seen = now;
            if (freeze >= 0) clock = freeze; else clock = Math.min(clock + dt, pages.length * LEG - 1);      // la última se queda
            int i = page(), k = pages[i]; float t = clock - i * LEG, off = i < pages.length - 1 ? 1 - ramp(t, LEG - 380, LEG - 40) : 1;
            float[] to = {34, 68, 142, 218, 322};
            yaw += (to[k] + Math.min(t, LEG) * 0.002f - yaw) * (freeze >= 0 ? 1 : 1 - (float) Math.exp(-dt / 620));
            float W = getWidth() / u;
            car.direct(yaw, 9, Math.min(920, W * 0.48f), W * 0.73f, 410, 1, 0, 1, 9, 1, 1, 0, 0);
            c.save(); c.scale(u, u);
            for (int q = 0; q < pages.length; q++) {
                float x = 110 + q * 106, w = 94 * (q < i ? 1 : q > i ? 0 : i == pages.length - 1 ? ease(t / 900) : cl(t / LEG));
                p.setColor(0x33FFFFFF); r.set(x, 54, x + 94, 59); c.drawRoundRect(r, 2.5f, 2.5f, p);
                if (w > 5) { p.setColor(0xEBFFFFFF); r.right = x + w; c.drawRoundRect(r, 2.5f, 2.5f, p); }
            }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.2f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(INK);
            c.drawLine(W - 66, 44, W - 42, 68, p); c.drawLine(W - 42, 44, W - 66, 68, p); p.setStyle(Paint.Style.FILL);
            float a = ease((t - 100) / 600) * off, b = ease((t - 200) / 600) * off, d = ease((t - 800) / 600) * off, grow = ease((t - 200) / 1500);
            Trips.Sum s = y.all;
            if (k == 0) {
                head(c, I18n.t("Tu") + " " + y.year, a);
                big(c, num(s.km, grow), unit(TripsPanel.dist(s.km)).equals("mi") ? I18n.t("millas") : "km", b);
                line(c, y.drives + " " + I18n.t("recorridos") + ", " + I18n.t("unas") + " " + num(s.km / days, 1) + " " + Units.unit("km") + " " + I18n.t("al día"), 362, d);
                java.util.Calendar q = java.util.Calendar.getInstance(); q.setTimeInMillis(y.since);
                if (q.get(java.util.Calendar.DAY_OF_YEAR) > 10) text(c, I18n.t("Desde el") + " " + I18n.sdf("en".equals(I18n.lang) ? "MMMM d" : "d 'de' MMMM").format(new java.util.Date(y.since)), 110, 408, 23, 760, DIM, regular, ease((t - 1100) / 600) * off, Paint.Align.LEFT);
            } else if (k == 1) {
                head(c, I18n.t("Promedio del año"), a); big(c, cons(s.avg(), grow), Units.unit("L/100 km"), b);
                if (y.months > 1 && y.bestMonth >= 0) { line(c, date("MMMM", "MMMM", month(y.bestMonth)) + " " + I18n.t("fue tu mejor mes"), 356, d); months(c, t, off); }
                else line(c, TripsPanel.fuel(s.litres) + " " + I18n.t("de gasolina"), 356, d);
            } else if (k == 2) {
                double[] h = s.share(); int[] pc = ArrivalView.percents(h), col = {FlowView.BLUE, FlowView.AMBER, FlowView.GREEN}; String[] nm = {"Batería", "Motor", "Cargando"};
                head(c, I18n.t("Solo con batería"), a); big(c, Math.round(pc[0] * grow) + "%", I18n.t("del tiempo andando"), b);
                float x = 110, g = 780 * ease((t - 700) / 1100);
                for (int q = 0; q < 3; q++) {
                    float w = (float) h[q] * 780, e = ease((t - 1100 - q * 120) / 600) * off;
                    c.save(); c.clipRect(110, 380, 110 + g, 420);
                    if (w > 3) { p.setColor(Floating.alpha(col[q], off)); r.set(x, 390, Math.max(x + 14, x + w - (q < 2 ? 6 : 0)), 410); c.drawRoundRect(r, 10, 10, p); }
                    c.restore(); x += w;
                    p.setColor(Floating.alpha(col[q], e)); c.drawCircle(118 + q * 262, 462, 7, p);
                    float tw = text(c, pc[q] + "%", 136 + q * 262, 472, 32, 120, INK, medium, e, Paint.Align.LEFT); text(c, I18n.t(nm[q]), 146 + q * 262 + tw, 472, 22, 140, DIM, regular, e, Paint.Align.LEFT);
                }
            } else if (k == 3) {
                Trips.Sum q = y.longest.total();
                head(c, I18n.t("Tu recorrido más largo"), a); big(c, num(q.km, grow), unit(TripsPanel.dist(q.km)).equals("mi") ? I18n.t("millas") : "km", b);
                line(c, date("EEEE, MMMM d", "EEEE d 'de' MMMM", y.longest.from) + "  ·  " + TripsPanel.time(q.sec) + (Double.isNaN(q.avg()) ? "" : "  ·  " + TripsPanel.avg(q)), 356, d);
                if (way != null) way(c, t, off);
            } else {
                text(c, I18n.t("Así fue tu") + " " + y.year, 104, 170 + 18 * (1 - a), 64, 800, INK, light, a, Paint.Align.LEFT);
                double[] h = s.share();
                String[][] g = {{num(s.km, 1), unit(TripsPanel.dist(s.km)).equals("mi") ? I18n.t("millas") : "km"}, {Double.isNaN(s.avg()) ? "—" : cons(s.avg(), 1), Units.unit("L/100 km")}, {h == null ? "—" : ArrivalView.percents(h)[0] + "%", I18n.t("con batería")},
                    {gas(s.litres), unit(TripsPanel.fuel(s.litres)) + " " + I18n.t("de gasolina")}, {String.valueOf(y.drives), I18n.t("recorridos")}, {s.sec >= 36000 ? I18n.integer(Math.round(s.sec / 3600)) + " h" : TripsPanel.time(s.sec), I18n.t("manejando")}};
                for (int q = 0; q < 6; q++) { float e = ease((t - 350 - q * 110) / 600), x = 108 + q % 3 * 275, yy = 300 + (q > 2 ? 140 : 0) + 18 * (1 - e); text(c, g[q][0], x, yy, 58, 250, INK, light, e, Paint.Align.LEFT); text(c, g[q][1], x + 3, yy + 34, 22, 250, DIM, regular, e, Paint.Align.LEFT); }
                float e = ease((t - 1200) / 600); p.setColor(Floating.alpha(accent, e)); r.set(108, 540, 298, 602); c.drawRoundRect(r, 31, 31, p); text(c, I18n.t("Listo"), 203, 579, 24, 170, 0xFFFFFFFF, medium, e, Paint.Align.CENTER);
            }
            c.restore();
            if (!closed && freeze < 0) postInvalidateOnAnimation(); else if (!closed) postInvalidateDelayed(120);
        }

        private long month(int m) { java.util.Calendar q = java.util.Calendar.getInstance(); q.clear(); q.set(y.year, m, 15); return q.getTimeInMillis(); }

        /** Una barra por mes con el consumo: desde cero, para no exagerar las diferencias. */
        private void months(Canvas c, float t, float off) {
            float top = 0;
            for (Trips.Sum m : y.month) if (!Double.isNaN(m.avg())) top = Math.max(top, Units.to("L/100 km", (float) m.avg()));
            for (int i = 0; i < 12; i++) {
                float x = 110 + i * 62, e = ease((t - 800 - i * 55) / 700) * off; double a = y.month[i].avg(); boolean best = i == y.bestMonth;
                float h = Double.isNaN(a) ? 0 : Units.to("L/100 km", (float) a) / top * 170 * e;
                p.setColor(Floating.alpha(best ? FlowView.GREEN : GREY, h == 0 ? 0.4f * off : off)); r.set(x, 610 - Math.max(3, h), x + 40, 610); c.drawRoundRect(r, Math.min(8, h / 2), Math.min(8, h / 2), p);
                text(c, date("MMMMM", "MMMMM", month(i)).substring(0, 1), x + 20, 640, 19, 40, DIM, regular, off, Paint.Align.CENTER);
                if (best) text(c, cons(a, 1), x + 20, 600 - h, 22, 90, INK, medium, e, Paint.Align.CENTER);
            }
        }

        /** El camino de verdad, con sus colores. */
        private void way(Canvas c, float t, float off) {
            double a = 999, b = -999, d = 999, e = -999, cs = Math.cos(Math.toRadians(way.la[0]));
            for (int i = 0; i < way.n; i++) { a = Math.min(a, way.lo[i]); b = Math.max(b, way.lo[i]); d = Math.min(d, way.la[i]); e = Math.max(e, way.la[i]); }
            double k = Math.min(740 / Math.max(1e-6, (b - a) * cs), 200 / Math.max(1e-6, e - d));
            int m = Math.max(1, (int) ((way.n - 1) * cl((t - 700) / 2400))), st = Math.max(1, way.n / 500);
            float lx = 0, ly = 0; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); p.setStrokeCap(Paint.Cap.ROUND);
            float fx = (float) (122), fy = 410;
            for (int i = 0; i <= m; i += st) {
                float x = fx + (float) ((way.lo[i] - a) * cs * k), yy = fy + (float) ((e - way.la[i]) * k); int s = way.st[i];
                if (i > 0) { p.setColor(Floating.alpha(s == Flow.BATTERY ? FlowView.BLUE : s == Flow.CHARGING ? FlowView.GREEN : s == Flow.STOPPED || s == Flow.UNKNOWN ? GREY : FlowView.AMBER, off)); c.drawLine(lx, ly, x, yy, p); }
                lx = x; ly = yy;
            }
            p.setStyle(Paint.Style.FILL); p.setColor(Floating.alpha(INK, off)); c.drawCircle(lx, ly, 9, p);
        }
    }
}
