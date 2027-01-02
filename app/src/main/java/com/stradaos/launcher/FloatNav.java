package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/**
 * Arriba y al centro del inicio sobre el mapa: la barra «¿A dónde vamos?» con micrófono y, durante la guía, el próximo giro. Abajo,
 * la llegada y «Terminar». Mide en píxeles de 1920 × 720 y no lleva cuadros: solo un velo suave para que se lea.
 */
final class FloatNav extends View {
    interface Host { void search(); void voice(); void menu(); void end(); void go(); void dismiss(); }

    /** Una propuesta debajo de la barra: un destino de costumbre o el resumen del año. */
    static final class Offer { String title = "", sub = "", button = ""; boolean star; Object what; }

    /** Lo que se muestra durante la guía. */
    static final class Turn { int icon; Bitmap arrow; String dist = "", road = "", then = "", eta = "", rest = "", note = ""; int thenIcon = -1; boolean alert; }

    static final float BAR_W = 520, W = 760, TOP_H = 176, BOTTOM_Y = 524, BOTTOM_H = 64;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Host host;
    private final int ink, soft, base, accent;
    private final Bitmap mic, glass;
    private final Nav.ManeuverView arrow, small;
    private Turn turn;
    private float u = 1, in, endX;
    private int down;

    FloatNav(Context c, int ink, int soft, int base, int accent, Bitmap mic, Bitmap glass, Host host) {
        super(c);
        this.ink = ink; this.soft = soft; this.base = base; this.accent = accent; this.mic = mic; this.glass = glass; this.host = host;
        arrow = new Nav.ManeuverView(c); small = new Nav.ManeuverView(c);
        arrow.tint(ink); small.tint(soft);
        setContentDescription(I18n.t("¿A dónde vamos?"));
    }

    void show(Turn t) {
        if (t == null && turn == null) return;
        if (t != null && turn == null) in = 0;
        turn = t;
        setContentDescription(t == null ? I18n.t("¿A dónde vamos?") : t.dist + " " + t.road);
        invalidate();
    }

    boolean guiding() { return turn != null; }

    private Offer offer, shownOffer;
    private float offerIn, warnIn, redIn, fineIn;
    private int warnLevel, warnDoors;
    private boolean fine;
    private String warnText = "";
    private long tick;
    private final Path door = new Path();

    void offer(Offer o) { if (o == offer) return; offer = o; if (o != null) shownOffer = o; invalidate(); }
    Offer offered() { return offer; }

    /** Puerta abierta andando (ver {@link DoorWarn}); fine: «todo cerrado», un momento. */
    void warn(int level, int doors, boolean fine) {
        if (level == warnLevel && doors == warnDoors && fine == this.fine) return;
        warnLevel = level; this.fine = fine;
        if (level > 0) { warnDoors = doors; warnText = I18n.t(DoorWarn.name(doors)); setContentDescription(warnText); }
        invalidate();
    }

    private static float near(float v, float goal, float dt, float ms) { return Math.abs(goal - v) < 0.005f ? goal : v + (goal - v) * (1 - (float) Math.exp(-dt / ms)); }

    /** El carro visto desde arriba, con lo que está abierto en color. */
    private void little(Canvas c, float x, float y, int col, float a) {
        c.save(); c.translate(x, y);
        p.setColorFilter(null); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(4.6f); p.setColor(Floating.alpha(ink, a));
        r.set(-20, -40, 20, 40); c.drawRoundRect(r, 15, 15, p);
        door.rewind(); door.moveTo(-12, -13); door.quadTo(0, -20, 12, -13); door.moveTo(-11, 23); door.quadTo(0, 27, 11, 23); c.drawPath(door, p);
        p.setStrokeWidth(7.5f); p.setColor(Floating.alpha(col, a));
        for (int i = 0; i < 4; i++) if ((warnDoors >> i & 1) != 0) { float s = i % 2 == 0 ? -1 : 1, t = i < 2 ? -9 : 7; c.drawLine(22 * s, t, 41 * s, t + 15, p); }
        if ((warnDoors & 16) != 0) c.drawLine(-15, 48, 15, 48, p);
        if ((warnDoors & 32) != 0) c.drawLine(-15, -48, 15, -48, p);
        p.setStyle(Paint.Style.FILL); c.restore();
    }

