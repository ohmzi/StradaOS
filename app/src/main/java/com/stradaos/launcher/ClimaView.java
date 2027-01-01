package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Aviso animado del clima del carro: sale unos segundos cuando se mueve la temperatura, el ventilador, el A/C o la salida
 * del aire (ver {@link Mtc.Car}). Solo muestra: no manda nada al carro.
 *
 * <p>Se ve como desde los asientos, en tres capas: atrás el vidrio y el tablero con su rejilla larga; en el medio el aire,
 * azul o naranja según la temperatura de cada lado; adelante la pantalla y el volante ({@link Wheel}), que lo tapan. Las
 * dos capas fijas se dibujan una sola vez en otro hilo y el aire ya viene hecho en assets/clima (clima-air/bake.py), así
 * que en cada cuadro solo se pintan mapas de bits. Lo que se acaba de cambiar da un pequeño latido.</p>
 */
final class ClimaView extends View {
    interface Host { void gone(); }

    /** Cuánto se queda sin cambios (StradaOS Prueba la alarga para las capturas). */
    static long stay = 3500;
    private static final long IN = 320, OUT = 240, PULSE = 420;
    static final float W = 1240, H = 430, CX = 620;
    static final int COLD = 0xFF2F8FFF, MILD = 0xFFDCE8F8, PEACH = 0xFFFFE3C8, HOT = 0xFFFF8F3F, GREEN = 0xFF35E08F, INK = 0xFFF4F6FA, SOFT = 0xFF8D96A5, OFF = 0xFF525A67;
    private static final int TEMP = 0, FAN = 1, AIR = 2, AC = 3, RECIRC = 4, AUTO = 5;

    private final Host host;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path seg = new Path();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private boolean seen, on, ac, recirc, auto, up, mid, down;
    private int fan, left = -1, right = -1;
    private long bornAt, newsAt, last;
    private final long[] hit = new long[6];
    private float spin, air, turn, aOn, aFan, aAc, aRecirc, aAuto, aUp, aMid, aDown, aScene, aBlock, aSpin, breath, wave;
    private final Dial dl = new Dial(), dr = new Dial();

    /** Un lado: el número que se ve, el que se va y la aguja. */
    private static final class Dial { int now = -2, old = -2; long at; int dir = 1; float warm = Float.NaN; }

    private final Path blade = new Path(), slot = new Path();
    /** Lo ya dibujado, que se guarda entre un aviso y otro. */
    static volatile Bitmap back, front, blob;
    private static volatile Jet[] jets;
    private static float madeFor;
    private static Wheel madeWith;

    ClimaView(Context c, float unitPx, Wheel wheel, Host h) {
        super(c);
        u = unitPx; host = h;
        s.setStyle(Paint.Style.STROKE); s.setStrokeJoin(Paint.Join.ROUND); s.setStrokeCap(Paint.Cap.ROUND);
        prepare(c, u, wheel);
        for (int i = 0; i <= 12; i++) { float x = lerp(CX + 92, CX + 372, i / 12f), y = bow(x, 210, 193); if (i == 0) slot.moveTo(x, y); else slot.lineTo(x, y); }
        blade.moveTo(-5, -10);
        blade.cubicTo(-22, -20, -28, -46, -12, -60);
        blade.cubicTo(-2, -68, 14, -62, 13, -48);
        blade.cubicTo(12, -34, 3, -24, 6, -10);
        blade.close();
        setOnClickListener(new OnClickListener() { public void onClick(View v) { newsAt = Math.min(newsAt, SystemClock.uptimeMillis() - stay); } });
    }

    static int widthPx(float u) { return Math.round(W * u); }
    static int heightPx(float u) { return Math.round(H * u); }

