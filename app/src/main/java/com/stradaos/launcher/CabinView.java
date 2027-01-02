package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * El aviso con la cabina del carro: una sola ventana para el clima ({@link ClimaFace}) y el volumen ({@link VolumeFace}). La cabina y el
 * aire ({@link Air}) se quedan; lo de encima pasa de uno al otro con un fundido. Muestra lo último que se movió.
 *
 * <p>El fondo es opaco y llena la vista, porque a veces hay que tapar con ella el aviso de volumen de fábrica. Como esa ventana es otra
 * (ver {@link VolumeGuard}), {@link #take} le pasa lo que mostraba la del inicio, para que siga donde iba.</p>
 */
final class CabinView extends View {
    interface Host { void gone(CabinView v); }

    /** El que está en el inicio, si hay uno. */
    static CabinView home;

    /** Lo que tarda en pasar del clima al volumen o al revés (StradaOS Prueba lo alarga para las capturas). */
    static long swap = 420;
    private static final long IN = 320, OUT = 240, GLIDE = 260;
    private static final float W = ClimaFace.W, H = ClimaFace.H;

    private final Host host;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Air wind = new Air();
    private ClimaFace clima = new ClimaFace(wind);
    private VolumeFace volume = new VolumeFace(wind);
    private Mtc.Car car;
    private Shader fill;
    private int fillH;
    private float round;

    private boolean sound, shown, closed, left;
    /** 0 el clima, 1 el volumen. */
    private float face;
    private float aScene, out, busy;
    private long bornAt, newsAt, last, asked;
    /** El aviso de fábrica sigue abajo: no irse antes que él. */
    private boolean hold;
    /** Tapando: sale de una vez, sin aparecer de a poco, para que no se vea lo de abajo. */
    private final boolean cover;
    private CabinView before;
    private float fromX, fromY, fromU = 1;

    CabinView(Context c, float unitPx, Wheel wheel, boolean cover, Host h) {
        super(c);
        u = unitPx; host = h; this.cover = cover; round = 40 * u;
        s.setStyle(Paint.Style.STROKE);
        ClimaFace.prepareAny(c, u, wheel);
        setOnClickListener(new OnClickListener() { public void onClick(View v) { if (!hold) { newsAt = Math.min(newsAt, SystemClock.uptimeMillis() - stay()); invalidate(); } } });
    }

    static int widthPx(float u) { return Math.round(W * u); }
    static int heightPx(float u) { return Math.round(H * u); }
    /** El tamaño del aviso en esta pantalla. */
    static float unit(int w, int h) { return Math.min(Math.min(w / 1024f, h / 600f), Math.min(w * 0.94f / W, h * 0.80f / H)); }

    private long stay() { return sound ? VolumeFace.stay : ClimaFace.stay; }
    boolean sound() { return sound; }

    void show(Mtc.Car c) { car = c; clima.show(c); news(false, clima.says()); }
    void show(VolumeLevel l) { volume.show(l); news(true, volume.says()); }

    private void news(boolean vol, String says) {
        long now = SystemClock.uptimeMillis();
        sound = vol;
        if (!shown) { shown = true; face = vol ? 1 : 0; aScene = ready() ? 1 : 0; }
        if (bornAt == 0) bornAt = now;
        newsAt = now; closed = false;
        setContentDescription(says);
        invalidate();
    }

    /** Sigue desde donde iba v, que queda quieto debajo hasta que este se vea. x, y: el centro de este en la pantalla. */
    void take(CabinView v, int x, int y) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        fromX = at[0] + v.getWidth() / 2f - x; fromY = at[1] + v.getHeight() / 2f - y; fromU = v.u / u;
        wind = v.wind; clima = v.clima; volume = v.volume; car = v.car;
        sound = v.sound; face = v.face; aScene = v.aScene; shown = v.shown; last = v.last;
        bornAt = SystemClock.uptimeMillis() - IN;
        before = v;
        v.leave(1500);
    }

    /** Ya lo lleva otro: no se mueve más y se quita en un momento. */
    private void leave(long ms) {
        left = true;
        postDelayed(new Runnable() { public void run() { host.gone(CabinView.this); } }, ms);
    }

    void hold(boolean h) {
        if (hold && !h) newsAt = Math.max(newsAt, SystemClock.uptimeMillis() - stay() + 150);      // lo de abajo todavía se está yendo
        hold = h;
        invalidate();
    }

    /** Esquinas, en píxeles. */
    void round(float px) { if (px != round) { round = px; invalidate(); } }

    private static boolean ready() { return ClimaFace.back != null && ClimaFace.front != null && Air.jets != null; }
    private static float soft(float q) { q = Math.max(0, Math.min(1, q)); return q * q * (3 - 2 * q); }
    private static float mix(float a, float b, float q) { return a + (b - a) * q; }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = left ? 0 : last == 0 ? 16 : Math.min(100, now - last);
        last = now;
        boolean go = !hold && !left && now - newsAt >= stay();
        out = Math.max(0, Math.min(1, out + (go ? dt : -dt) / OUT));
        if (out >= 1) {
            if (!closed) { closed = true; post(new Runnable() { public void run() { if (closed) host.gone(CabinView.this); } }); }
            return;
        }
        if (before != null) { before.leave(80); before = null; }
        float in = cover ? 1 : Math.min(1, (now - bornAt) / (float) IN), x = in - 1, ease = 1 + 2.2f * x * x * x + 1.2f * x * x;      // entra pasándose un poquito
        setAlpha(Math.max(0.02f, Math.min(1, in * 1.6f) * (1 - out)));          // en 0 Android deja de dibujarla y no volvería a salir

        face = Math.max(0, Math.min(1, face + (sound ? dt : -dt) / swap));
        boolean change = face > 0 && face < 1;
        float v = soft(face), fc = soft(1 - face / 0.62f), fv = soft((face - 0.38f) / 0.62f);      // casi se ha ido uno cuando llega el otro: los números van en el mismo sitio
        aScene = ClimaFace.to(aScene, ready() ? 1 : 0, dt, 140);
        Mtc.Car live = Mtc.live;
        if (live == null) live = sound ? null : car;
        if (live != null && live.clima < 0) live = null;
        wind.step(live, dt);
        clima.step(dt, now); volume.step(dt, live);
        int cl = ClimaFace.mix(clima.cl, ClimaFace.tint(wind.left), v), cr = ClimaFace.mix(clima.cr, ClimaFace.tint(wind.right), v);
        float warm = mix(clima.aOn, Math.max(0, volume.aClima) * Math.min(1, wind.fan * 4), v);

        float w = getWidth(), h = getHeight();
        c.save();
        float z = cover ? 1 : 0.94f + 0.06f * ease - 0.03f * out;
        if (!cover) c.translate(0, ((1 - ease) * 46 + out * 14) * u);
        c.scale(z, z, w / 2, h / 2);
        if (fill == null || fillH != getHeight()) { fillH = getHeight(); fill = ClimaFace.grad(0, 0, 0, h, 0xFF1B1F26, 0xFF13161B, 0xFF0F1114); }
        r.set(u, u, w - u, h - u);
        if (cover) r.set(0, 0, w, h);
        p.setColor(0xFF000000); p.setShader(fill); c.drawRoundRect(r, round, round, p); p.setShader(null);
        r.set(u, u, w - u, h - u);
        s.setStrokeWidth(1.5f * u); s.setColor(0x26FFFFFF); c.drawRoundRect(r, round, round, s);

        float g = 1 - soft((now - bornAt + IN * (fromU == 1 && fromX == 0 && fromY == 0 ? 1 : 0) - IN) / (float) GLIDE), k = u * mix(1, fromU, g);
        c.translate(w / 2 + fromX * g, h / 2 + fromY * g);
        c.scale(k, k);
        c.translate(-W / 2, -H / 2);
        blob(c, 400, 210, 330, 210, cl, 0.13f * warm);
        blob(c, 840, 210, 330, 210, cr, 0.13f * warm);
        layer(c, ClimaFace.back, mix(0.5f + 0.5f * clima.aOn, 1, v));
        wind.blow(c, p, s, aScene * (1 + 0.45f * clima.gust() * (1 - v)));
        volume.fade(fv);
        if (fv > 0.01f) volume.waves(c, aScene);
        layer(c, ClimaFace.front, mix(0.55f + 0.45f * clima.aOn, 1, v));      // la pantalla y el volante van delante del aire
        if (warm * aScene > 0.02f) {        // la pantalla refleja el color de cada lado
            c.save(); c.clipRect(543, 175, 697, 267);
            blob(c, 566, 262, 92, 74, cl, 0.55f * warm * aScene); blob(c, 674, 262, 92, 74, cr, 0.55f * warm * aScene);
            c.restore();
        }
        if (fc > 0.01f) clima.draw(c, fc, now);
        if (fv > 0.01f) volume.draw(c, aScene, live, now);
        c.restore();
        if (left) return;

        // como mucho la mitad del tiempo dibujando, igual que FlowView; más seguido solo mientras cambia de uno a otro
        long late = asked == 0 ? 0 : Math.max(0, now - asked);
        busy = busy * 0.8f + Math.max(late, SystemClock.uptimeMillis() - now) * 0.2f;
        long wait = Math.round(Math.min(250, (change || in < 1 || out > 0 ? 16 : 26) + 2 * busy));
        asked = SystemClock.uptimeMillis() + wait;
        postInvalidateDelayed(wait);
    }

    private void layer(Canvas c, Bitmap b, float a) {
        if (b == null) return;
        p.setColor(0xFF000000); p.setAlpha(Math.round(255 * a * aScene));
        r.set(0, 0, W, H); c.drawBitmap(b, null, r, p); p.setAlpha(255);
    }

    private void blob(Canvas c, float x, float y, float rx, float ry, int color, float a) {
        Bitmap b = ClimaFace.blob;
        if (a < 0.01f || b == null) return;
        p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        p.setAlpha(Math.round(255 * Math.min(1, a)));
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.drawBitmap(b, null, r, p);
        p.setColorFilter(null); p.setAlpha(255);
    }
}