    /** true si tapó la barra o la guía. */
    private boolean warning(Canvas c, float cx, long now) {
        float dt = tick == 0 ? 16 : Math.min(60, now - tick);
        tick = now;
        warnIn = near(warnIn, warnLevel > 0 ? 1 : 0, dt, 170); redIn = near(redIn, warnLevel == DoorWarn.FAST ? 1 : 0, dt, 240); fineIn = near(fineIn, fine && warnIn < 0.04f ? 1 : 0, dt, 170);
        float cover = Math.max(warnIn, fineIn);
        barIn = warnLevel > 0 || fine ? Math.min(barIn, 1 - cover) : near(barIn, cover > 0.04f ? 0 : 1, dt, 150);
        boolean light = Main.LIGHT;
        int hot = FlowView.mix(light ? 0xFFB36B00 : 0xFFFFB02E, light ? 0xFFD42A1C : 0xFFFF4838, redIn);
        if (warnIn > 0) {
            if (redIn > 0.01f) {
                float q = (0.62f + 0.38f * (float) Math.sin(now / 210.0)) * redIn * warnIn;
                p.setColor(0xFF000000); p.setColorFilter(null);
                p.setShader(new android.graphics.LinearGradient(0, 0, 430, 0, Floating.alpha(0xFFFF4838, 0.5f * q), 0x00FF4838, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, 0, 430, 720, p); p.setShader(null);
            }
            veil(c, cx, 80, 640, 170, warnIn);
            p.setTypeface(regular); p.setTextSize(44);
            float w = Math.min(720, p.measureText(warnText)), x = cx - (w + 100) / 2, up = -16 * (1 - warnIn);
            little(c, x + 38, 74 + up, hot, warnIn);
            text(c, warnText, x + 100, 72 + up, 44, 730, light ? hot : FlowView.mix(hot, 0xFFFFFFFF, 0.25f), regular, warnIn, Paint.Align.LEFT);
            text(c, I18n.t(warnLevel == DoorWarn.FAST || redIn > 0.5f ? "Oríllate y ciérrala" : "Detente y ciérrala"), x + 102, 108 + up, 25, 700, ink, regular, 0.86f * warnIn, Paint.Align.LEFT);
        }
        if (fineIn > 0) {
            veil(c, cx, 62, 460, 120, fineIn);
            String s = I18n.t("Todo cerrado");
            p.setTypeface(regular); p.setTextSize(33);
            float w = p.measureText(s), x = cx - (w + 66) / 2;
            p.setColor(Floating.alpha(FlowView.GREEN, fineIn)); c.drawCircle(x + 25, 58, 25, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.5f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Floating.alpha(0xFF0B0D12, fineIn)); c.drawLine(x + 15, 59, x + 22, 67, p); c.drawLine(x + 22, 67, x + 36, 50, p); p.setStyle(Paint.Style.FILL);
            text(c, s, x + 66, 69, 33, 400, ink, regular, fineIn, Paint.Align.LEFT);
        }
        // solo mientras algo cambia: el aviso quieto no necesita dibujarse 60 veces por segundo
        boolean going = warnIn != (warnLevel > 0 ? 1 : 0) || redIn > 0 || fineIn != (fine && warnIn < 0.04f ? 1 : 0) || warnLevel == 0 && !fine && barIn < 1;
        if (going) postInvalidateOnAnimation(); else tick = 0;
        return barIn < 0.02f;
    }

    private void offer(Canvas c, float cx) {
        offerIn = near(offerIn, offer != null ? 1 : 0, 16, 150);
        Offer o = shownOffer;
        if (offerIn <= 0 || o == null) return;
        float a = offerIn, x = cx - BAR_W / 2, y = 88 - 16 * (1 - a);
        veil(c, cx, y + 38, 420, 92, 0.85f * a);
        p.setColorFilter(null); p.setColor(Floating.alpha(base, 0.80f * a)); r.set(x, y, x + BAR_W, y + 76); c.drawRoundRect(r, 38, 38, p); p.setColor(Floating.alpha(ink, 0.10f * a)); c.drawRoundRect(r, 38, 38, p);
        p.setColor(Floating.alpha(ink, 0.12f * a)); c.drawCircle(x + 40, y + 38, 26, p);
        if (o.star) { door.rewind(); for (int i = 0; i < 10; i++) { double g = Math.PI * i / 5 - Math.PI / 2; float d = i % 2 == 0 ? 15 : 6.6f, px = x + 40 + d * (float) Math.cos(g), py = y + 39 + d * (float) Math.sin(g); if (i == 0) door.moveTo(px, py); else door.lineTo(px, py); } door.close(); p.setColor(Floating.alpha(ink, a)); c.drawPath(door, p); }
        else { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(Floating.alpha(ink, a)); door.rewind(); door.moveTo(x + 40, y + 53); door.cubicTo(x + 22, y + 36, x + 28, y + 23, x + 40, y + 23); door.cubicTo(x + 52, y + 23, x + 58, y + 36, x + 40, y + 53); c.drawPath(door, p); c.drawCircle(x + 40, y + 34, 4.4f, p); p.setStyle(Paint.Style.FILL); }
        p.setTypeface(medium); p.setTextSize(24);
        float bw = Math.max(92, p.measureText(o.button) + 52), bx = x + BAR_W - 12 - bw;
        text(c, o.title, x + 82, y + 34, 26, bx - x - 142, ink, medium, a, Paint.Align.LEFT); text(c, o.sub, x + 82, y + 60, 19, bx - x - 142, soft, regular, a, Paint.Align.LEFT);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Floating.alpha(soft, a)); c.drawLine(bx - 38, y + 31, bx - 24, y + 45, p); c.drawLine(bx - 24, y + 31, bx - 38, y + 45, p); p.setStyle(Paint.Style.FILL);
        p.setColor(Floating.alpha(accent, a)); r.set(bx, y + 12, bx + bw, y + 64); c.drawRoundRect(r, 26, 26, p);
        text(c, o.button, bx + bw / 2, y + 46, 24, bw - 20, 0xFFFFFFFF, medium, a, Paint.Align.CENTER);
        goX = bx - 8; xX = bx - 56;
        if (offerIn != (offer != null ? 1 : 0)) postInvalidateOnAnimation();
    }