    /** Algo cambió: muestra lo nuevo y vuelve a contar el tiempo. */
    void show(Mtc.Car c) {
        long now = SystemClock.uptimeMillis();
        boolean o = c.clima == 1;
        if (seen) {
            if (o && (c.tempL != left || c.tempR != right)) hit[TEMP] = now;
            if (o && c.fan != fan) hit[FAN] = now;
            if (o && (c.up != up || c.mid != mid || c.down != down)) hit[AIR] = now;
            if (o && c.ac != ac) hit[AC] = now;
            if (o && c.recirc != recirc) hit[RECIRC] = now;
            if (o && c.auto != auto) hit[AUTO] = now;
        }
        on = o; ac = on && c.ac; recirc = on && c.recirc; auto = on && c.auto;
        up = on && c.up; mid = on && c.mid; down = on && c.down;
        fan = on ? c.fan : 0;
        if (on) { left = c.tempL; right = c.tempR; dial(dl, left, now); dial(dr, right, now); }
        if (!seen) {        // lo que ya estaba encendido sale así desde el principio
            aOn = on ? 1 : 0; aFan = fan / 7f; aAc = ac ? 1 : 0; aRecirc = recirc ? 1 : 0; aBlock = on && !recirc ? 1 : 0; aAuto = auto ? 1 : 0;
            if (back != null && front != null && jets != null) aScene = 1;
            seen = true;
        }
        if (bornAt == 0) bornAt = now;
        newsAt = now;
        setContentDescription(I18n.t(on ? "Climatización" : "Climatización apagada") + (on ? " " + temp(left) : ""));
        invalidate();
    }

    private static void dial(Dial d, int v, long now) {
        if (v == d.now) return;
        d.old = d.now; d.now = v; d.at = now;
        d.dir = warm(v) >= warm(d.old) ? 1 : -1;
    }

    static String temp(int v) { return v == Mtc.Car.HI ? "HI" : v == Mtc.Car.LO ? "LO" : v < 0 ? "—" : v + "°"; }

    /** 60 °F azul, 72 °F neutro, 84 °F naranja. */
    private static float warm(int v) { return v == Mtc.Car.HI ? 1 : v == Mtc.Car.LO ? -1 : v < 0 ? 0 : Math.max(-1, Math.min(1, (v - 72) / 12f)); }

    static int mix(int a, int b, float q) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * q), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * q),
            Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * q));
    }
    static int tint(float w) {          // cerca del centro ya se nota si es frío o calor
        float q = (float) Math.pow(Math.min(1, Math.abs(w)), 0.7);
        return w < 0 ? mix(MILD, COLD, q) : mix(mix(MILD, PEACH, Math.min(1, w * 8)), HOT, q);
    }
    static int alpha(int c, float a) { return (c & 0x00FFFFFF) | Math.round(Math.max(0, Math.min(1, a)) * 255) << 24; }
    static float to(float v, float goal, float dt, float ms) { return v + (goal - v) * (1 - (float) Math.exp(-dt / ms)); }
    private static float lerp(float a, float b, float q) { return a + (b - a) * q; }

    /** 0 → 1 → 0 poco después de cambiar esa parte. */
    private float pulse(int i, long now) {
        float q = hit[i] == 0 ? 1 : (now - hit[i]) / (float) PULSE;
        return q >= 1 ? 0 : (float) Math.sin(Math.PI * Math.sqrt(q));
    }

    // ───────────────────────── la cabina (una sola vez) ─────────────────────────

    /** La cabina para {@link VolumeView}, que la dibuja del tamaño que ya esté hecha. */
    static synchronized void prepareAny(Context ctx, float u, Wheel wheel) { prepare(ctx, madeFor > 0 ? madeFor : u, wheel); }

    /** Deja todo listo en otro hilo. Se puede llamar desde antes, para que el primer aviso salga completo. */
    static synchronized void prepare(Context ctx, final float u, final Wheel wheel) {
        if (u <= 0 || madeFor == u && madeWith == wheel) return;
        final boolean first = madeFor == 0;
        final android.content.res.AssetManager as = ctx.getApplicationContext().getAssets();
        madeFor = u; madeWith = wheel;
        Thread th = new Thread("clima") { public void run() {
            try {
                if (first) {
                    Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
                    Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
                    q.setShader(new RadialGradient(64, 64, 64, new int[]{0xFFFFFFFF, 0x80FFFFFF, 0x26FFFFFF, 0x00FFFFFF}, new float[]{0, 0.3f, 0.65f, 1}, Shader.TileMode.CLAMP));
                    new Canvas(b).drawCircle(64, 64, 64, q);
                    blob = b;
                    jets = new Jet[]{new Jet(as, 0, 60, 360, -128), new Jet(as, 1, 92, 372, 142), new Jet(as, 2, 120, 330, 92)};
                }
                Bitmap k = Bitmap.createBitmap(Math.max(1, widthPx(u)), Math.max(1, heightPx(u)), Bitmap.Config.ARGB_8888), f = k.copy(Bitmap.Config.ARGB_8888, true);
                Canvas c = new Canvas(k);
                c.scale(u, u);
                paintBack(c);
                back = k;
                c = new Canvas(f);
                c.scale(u, u);
                paintScreen(c);
                c.translate(WHEEL_X, WHEEL_Y);
                synchronized (wheel) { wheel.paint(c); }
                front = f;
            } catch (Throwable e) { Guard.log("Clima: " + e); }
        }};
        th.setPriority(Thread.NORM_PRIORITY - 1);
        th.start();
    }

    private static final float WHEEL_X = 388, WHEEL_Y = 262;
    private static final int FRAMES = 24, COLS = 6;

    /**
     * Un chorro del lado derecho (el izquierdo es su espejo), en un ciclo sin saltos: el cuerpo, borroso, y los hilos con sus
     * crestas de luz. Son láminas de solo transparencia, que se pintan del color que toque. Las medidas son las de bake.py.
     */
    private static final class Jet {
        final RectF box = new RectF();
        final Bitmap body, thread;
        final float base, x0, x1, reach;

        /** n: 0 el borde de arriba del tablero (hacia el vidrio), 1 la rejilla (cara), 2 debajo (pies). */
        Jet(android.content.res.AssetManager as, int n, float x0, float x1, float reach) throws java.io.IOException {
            this.x0 = CX + x0; this.x1 = CX + x1; this.reach = reach;
            float mid = (this.x0 + this.x1) / 2;
            base = n == 0 ? bow(mid, 182, 158) : n == 1 ? bow(mid, 210, 193) : 250;
            box.set(CX - 20, Math.min(base, base + reach) - 24, CX + 480, Math.max(base, base + reach) + 24);
            body = sheet(as, "clima/air" + n + "a.webp");
            thread = sheet(as, "clima/air" + n + "b.webp");
        }

        private static Bitmap sheet(android.content.res.AssetManager as, String name) throws java.io.IOException {
            java.io.InputStream in = as.open(name);
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            Bitmap a = b.extractAlpha();        // la cuarta parte de la memoria
            b.recycle();
            return a;
        }

        private final android.graphics.Rect src = new android.graphics.Rect();
        void draw(Canvas c, Bitmap b, int i, Paint p) {
            int w = b.getWidth() / COLS, h = b.getHeight() / (FRAMES / COLS), x = i % COLS * w, y = i / COLS * h;
            src.set(x, y, x + w, y + h);
            c.drawBitmap(b, src, box, p);
        }
    }

    static Shader grad(float x, float y, float x2, float y2, int... c) { return new LinearGradient(x, y, x2, y2, c, null, Shader.TileMode.CLAMP); }

    /** Altura de una línea curva del tablero (más alta en el centro, como se ve desde el asiento). */
    static float bow(float x, float end, float middle) { float q = (x - CX) / 400; return middle + (end - middle) * q * q; }

    private static Path band(float x0, float x1, float end0, float mid0, float end1, float mid1) {
        Path q = new Path();
        q.moveTo(x0, bow(x0, end0, mid0));
        for (float x = x0; x <= x1; x += 10) q.lineTo(x, bow(x, end0, mid0));
        for (float x = x1; x >= x0; x -= 10) q.lineTo(x, bow(x, end1, mid1));
        q.close();
        return q;
    }

    private static void edge(Canvas c, Paint l, float x0, float x1, float end, float mid, int middle, int side, float w) {
        Path q = new Path();
        q.moveTo(x0, bow(x0, end, mid));
        for (float x = x0; x <= x1; x += 10) q.lineTo(x, bow(x, end, mid));
        l.setShader(grad(x0, 0, x1, 0, side, middle, middle, side)); l.setStrokeWidth(w); c.drawPath(q, l); l.setShader(null);
    }

    /** El vidrio, los parantes y el tablero. */
    private static void paintBack(Canvas c) {
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG);
        l.setStyle(Paint.Style.STROKE); l.setStrokeCap(Paint.Cap.ROUND); l.setStrokeJoin(Paint.Join.ROUND);
        Path glass = new Path();
        glass.moveTo(236, 176); glass.cubicTo(268, 120, 304, 70, 342, 34); glass.quadTo(CX, 16, 898, 34); glass.cubicTo(936, 70, 972, 120, 1004, 176); glass.close();
        f.setColor(0xFF000000); f.setShader(grad(0, 24, 0, 176, 0x00C9DBF5, 0x0FC9DBF5, 0x38C9DBF5)); c.drawPath(glass, f); f.setShader(null);
        c.save(); c.clipPath(glass);
        Path shine = new Path(); shine.moveTo(730, 10); shine.lineTo(850, 10); shine.lineTo(690, 190); shine.lineTo(530, 190); shine.close();
        f.setColor(0xFF000000); f.setShader(grad(590, 0, 800, 70, 0x00FFFFFF, 0x0FFFFFFF, 0x00FFFFFF)); f.setMaskFilter(new BlurMaskFilter(14, BlurMaskFilter.Blur.NORMAL)); c.drawPath(shine, f);
        f.setMaskFilter(null); f.setShader(null);
        c.restore();
        for (int d = -1; d <= 1; d += 2) {
            Path a = new Path(); a.moveTo(CX + 392 * d, 182); a.cubicTo(CX + 356 * d, 122, CX + 318 * d, 70, CX + 276 * d, 32);
            l.setColor(0xFF000000); l.setShader(grad(0, 30, 0, 182, 0x00343B46, 0xE6343B46, 0xFF424A57)); l.setStrokeWidth(11); c.drawPath(a, l);
            l.setColor(0xFF000000); l.setShader(grad(0, 30, 0, 182, 0x00FFFFFF, 0x66FFFFFF)); l.setStrokeWidth(1.4f); c.save(); c.translate(-5 * d, 0); c.drawPath(a, l); c.restore();
            l.setShader(null);
        }

        // tablero: almohadilla, rejilla de lado a lado, moldura de metal y la parte de abajo que se pierde en lo oscuro
        f.setColor(0x8C000000); f.setMaskFilter(new BlurMaskFilter(18, BlurMaskFilter.Blur.NORMAL)); c.drawPath(band(222, 1018, 196, 172, 270, 256), f); f.setMaskFilter(null);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, 222, 0, 318, 0xFF252B34, 0x00252B34, Shader.TileMode.CLAMP)); c.drawPath(band(222, 1018, 226, 211, 318, 312), f);
        f.setColor(0xFF000000); f.setShader(grad(0, 158, 0, 208, 0xFF525C6B, 0xFF333A45, 0xFF22272F)); c.drawPath(band(218, 1022, 182, 158, 206, 188), f);
        f.setShader(null); f.setColor(0xFF06070A); c.drawPath(band(218, 1022, 206, 188, 213, 196), f);
        f.setColor(0xFF000000); f.setShader(grad(222, 0, 1018, 0, 0xFF3A424E, 0xFF8A95A5, 0xFF566070, 0xFF8A95A5, 0xFF3A424E)); c.drawPath(band(218, 1022, 213, 196, 219, 203), f);
        f.setColor(0xFF000000); f.setShader(grad(0, 200, 0, 236, 0xFF3A424E, 0xFF272D36)); c.drawPath(band(218, 1022, 219, 203, 232, 217), f); f.setShader(null);
        edge(c, l, 218, 1022, 182, 158, 0xCCFFFFFF, 0x1AFFFFFF, 1.7f);
        edge(c, l, 218, 1022, 213, 196, 0x99FFFFFF, 0x14FFFFFF, 1);
        edge(c, l, 218, 1022, 232, 217, 0x59000000, 0x26000000, 2);

        // los lados se pierden en el fondo
        Paint m = new Paint();
        m.setXfermode(new android.graphics.PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        m.setShader(new LinearGradient(212, 0, 1028, 0, new int[]{0x00000000, 0xFF000000, 0xFF000000, 0x00000000}, new float[]{0, 0.15f, 0.85f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, m);
    }

    /** La pantalla del centro, flotando delante de la rejilla. */
    private static void paintScreen(Canvas c) {
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG);
        l.setStyle(Paint.Style.STROKE); l.setStrokeCap(Paint.Cap.ROUND);
        RectF q = new RectF(538, 170, 702, 272);
        f.setColor(0xA6000000); f.setMaskFilter(new BlurMaskFilter(14, BlurMaskFilter.Blur.NORMAL)); c.save(); c.translate(0, 9); c.drawRoundRect(q, 13, 13, f); c.restore(); f.setMaskFilter(null);
        f.setColor(0xFF0A0C10); c.drawRoundRect(q, 13, 13, f);
        q.inset(4.5f, 4.5f); f.setColor(0xFF000000); f.setShader(grad(538, 170, 702, 272, 0xFF2B3340, 0xFF161B23, 0xFF1D242F)); c.drawRoundRect(q, 9, 9, f); f.setShader(null);
        l.setColor(0x4DFFFFFF); l.setStrokeWidth(3.2f); c.drawLine(604, 257, 636, 257, l);
        q.set(538, 170, 702, 272);
        l.setStrokeWidth(1.4f); l.setColor(0xFF000000); l.setShader(grad(0, 170, 0, 272, 0xB3FFFFFF, 0x26FFFFFF)); c.drawRoundRect(q, 13, 13, l); l.setShader(null);
    }

    // ───────────────────────── cada cuadro ─────────────────────────

    private long asked;
    private float busy;

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(100, now - last);
        last = now;
        float in = Math.min(1, (now - bornAt) / (float) IN), out = Math.max(0, now - newsAt - stay) / (float) OUT;
        if (out >= 1) { post(new Runnable() { public void run() { if (SystemClock.uptimeMillis() - newsAt >= stay) host.gone(); else invalidate(); } }); return; }
        float x = in - 1, ease = 1 + 2.2f * x * x * x + 1.2f * x * x;           // entra pasándose un poquito
        setAlpha(Math.max(0.02f, Math.min(1, in * 1.6f) * (1 - out)));          // en 0 Android deja de dibujarla y no volvería a salir

        aOn = to(aOn, on ? 1 : 0, dt, 200);
        aFan = to(aFan, fan / 7f, dt, 380);
        breath = 0.5f + 0.5f * (float) Math.sin(now % 2400 / 2400.0 * Math.PI * 2);
        aBlock = to(aBlock, on && !recirc ? 1 : 0, dt, 170);
        aAc = to(aAc, ac ? 1 : 0, dt, 150); aRecirc = to(aRecirc, recirc ? 1 : 0, dt, 150); aAuto = to(aAuto, auto ? 1 : 0, dt, 150);
        boolean blow = fan > 0;
        aUp = to(aUp, up && blow ? 1 : 0, dt, 220); aMid = to(aMid, mid && blow ? 1 : 0, dt, 220); aDown = to(aDown, down && blow ? 1 : 0, dt, 220);
        dl.warm = Float.isNaN(dl.warm) ? warm(left) : to(dl.warm, warm(left), dt, 160);
        dr.warm = Float.isNaN(dr.warm) ? warm(right) : to(dr.warm, warm(right), dt, 160);
        aSpin = to(aSpin, fan == 0 ? 0 : 0.10f + 0.80f * fan / 7f, dt, fan / 7f > aFan ? 700 : 1100);    // con inercia: arranca y frena de a poco
        spin = (spin + dt * aSpin) % 360;                                       // grados por milisegundo
        air = (air + dt * (0.00040f + 0.00065f * aFan)) % 1;
        wave = (wave + dt * (0.002f + 0.006f * aFan)) % (float) (Math.PI * 2);
        if (recirc) turn = (turn + dt * 0.16f) % 360;
        int cl = tint(dl.warm), cr = tint(dr.warm);

        c.save();
        c.scale(u, u);
        float z = 0.94f + 0.06f * ease - 0.03f * out;
        c.translate(W / 2, H / 2 + (1 - ease) * 46 + out * 14); c.scale(z, z); c.translate(-W / 2, -H / 2);

        panel(c);
        r.set(0, 0, W, H);
        boolean ready = back != null && front != null && jets != null;       // la cabina sale entera o no sale
        aScene = to(aScene, ready ? 1 : 0, dt, 140);
        blob(c, 400, 210, 330, 210, cl, 0.13f * aOn);
        blob(c, 840, 210, 330, 210, cr, 0.13f * aOn);
        p.setAlpha(Math.round(255 * (0.5f + 0.5f * aOn) * aScene)); r.set(0, 0, W, H); if (ready) c.drawBitmap(back, null, r, p); p.setAlpha(255);
        float force = aScene * (0.50f + 0.50f * aFan) * (1 + 0.45f * pulse(AIR, now));
        Jet[] k = jets;
        if (ready) for (int d = 0; d < 2; d++) {        // el conductor va a la izquierda: el mismo dibujo en espejo
            c.save();
            if (d == 0) c.scale(-1, 1, CX, 0);
            int hue = d == 0 ? cl : cr;
            jet(c, k[0], hue, aUp * force * 0.75f, d);
            jet(c, k[2], hue, aDown * force, d);
            jet(c, k[1], hue, aMid * force, d);
            if (aMid > 0.02f) {                             // la rejilla se enciende
                s.setColor(alpha(mix(hue, 0xFFFFFFFF, 0.55f), Math.min(1, aMid * force))); s.setStrokeWidth(3);
                c.drawPath(slot, s);
            }
            c.restore();
        }
        // la pantalla y el volante van delante del aire
        p.setAlpha(Math.round(255 * (0.55f + 0.45f * aOn) * aScene)); r.set(0, 0, W, H); if (ready) c.drawBitmap(front, null, r, p); p.setAlpha(255);
        if (ready && aOn > 0.02f) {          // la pantalla refleja el color de cada lado
            c.save(); c.clipRect(543, 175, 697, 267);
            blob(c, 566, 262, 92, 74, cl, 0.55f * aOn * aScene); blob(c, 674, 262, 92, 74, cr, 0.55f * aOn * aScene);
            c.restore();
        }
        side(c, dl, 122, "Conductor", cl, now);
        side(c, dr, W - 122, "Pasajero", cr, now);
        controls(c, now);
        c.restore();

        // como mucho la mitad del tiempo dibujando, igual que FlowView
        long late = asked == 0 ? 0 : Math.max(0, now - asked);
        busy = busy * 0.8f + Math.max(late, SystemClock.uptimeMillis() - now) * 0.2f;
        long wait = Math.round(Math.min(300, 25 + 2 * busy));
        asked = SystemClock.uptimeMillis() + wait;
        postInvalidateDelayed(wait);
    }

    private Shader fill;

    private void panel(Canvas c) {
        if (fill == null) fill = grad(0, 0, 0, H, 0xFF1B1F26, 0xFF13161B, 0xFF0F1114);
        r.set(1, 1, W - 1, H - 1);
        p.setShader(fill); c.drawRoundRect(r, 40, 40, p); p.setShader(null);
        s.setStrokeWidth(1.5f); s.setColor(0x26FFFFFF); c.drawRoundRect(r, 40, 40, s);
    }

    private void blob(Canvas c, float x, float y, float rx, float ry, int color, float a) {
        if (a < 0.01f || blob == null) return;
        p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        p.setAlpha(Math.round(255 * Math.min(1, a)));
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.drawBitmap(blob, null, r, p);
        p.setColorFilter(null); p.setAlpha(255);
    }

    // ── temperatura de cada lado ──

    private void side(Canvas c, Dial d, float x, String name, int color, long now) {
        float q = Math.min(1, (now - d.at) / 220f), beat = 1 + 0.05f * pulse(TEMP, now), size = 104, y = 212;
        q = 1 - (1 - q) * (1 - q);
        blob(c, x, y - 34, 150, 120, color, 0.20f * aOn);
        c.save();
        c.scale(beat, beat, x, y - 34);
        if (!on) text(c, I18n.t("Apagado"), x, y - 8, 56, SOFT, light, Paint.Align.CENTER, 190);
        else {      // el número viejo se va hacia arriba si sube, hacia abajo si baja
            float hop = 46 * d.dir;
            int ink = mix(color, 0xFFFFFFFF, 0.62f);
            if (d.old >= -1 && q < 1) number(c, temp(d.old), x, y - hop * q, size, alpha(ink, 1 - q), 95);
            number(c, temp(d.now), x, y + (d.old >= -1 ? hop * (1 - q) : 0), size, alpha(ink, d.old >= -1 ? q : 1), 95);
        }
        c.restore();
        text(c, I18n.t(name), x, 256, 21, SOFT, medium, Paint.Align.CENTER, 180);
        // de frío a caliente
        float w = 60;
        for (int i = 0; i < 24; i++) {
            float a = (i + 0.5f) / 24, near = Math.max(0, 1 - Math.abs(a - (d.warm + 1) / 2) * 7) * aOn;
            p.setColor(alpha(mix(OFF, tint(a * 2 - 1), aOn), 0.30f + 0.70f * near));
            r.set(x - w + a * 2 * w - 1.6f, 284 - 3 - 7 * near, x - w + a * 2 * w + 1.6f, 284 + 3 + 7 * near);
            c.drawRoundRect(r, 1.6f, 1.6f, p);
        }
    }

    /** Centrado por los dígitos: el grado queda por fuera. */
    private void number(Canvas c, String v, float x, float y, float size, int color, float rad) {
        t.setTypeface(light); t.setTextSize(size);
        boolean deg = v.endsWith("°");
        String n = deg ? v.substring(0, v.length() - 1) : v;
        float m = t.measureText(n);
        text(c, n, x - m / 2, y, size, color, light, Paint.Align.LEFT, rad * 2);
        if (deg) text(c, "°", x + m / 2, y, size, color, light, Paint.Align.LEFT, rad);
    }

    // ── el aire ──

    /** Un chorro: el cuadro de ahora mezclado con el siguiente. */
    private void jet(Canvas c, Jet k, int color, float a, int side) {
        if (a < 0.02f) return;
        float at = (air + side * 0.37f) % 1 * FRAMES;
        int i = (int) at % FRAMES, j = (i + 1) % FRAMES;
        float q = at - (int) at, len = 0.80f + 0.20f * aFan;
        blob(c, (k.x0 + k.x1) / 2, k.base + k.reach * 0.42f, (k.x1 - k.x0) * 0.62f, Math.abs(k.reach) * 0.80f, color, 0.20f * a);
        c.save();
        c.scale(1, len, 0, k.base);
        a = Math.min(1, a);
        p.setColor(alpha(color, a * (1 - q))); k.draw(c, k.body, i, p);
        p.setColor(alpha(color, a * q)); k.draw(c, k.body, j, p);
        int lit = mix(color, 0xFFFFFFFF, 0.45f);
        p.setColor(alpha(lit, a * (1 - q))); k.draw(c, k.thread, i, p);
        p.setColor(alpha(lit, a * q)); k.draw(c, k.thread, j, p);
        c.restore();
        p.setAlpha(255);
    }

    // ── la fila de abajo: ventilador, por dónde sale el aire, A/C, recirculación y automático ──

    private void controls(Canvas c, long now) {
        float y = 380;
        int hue = tint((dl.warm + dr.warm) / 2);
        // ventilador
        c.save();
        c.translate(296, y);
        float beat = 1 + 0.16f * pulse(FAN, now);
        c.scale(0.40f * beat, 0.40f * beat);
        int ghosts = aFan > 0.15f ? 4 : 1, metal = mix(OFF, INK, Math.min(1, aFan * 5));
        for (int g = ghosts - 1; g >= 0; g--) {
            c.save();
            c.rotate(spin - g * (3 + 7 * aFan));
            p.setColor(alpha(metal, g == 0 ? 1 - 0.2f * aFan : 0.26f - 0.06f * g));
            for (int i = 0; i < 5; i++) { c.drawPath(blade, p); c.rotate(72); }
            c.restore();
        }
        p.setColor(0xFF13161B); c.drawCircle(0, 0, 13, p);
        c.restore();
        // barras que suben con la velocidad; por las encendidas corre una onda suave, más rápida cuanto más sopla
        blob(c, 340 + 77 * aFan, y, 60 + 90 * aFan, 40, hue, 0.26f * Math.min(1, aFan * 4));
        for (int i = 0; i < 7; i++) {
            float q = Math.max(0, Math.min(1, aFan * 7 - i)), tall = 5 + i * 1.7f;
            q = q * q * (3 - 2 * q);
            float h = 3 + q * tall * (1 + 0.16f * (float) Math.sin(wave - i * 0.9f));
            p.setColor(mix(0xFF2E343E, mix(hue, 0xFFFFFFFF, 0.25f), q));
            r.set(341 + i * 22, y - h, 341 + i * 22 + 13, y + h); c.drawRoundRect(r, 6.5f, 6.5f, p);
        }
        s.setStrokeWidth(1.5f); s.setColor(0x24FFFFFF);
        c.drawLine(524, y - 20, 524, y + 20, s); c.drawLine(764, y - 20, 764, y + 20, s);

        for (int k = 0; k < 3; k++) {
            float a = k == 0 ? aUp : k == 1 ? aMid : aDown;
            c.save();
            c.translate(568 + k * 76, y);
            beat = 1 + 0.16f * pulse(AIR, now) * a;
            c.scale(beat, beat);
            blob(c, 0, 0, 46, 46, hue, glow(a));
            outlet(c, k, mix(OFF, INK, a), mix(OFF, hue, a), a);
            c.restore();
        }

        int cold = mix(OFF, mix(COLD, 0xFFFFFFFF, 0.25f), aAc);
        glyph(c, 820, y, pulse(AC, now));
        blob(c, 14, 0, 74, 50, COLD, glow(aAc) * 1.25f);
        c.rotate(aAc * 6 * (breath - 0.5f));
        s.setStrokeWidth(2.8f); s.setColor(cold);
        for (int i = 0; i < 6; i++) { c.drawLine(0, 0, 0, -19, s); c.drawLine(0, -12, -5.5f, -17.5f, s); c.drawLine(0, -12, 5.5f, -17.5f, s); c.rotate(60); }
        c.restore();
        text(c, "A/C", 848, y + 8, 22, cold, medium, Paint.Align.LEFT, 60);

        glyph(c, 928, y, pulse(RECIRC, now));
        s.setStrokeWidth(2.8f); s.setColor(mix(OFF, mix(GREEN, 0xFFFFFFFF, 0.45f), aRecirc));
        c.save();
        blob(c, 0, 0, 50, 50, GREEN, glow(aRecirc));
        c.rotate(turn);
        r.set(-15, -15, 15, 15);
        for (int i = 0; i < 2; i++) {
            c.drawArc(r, -78, 118, false, s);
            c.save(); c.rotate(40); c.translate(15, 0); c.drawLine(0, 1, -7, -5, s); c.drawLine(0, 1, 6, -6, s); c.restore();
            c.rotate(180);
        }
        c.restore();
        if (aBlock > 0.02f) {       // apagada: el aire entra de afuera, y una raya la cruza (con un borde oscuro, para que se lea)
            float n = 21 * aBlock;
            s.setStrokeWidth(8); s.setColor(0xFF13161B); c.drawLine(-21, -21, -21 + 2 * n, -21 + 2 * n, s);
            s.setStrokeWidth(3); s.setColor(mix(OFF, SOFT, 0.7f)); c.drawLine(-21, -21, -21 + 2 * n, -21 + 2 * n, s);
        }
        c.restore();

        glyph(c, 996, y, pulse(AUTO, now));
        blob(c, 0, 0, 70, 46, INK, glow(aAuto) * 0.8f);
        text(c, "AUTO", 0, 8, 22, mix(OFF, INK, aAuto), medium, Paint.Align.CENTER, 80);
        c.restore();
    }

    /** Resplandor de lo que está encendido: respira despacio. */
    private float glow(float a) { return a * (0.20f + 0.26f * breath); }

    private void glyph(Canvas c, float x, float y, float beat) { c.save(); c.translate(x, y); c.scale(1 + 0.16f * beat, 1 + 0.16f * beat); }

    /** 0 vidrio, 1 cara, 2 pies. */
    private void outlet(Canvas c, int kind, int ink, int hue, float a) {
        s.setStrokeWidth(2.8f); s.setColor(ink);
        float nudge = a * 2.5f * (float) Math.sin(air * Math.PI * 4);
        if (kind == 0) {
            seg.rewind(); seg.moveTo(-22, 16); seg.lineTo(-15, -12); seg.quadTo(0, -20, 15, -12); seg.lineTo(22, 16); seg.quadTo(0, 8, -22, 16); seg.close(); c.drawPath(seg, s);
            s.setColor(hue);
            for (int i = -1; i <= 1; i++) { float x = i * 8.5f; c.drawLine(x, 5 - nudge * 0.6f, x, -8 - nudge * 0.6f, s); }
            return;
        }
        // persona sentada, con el aire llegando a la cara o a los pies
        p.setColor(ink); c.drawCircle(9, -14, 5.5f, p);
        seg.rewind(); seg.moveTo(12, -4); seg.lineTo(13, 9); seg.lineTo(-2, 9); seg.lineTo(-6, 20); s.setStrokeWidth(4.5f); c.drawPath(seg, s);
        s.setStrokeWidth(2.8f); s.setColor(hue);
        if (kind == 1) { float x = nudge; c.drawLine(-22 + x, -13, -4 + x, -13, s); c.drawLine(-4 + x, -13, -10 + x, -18.5f, s); c.drawLine(-4 + x, -13, -10 + x, -7.5f, s); }
        else { float y = nudge; c.drawLine(-17, -6 + y, -17, 13 + y, s); c.drawLine(-17, 13 + y, -22.5f, 7 + y, s); c.drawLine(-17, 13 + y, -11.5f, 7 + y, s); }
    }

    private void text(Canvas c, String v, float x, float y, float size, int color, Typeface f, Paint.Align al, float max) {
        t.setTypeface(f); t.setTextSize(size); t.setColor(color); t.setTextAlign(al);
        float m = t.measureText(v);
        if (m > max) t.setTextSize(size * max / m);
        c.drawText(v, x, y, t);
    }
}