    private float goX, xX, barIn = 1;

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { u = h / 720f; }

    private float text(Canvas c, String t, float x, float y, float size, float room, int color, Typeface f, float a, Paint.Align al) {
        p.setColorFilter(null); p.setTypeface(f); p.setTextSize(size); p.setTextAlign(al);
        String s = t;
        if (p.measureText(s) > room) { while (s.length() > 1 && p.measureText(s + "…") > room) s = s.substring(0, s.length() - 1); s = s.trim() + "…"; }
        p.setColor(Floating.alpha(color, a * ((color >>> 24) / 255f)));
        c.drawText(s, x, y, p);
        return p.measureText(s);
    }

    private void icon(Canvas c, Bitmap b, float x, float y, float size, int color, float a) {
        if (b == null) return;
        p.setColor(0xFF000000); p.setAlpha(Math.round(255 * a)); p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        r.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
        c.drawBitmap(b, null, r, p);
        p.setColorFilter(null); p.setAlpha(255);
    }

    private void maneuver(Canvas c, Nav.ManeuverView v, int ic, float x, float y, float size) {
        v.setIcon(ic);
        int n = Math.round(size);
        if (v.getWidth() != n) v.layout(0, 0, n, n);
        c.save(); c.translate(x, y); v.draw(c); c.restore();
    }

    /** Resplandor del color del fondo detrás de los textos. */
    private void veil(Canvas c, float x, float y, float rx, float ry, float a) {
        c.save(); c.translate(x, y); c.scale(rx, ry);
        p.setColor(0xFF000000);
        p.setShader(new android.graphics.RadialGradient(0, 0, 1, new int[]{Floating.alpha(base, 0.94f * a), Floating.alpha(base, 0.80f * a), Floating.alpha(base, 0.30f * a), Floating.alpha(base, 0)}, new float[]{0, 0.5f, 0.78f, 1}, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(-1, -1, 1, 1, p);
        p.setShader(null); c.restore();
    }

    @Override protected void onDraw(Canvas c) {
        c.save(); c.scale(u, u);
        float cx = getWidth() / u / 2;
        Turn t = turn;
        boolean over = warning(c, cx, android.os.SystemClock.uptimeMillis());
        if (over && t == null) { c.restore(); return; }
        if (barIn < 1) c.saveLayerAlpha(0, 0, getWidth() / u, t == null ? 200 : 720, Math.round(255 * barIn)); else c.save();      // vuelve de a poco después de un aviso
        if (t == null) {
            offer(c, cx);
            float x = cx - BAR_W / 2;
            p.setColor(Floating.alpha(base, 0.80f)); r.set(x, 14, x + BAR_W, 72); c.drawRoundRect(r, 29, 29, p);
            p.setColor(Floating.alpha(ink, 0.10f)); c.drawRoundRect(r, 29, 29, p);
            icon(c, glass, x + 36, 43, 28, soft, 0.9f);
            text(c, I18n.t("¿A dónde vamos?"), x + 66, 51, 23, BAR_W - 150, soft, regular, 1, Paint.Align.LEFT);
            p.setColor(Floating.alpha(ink, 0.12f)); c.drawCircle(x + BAR_W - 33, 43, 24, p);
            icon(c, mic, x + BAR_W - 33, 43, 28, ink, 1);
            c.restore();
            c.restore();
            return;
        }
        in = Math.min(1, in + 0.09f);
        float a = 1 - (1 - in) * (1 - in), up = -16 * (1 - a);
        if (!over) {
        veil(c, cx, 70, 520, 176, a);
        // el giro: flecha, distancia grande, calle y lo que sigue. Centrado como un solo grupo
        p.setTypeface(light); p.setTextSize(62);
        float dw = p.measureText(t.dist);
        p.setTypeface(medium); p.setTextSize(26);
        float rw = Math.min(470, p.measureText(t.road)), w = 108 + Math.max(dw, rw), x = cx - w / 2;
        if (t.arrow != null) icon(c, t.arrow, x + 42, 62 + up, 92, ink, a);
        else if (t.icon >= 0) maneuver(c, arrow, t.icon, x, 18 + up, 86);
        if (t.dist.length() > 0) text(c, t.dist, x + 108, 66 + up, 62, 480, t.alert ? accent : ink, light, a, Paint.Align.LEFT);
        text(c, t.road, x + 110, (t.dist.length() > 0 ? 104 : 74) + up, 26, 470, ink, medium, a, Paint.Align.LEFT);
        if (t.then.length() > 0) {
            if (t.thenIcon >= 0) maneuver(c, small, t.thenIcon, x + 108, 112 + up, 28);
            text(c, t.then, x + (t.thenIcon >= 0 ? 142 : 110), 134 + up, 20, 430, soft, regular, a, Paint.Align.LEFT);
        }
        }
        // abajo: llegada, lo que falta y terminar
        float y = BOTTOM_Y + BOTTOM_H / 2;
        veil(c, cx, y, 420, 62, a);
        p.setTypeface(medium); p.setTextSize(30);
        float ew = p.measureText(t.eta);
        p.setTypeface(regular); p.setTextSize(22);
        String end = I18n.t("Terminar");
        float sw = p.measureText(t.rest), xw = p.measureText(end) + 44, all = ew + 18 + sw + 26 + xw, bx = cx - all / 2;
        text(c, t.eta, bx, y + 10, 30, 300, ink, medium, a, Paint.Align.LEFT);
        text(c, t.rest, bx + ew + 18, y + 8, 22, 420, soft, regular, a, Paint.Align.LEFT);
        endX = bx + ew + 18 + sw + 26;
        p.setColor(Floating.alpha(ink, 0.12f * a)); r.set(endX, y - 22, endX + xw, y + 22); c.drawRoundRect(r, 22, 22, p);
        text(c, end, endX + xw / 2, y + 8, 22, xw, ink, medium, a, Paint.Align.CENTER);
        if (t.note.length() > 0) text(c, t.note, cx, y + 50, 16, 700, soft, regular, 0.8f * a, Paint.Align.CENTER);
        c.restore();
        c.restore();
        if (in < 1) postInvalidateOnAnimation();
    }

    /** 1 barra, 2 micrófono, 3 la guía, 4 terminar; 0: el toque es del mapa. */
    private int hit(float x, float y) {
        float cx = getWidth() / u / 2;
        if (warnIn > 0.35f && y < 146) return 0;
        if (turn == null && offer != null && y >= 86 && y < 170 && Math.abs(x - cx) < BAR_W / 2 + 6) return x > goX ? 5 : x > xX ? 6 : 5;
        if (turn == null) return y < 86 && Math.abs(x - cx) < BAR_W / 2 + 10 ? x > cx + BAR_W / 2 - 66 ? 2 : 1 : 0;
        if (y < 146 && Math.abs(x - cx) < 320) return 3;
        if (Math.abs(y - BOTTOM_Y - BOTTOM_H / 2) < 38 && Math.abs(x - cx) < 330) return x >= endX - 12 ? 4 : 3;
        return 0;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int z = hit(e.getX() / u, e.getY() / u);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { down = z; return z != 0; }
        if (e.getActionMasked() == MotionEvent.ACTION_UP && z == down) {
            performClick();
            if (z == 1) host.search(); else if (z == 2) host.voice(); else if (z == 3) host.menu(); else if (z == 4) host.end(); else if (z == 5) host.go(); else if (z == 6) host.dismiss();
        }
        return true;
    }

    /** El micrófono, dibujado (no viene en los íconos de StradaOS). */
    static Bitmap micIcon() {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b); c.scale(4, 4);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(8.7f, 2.5f, 15.3f, 14.5f), 3.3f, 3.3f, q);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(2); q.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(5.5f, 5, 18.5f, 18), 10, 160, false, q); c.drawLine(12, 18, 12, 21.5f, q);
        return b;
    }

    static Bitmap glassIcon() {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b); c.scale(4, 4);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(0xFFFFFFFF); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(2.2f); q.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(10.5f, 10.5f, 6.3f, q); c.drawLine(15.3f, 15.3f, 20.5f, 20.5f, q);
        return b;
    }
}
