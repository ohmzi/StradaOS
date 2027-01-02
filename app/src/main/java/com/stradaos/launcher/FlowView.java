package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Dibujo del flujo de energía (ver {@link Flow}): el carro visto desde arriba, avanzando hacia la derecha, con la
 * carrocería translúcida y la energía corriendo entre la batería, el motor y las ruedas.
 *
 * <p>La carrocería se dibuja una sola vez en un mapa de bits (con los resplandores suaves, que por hardware no se
 * pueden); en cada cuadro solo se dibuja lo que se mueve. Medidas del carro: 1000 de largo, con y = 0 en el centro.</p>
 */
final class FlowView extends View {
    static final int BLUE = 0xFF4DA3FF, GREEN = 0xFF35E08F, AMBER = 0xFFFF9A4A, GREY = 0xFF6F7886, INK = 0xFFF4F6FA, SOFT = 0xFF98A1B0;
    private static final int BARS = 120;
    private static final long BAR_MS = 1000;
    /** Margen del mapa de bits alrededor del carro, para el resplandor de las luces. */
    private static final float ML = 70, MR = 70, MY = 270;

    // lo que se muestra
    private int state = Flow.UNKNOWN;
    private float mph;
    private String title = "", detail = "", note = "", chartLabel = "";
    private final String[] val = new String[4], unit = new String[4];
    private float eco = -1;

    // animación: cada valor se acerca de a poco a su meta
    private float aSteer, lane;
    private float aBat, aEng, aWheel, aBrake, aGear, glow, roll, road, flow;
    private int cBat = BLUE, cWheel = BLUE, cGlow = GREY;
    private long last;

    // historia de los últimos dos minutos
    private final float[] hEco = new float[BARS];
    private final int[] hState = new int[BARS];
    private int hn;
    private long hAt;
    private float hSum;
    private int hCount;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path seg = new Path();
    private final PathMeasure pm = new PathMeasure();
    private final Path pBat = line(430, 0, 734, 0), pEng = line(866, 0, 806, 0), pUp = wheel(-1), pDown = wheel(1);
    private final Path gear = new Path();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL),
        medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private Bitmap car, blob, beam;
    private Shader bg;
    private float u, w, k, cx, cy;     // unidad, ancho en unidades, escala y centro del carro
    private boolean tall;
    /** La tarjeta del vehículo del inicio: el carro hacia arriba, sobre la vía, con la velocidad; con menos cuadros por segundo. */
    private final boolean mini;
    /** La forma elegida: el SUV es más ancho y corto, con barras en el techo. Mismo largo de dibujo, 1000. */
    private final boolean suv = CarView.suv;
    private final float rearAxle = suv ? 221 : 190;
    private long changedAt;

    FlowView(Context c) { this(c, false); }

    /** Sin fondo ni vía, sobre el mapa del inicio (ver {@link Floating}): lienzo de 680 × 656. */
    private final boolean floating;

    FlowView(Context c, boolean mini) { this(c, mini, false); }

    FlowView(Context c, boolean mini, boolean floating) {
        super(c);
        this.mini = mini;
        this.floating = floating;
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * 2 * i / 9;
            float[] q = {-0.20f, 23, -0.12f, 31, 0.12f, 31, 0.20f, 23};
            for (int j = 0; j < 8; j += 2) {
                float x = (float) (q[j + 1] * Math.cos(a + q[j])), y = (float) (q[j + 1] * Math.sin(a + q[j]));
                if (i == 0 && j == 0) gear.moveTo(x, y); else gear.lineTo(x, y);
            }
        }
        gear.close();
    }

    private static Path line(float x, float y, float x2, float y2) { Path a = new Path(); a.moveTo(x, y); a.lineTo(x2, y2); return a; }

    private static Path wheel(int d) { Path a = new Path(); a.moveTo(770, 34 * d); a.cubicTo(770, 78 * d, 800, 84 * d, 800, 146 * d); return a; }

    // ───────────────────────── lo que llega de fuera ─────────────────────────

    void texts(String note, String chartLabel) { this.note = note; this.chartLabel = chartLabel; }

    void set(int state, String title, String detail, float mph, float eco) {
        boolean ch = state != this.state;
        if (ch) changedAt = SystemClock.uptimeMillis();
        this.state = state; this.title = title; this.detail = detail;
        this.mph = Float.isNaN(mph) ? 0 : mph;
        this.eco = eco;
        long now = SystemClock.uptimeMillis();
        if (hAt == 0) hAt = now;
        if (eco >= 0) { hSum += eco; hCount++; }
        while (now - hAt >= BAR_MS) {
            hAt += BAR_MS;
            System.arraycopy(hEco, 1, hEco, 0, BARS - 1);
            System.arraycopy(hState, 1, hState, 0, BARS - 1);
            hEco[BARS - 1] = hCount > 0 ? hSum / hCount : -1;
            hState[BARS - 1] = state;
            if (hn < BARS) hn++;
            if (now - hAt < BAR_MS) { hSum = 0; hCount = 0; }
        }
        // el dibujo lleva su propio ritmo (ver next); un estado nuevo no espera, y al volver a verse arranca otra vez
        if (last == 0 || !isShown() || ch || now - asked > 1500) { removeCallbacks(frame); invalidate(); }
    }

    private int doors;
    private boolean rev;
    private float low, high, goalLow, goalHigh, steer, bend, aRev;
    private final String batLabel = I18n.t("Batería híbrida");
    private final float[] aDoor = new float[6];

    /** Lo que se ve por fuera: luces (1, 0 o -1 sin datos), altas, reversa, puertas (ver {@link Mtc.Car#doors}), ruedas en grados y curva del camino. */
    void outside(int lights, boolean highBeam, boolean reverse, int doors, float wheels, float curve) {
        float gl = lights == 1 ? 1 : 0, gh = highBeam && lights == 1 ? 1 : 0;        // sin datos: apagadas
        // los ángulos y las curvas reales casi no se verían: los chicos se agrandan
        float w = Math.signum(wheels) * 34 * (float) Math.pow(Math.min(1, Math.abs(wheels) / 32), 0.6), k = Math.signum(curve) * (float) Math.sqrt(Math.min(1, Math.abs(curve) / 0.08f));
        if (gl != goalLow || gh != goalHigh || reverse != rev || doors != this.doors || Math.abs(w - steer) > 1.5f) { changedAt = SystemClock.uptimeMillis(); if (asked - changedAt > 60) { removeCallbacks(frame); invalidate(); } }
        goalLow = gl; goalHigh = gh; rev = reverse; this.doors = doors; steer = w; bendGoal = mph > 1 ? k : 0;
    }

    private float bendGoal;

    private int limit, next, alarm;
    private boolean over;
    private int signKind;
    private String same = "";
    static final int MPH = 0, ROUND = 1, CANADA = 2;
    private float aLimit, aNext, aOver, aAlarm;
    private int sLimit, sNext;

    /** Límite de la vía en la unidad que se ve (0 = no se sabe: sin señal), si se va por encima y el que viene, si es más bajo. */
    /** kind: cómo es la señal de ese país; same: lo mismo en la unidad del velocímetro si es otra («62 mph»), o "". */
    void limit(int now, boolean over, int next, int kind, String same) {
        if (now == limit && over == this.over && next == this.next && (now == 0 || kind == signKind && same.equals(this.same))) return;
        limit = now; this.over = over; this.next = next;
        if (now > 0) { signKind = kind; this.same = same; }
        if (now > 0) sLimit = now;
        if (next > 0) sNext = next;
        changedAt = SystemClock.uptimeMillis(); removeCallbacks(frame); invalidate();
    }

    /** Puerta abierta andando: 0, 1 (ámbar) o 2 (rojo). */
    void alarm(int level) { if (level != alarm) { alarm = level; changedAt = SystemClock.uptimeMillis(); removeCallbacks(frame); invalidate(); } }

    /** La señal, de 60 × 74: como las de Estados Unidos, o redonda si se mide en km/h. */
    private void sign(Canvas c, float x, float y, float k, int n, float a, float hot) {
        if (a < 0.02f) return;
        c.save(); c.translate(x, y); c.scale(k, k);
        if (hot > 0.02f) blob(c, 30, 37, 74, 82, 0xFFFF4838, 0.62f * hot * a);
        String v = String.valueOf(n);
        if (signKind == ROUND) {
            p.setColor(Floating.alpha(0xFFF7F8FA, a)); c.drawCircle(30, 37, 30, p); s.setStrokeWidth(6); s.setColor(Floating.alpha(0xFFD92B2B, a)); c.drawCircle(30, 37, 27, s);
            text(c, v, 30, 48, v.length() > 2 ? 25 : 31, Floating.alpha(mix(0xFF161A21, 0xFFD62416, hot), a), medium, Paint.Align.CENTER, 44);
        } else {
            p.setColor(Floating.alpha(0xFFF7F8FA, a)); r.set(0, 0, 60, 74); c.drawRoundRect(r, 9, 9, p);
            s.setStrokeWidth(2); s.setColor(Floating.alpha(mix(0xFF161A21, 0xFFFF4838, hot), a)); r.set(3.5f, 3.5f, 56.5f, 70.5f); c.drawRoundRect(r, 6.5f, 6.5f, s);
            int dark = Floating.alpha(0xFF161A21, a);
            boolean ca = signKind == CANADA;
            if (ca) { text(c, "MAXIMUM", 30, 18, 10, dark, medium, Paint.Align.CENTER, 50); text(c, "km/h", 30, 66, 13, dark, medium, Paint.Align.CENTER, 50); }
            else { text(c, "SPEED", 30, 18, 11, dark, medium, Paint.Align.CENTER, 50); text(c, "LIMIT", 30, 30, 11, dark, medium, Paint.Align.CENTER, 50); }
            text(c, v, 30, ca ? 49 : 62, ca && v.length() > 2 ? 30 : 34, Floating.alpha(mix(0xFF161A21, 0xFFD62416, hot), a), medium, Paint.Align.CENTER, 50);
        }
        c.restore();
    }

    /** ¿Ya hay algo de consumo que mostrar en la gráfica? */
    boolean charted() { for (float e : hEco) if (e > 0) return true; return false; }

    private boolean hybrid;
    /** ¿Tiene batería y motor eléctrico? Sin ellos: el motor de gasolina, la caja de cambios y las ruedas. */
    void hybrid(boolean yes) { if (yes != hybrid) { hybrid = yes; if (!yes) { soc = aSoc = -1; aBat = 0; } invalidate(); } }

    private float soc = -1, aSoc = -1;

    /** Carga real de la batería híbrida, 0 a 100 (escáner OBD); -1 = no se conoce, y entonces no se da a entender ninguna. */
    void level(float pct) { soc = pct < 0 ? -1 : Math.min(100, pct); }

    void number(int i, String v, String u) { val[i] = v; unit[i] = u; }

    private final String[] temp = new String[2], tempName = new String[2];
    private final int[] tempLevel = new int[2];

    /** Temperatura del motor (0 refrigerante, 1 aceite): null = no llega y no ocupa lugar; level: {@link Obd#OK}, WARN o CRIT. */
    void temp(int i, String v, String name, int level) { temp[i] = v; tempName[i] = name; tempLevel[i] = level; }

    /** Las que haya, una al lado de la otra desde x (o hacia la izquierda si al es RIGHT), cada una de ancho cw. */
    private void temps(Canvas c, float x, float y, float cw, Paint.Align al) {
        boolean right = al == Paint.Align.RIGHT;
        for (int j = 0; j < 2; j++) {
            int i = right ? 1 - j : j;
            if (temp[i] == null) continue;
            text(c, temp[i], x, y, 46, tempLevel[i] == Obd.CRIT ? 0xFFFF4838 : tempLevel[i] == Obd.WARN ? AMBER : INK, light, al, cw - 16);
            text(c, tempName[i], x, y + 27, 19, SOFT, regular, al, cw - 16);
            x += right ? -cw : cw;
        }
    }

    /** Nombre de la vista del computador de viaje que se está mostrando (se cambia tocando los números). */
    void group(String name, int i, int n) { groupName = name; groupAt = i; groupN = n; }

    private String groupName = "";
    private int groupAt, groupN;
    private final RectF hit = new RectF();

    /** ¿Ese punto (en píxeles) cae en los números del viaje? */
    boolean onNumbers(float x, float y) { return hit.contains(x / u, y / u); }

    private void dots(Canvas c, float x, float y, int sign) {
        for (int i = 0; i < groupN; i++) {
            int j = sign < 0 ? groupN - 1 - i : i;
            p.setColor(j == groupAt ? 0xFFF4F6FA : 0x40FFFFFF);
            c.drawCircle(x + sign * i * 14, y, j == groupAt ? 4 : 3, p);
        }
    }

    // ───────────────────────── medidas ─────────────────────────

    @Override protected void onSizeChanged(int W, int H, int ow, int oh) {
        if (W <= 0 || H <= 0) return;
        if (mini) {
            if (floating) {
                u = W / 680f; w = 680; k = 0.452f; cx = 372; cy = 396;
                freeBitmaps();
                return;
            }
            u = W / 300f; w = 300;
            float hh = H / u;
            k = Math.max(150, Math.min(214, hh * 0.55f)) / 1000;
            cx = 150; cy = hh - 500 * k - 21;
            bg = new LinearGradient(0, 0, 0, hh, new int[]{0xFF1C2129, 0xFF14181E, 0xFF101318}, null, Shader.TileMode.CLAMP);
            freeBitmaps();
            return;
        }
        tall = W < H * 1.15f;
        u = tall ? W / 720f : H / 720f;
        w = W / u;
        float h = H / u;
        float len = tall ? 620 : Math.min(1000, w - 2 * 330);
        k = len / 1000;
        cx = w / 2 - (tall ? 0 : 10);
        cy = tall ? h * 0.36f : 334;
        bg = new LinearGradient(0, 0, 0, h, new int[]{0xFF0A0C11, 0xFF11141B, 0xFF0B0D12}, new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP);
        freeBitmaps();
    }

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(frame); freeBitmaps(); }

    private void freeBitmaps() { car = null; blob = null; beam = null; fade = null; }

    private void bitmaps() {
        float q = k * u;
        car = Bitmap.createBitmap(Math.max(1, Math.round((1000 + ML + MR) * q)), Math.max(1, Math.round(2 * MY * q)), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(car);
        c.scale(q, q);
        c.translate(ML, MY);
        paintCar(c);
        beam = Bitmap.createBitmap(220, 200, Bitmap.Config.ARGB_8888);       // la luz de un faro, hacia la derecha: 440 de largo
        Canvas z = new Canvas(beam);
        z.scale(0.5f, 0.5f);
        Paint q1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        q1.setShader(new RadialGradient(10, 200, 425, new int[]{0xFFDEEAFF, 0x70D6E4FF, 0x24D6E4FF, 0x00D6E4FF}, new float[]{0, 0.33f, 0.66f, 1}, Shader.TileMode.CLAMP));
        for (int i = 0; i < 18; i++) {
            q1.setAlpha(20);
            double a1 = -0.10 - i * 0.021, a2 = 0.05 + i * 0.021;
            Path t = new Path(); t.moveTo(0, 194 - i * 0.7f); t.lineTo((float) (440 * Math.cos(a1)), 200 + (float) (440 * Math.sin(a1))); t.lineTo((float) (440 * Math.cos(a2)), 200 + (float) (440 * Math.sin(a2))); t.lineTo(0, 206 + i * 0.7f); t.close();
            z.drawPath(t, q1);
        }
        blob = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Paint b = new Paint(Paint.ANTI_ALIAS_FLAG);
        b.setShader(new RadialGradient(64, 64, 64, new int[]{0xFFFFFFFF, 0x80FFFFFF, 0x26FFFFFF, 0x00FFFFFF}, new float[]{0, 0.3f, 0.65f, 1}, Shader.TileMode.CLAMP));
        new Canvas(blob).drawCircle(64, 64, 64, b);
    }

    // ───────────────────────── la carrocería (una sola vez) ─────────────────────────

    /** Figura simétrica: el punto inicial y las curvas de la mitad de arriba, de la cola a la punta. */
    private static Path sym(float... a) {
        Path q = new Path();
        q.moveTo(a[0], a[1]);
        for (int i = 2; i < a.length; i += 6) q.cubicTo(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
        for (int i = a.length - 6; i >= 2; i -= 6) q.cubicTo(a[i + 2], -a[i + 3], a[i], -a[i + 1], a[i - 2], -a[i - 1]);
        q.close();
        return q;
    }

    private static Path poly(int d, float... a) {
        Path q = new Path();
        q.moveTo(a[0], a[1] * d);
        for (int i = 2; i < a.length; i += 6) q.cubicTo(a[i], a[i + 1] * d, a[i + 2], a[i + 3] * d, a[i + 4], a[i + 5] * d);
        q.close();
        return q;
    }

    private static Path curve(int d, float... a) {
        Path q = new Path();
        q.moveTo(a[0], a[1] * d);
        q.cubicTo(a[2], a[3] * d, a[4], a[5] * d, a[6], a[7] * d);
        return q;
    }

    private void paintCar(Canvas c) {
        if (suv) { paintSuv(c); return; }
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG);
        l.setStyle(Paint.Style.STROKE);
        l.setStrokeCap(Paint.Cap.ROUND);
        Path body = sym(8, 0, 8, -60, 10, -108, 24, -138, 38, -166, 76, -177, 132, -182, 260, -190, 420, -191, 560, -190,
            700, -189, 800, -189, 868, -178, 930, -167, 966, -134, 982, -90, 992, -58, 996, -28, 996, 0);

        // sombra en el piso
        f.setShader(null);
        f.setColor(0xD0000000);
        f.setMaskFilter(new BlurMaskFilter(34, BlurMaskFilter.Blur.NORMAL));
        c.save(); c.translate(0, 14); c.drawPath(body, f); c.restore();
        f.setMaskFilter(null);

        // espejos
        for (int d = -1; d <= 1; d += 2) {
            Path m = poly(d, 676, -184, 668, -196, 656, -212, 658, -220, 660, -227, 676, -226, 688, -219, 700, -212, 710, -198, 716, -184);
            f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -226 * d, 0, -184 * d, d < 0 ? 0xFF7B8494 : 0xFF4A5260, 0xFF2A2F39, Shader.TileMode.CLAMP));
            c.drawPath(m, f);
        }

        // pintura: el borde de arriba recibe la luz
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -190, 0, 190, new int[]{0xFF8A94A5, 0xFF4C5463, 0xFF343B47, 0xFF2A303B, 0xFF2E343F, 0xFF3A414E, 0xFF5A6373},
            new float[]{0, 0.06f, 0.22f, 0.5f, 0.78f, 0.94f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, f);
        // la punta y la cola bajan: se oscurecen
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, 0, 1000, 0, new int[]{0x66080A0E, 0x00080A0E, 0x00080A0E, 0x59080A0E}, new float[]{0, 0.14f, 0.84f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, f);
        f.setShader(null);

        // pliegues del capó y de la cajuela
        for (int d = -1; d <= 1; d += 2) {
            l.setStrokeWidth(9); l.setColor(0x14FFFFFF); l.setMaskFilter(new BlurMaskFilter(6, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(curve(d, 742, -112, 820, -112, 910, -96, 972, -62), l);
            l.setMaskFilter(null); l.setStrokeWidth(1.6f); l.setColor(0x4DFFFFFF);
            c.drawPath(curve(d, 742, -112, 820, -112, 910, -96, 972, -62), l);
            l.setColor(0x66000000); l.setStrokeWidth(2.2f);
            c.drawPath(curve(d, 728, -160, 800, -164, 880, -156, 934, -128), l);           // borde del capó
            c.drawPath(curve(d, 178, -150, 130, -152, 80, -146, 44, -126), l);
            c.drawPath(curve(d, 44, -126, 34, -90, 31, -40, 31, 0), l);                    // tapa de la cajuela
            c.drawPath(curve(d, 684, -188, 690, -176, 694, -168, 700, -161), l);           // puertas
            c.drawPath(curve(d, 452, -190, 452, -180, 452, -172, 452, -166), l);
            c.drawPath(curve(d, 268, -189, 256, -178, 244, -166, 236, -156), l);
            l.setColor(0x40FFFFFF); l.setStrokeWidth(2);
            c.drawPath(curve(d, 150, -176, 330, -183, 640, -183, 850, -172), l);           // línea del costado
        }

        // vidrios y techo
        int glassA = 0xF20C0F14, glassB = 0xF2242B37;
        Path wind = sym(600, 0, 600, -50, 603, -92, 612, -122, 650, -134, 690, -146, 722, -152, 742, -100, 748, -50, 748, 0);
        Path rear = sym(172, 0, 172, -50, 176, -100, 192, -144, 226, -136, 258, -128, 286, -120, 296, -84, 299, -44, 299, 0);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(600, -150, 748, 150, new int[]{glassB, glassA, glassA, 0xF21A202A}, null, Shader.TileMode.CLAMP));
        c.drawPath(wind, f);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(172, -140, 299, 140, new int[]{glassB, glassA, glassA, 0xF21A202A}, null, Shader.TileMode.CLAMP));
        c.drawPath(rear, f);
        for (int d = -1; d <= 1; d += 2) {
            Path side = poly(d, 304, -130, 400, -134, 500, -134, 600, -130, 640, -140, 676, -150, 706, -160, 560, -172, 360, -172, 212, -154, 246, -146, 276, -138, 304, -130);
            f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -172 * d, 0, -130 * d, glassA, 0xF2202733, Shader.TileMode.CLAMP));
            c.drawPath(side, f);
            l.setColor(0xFF2A2F39); l.setStrokeWidth(9); c.drawLine(452, -168 * d, 456, -134 * d, l);
        }
        Path roof = sym(304, 0, 304, -44, 301, -84, 292, -120, 390, -130, 510, -130, 606, -122, 598, -92, 595, -50, 595, 0);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -130, 0, 130, new int[]{0xFF4A5260, 0xFF2A303B, 0xFF20252E, 0xFF262B35, 0xFF343A46}, null, Shader.TileMode.CLAMP));
        c.drawPath(roof, f);
        f.setShader(null);
        l.setColor(0x38FFFFFF); l.setStrokeWidth(1.6f);
        c.drawPath(roof, l); c.drawPath(wind, l); c.drawPath(rear, l);
        // reflejo en el parabrisas
        Path shine = new Path();
        shine.moveTo(612, -118); shine.lineTo(716, -146); shine.lineTo(738, -96); shine.lineTo(610, -40); shine.close();
        f.setColor(0xFF000000); f.setShader(new LinearGradient(660, -140, 690, -50, 0x38C9D8F0, 0x00C9D8F0, Shader.TileMode.CLAMP));
        f.setMaskFilter(new BlurMaskFilter(7, BlurMaskFilter.Blur.NORMAL));
        c.save(); c.clipPath(wind); c.drawPath(shine, f); c.restore();
        f.setMaskFilter(null);
        f.setShader(null);

        // contorno: luz arriba, casi nada abajo
        l.setStrokeWidth(mini ? 4.5f : 2);
        l.setColor(0xFF000000); l.setShader(new LinearGradient(0, -190, 0, 190, new int[]{0xFFFFFFFF, 0x66FFFFFF, 0x59FFFFFF, 0xB3FFFFFF}, new float[]{0, 0.18f, 0.82f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, l);
        l.setShader(null);

    }

    /** El SUV desde arriba, con las medidas de car3d/suv.py (4,60 m de largo = 1000). */
    private void paintSuv(Canvas c) {
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG);
        l.setStyle(Paint.Style.STROKE);
        l.setStrokeCap(Paint.Cap.ROUND);
        Path body = sym(0, 0, 0, -60, 4, -104, 22, -142, 36, -168, 62, -190, 112, -196, 180, -201, 240, -202, 300, -199,
            420, -196, 580, -196, 690, -197, 760, -202, 830, -202, 876, -196, 930, -184, 966, -150, 986, -102, 996, -62, 1000, -30, 1000, 0);

        f.setColor(0xD0000000);
        f.setMaskFilter(new BlurMaskFilter(34, BlurMaskFilter.Blur.NORMAL));
        c.save(); c.translate(0, 14); c.drawPath(body, f); c.restore();
        f.setMaskFilter(null);

        for (int d = -1; d <= 1; d += 2) {                          // espejos
            Path m = poly(d, 640, -178, 634, -196, 626, -212, 628, -222, 632, -230, 648, -229, 662, -222, 676, -214, 682, -198, 686, -178);
            f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -230 * d, 0, -178 * d, d < 0 ? 0xFF7B8494 : 0xFF4A5260, 0xFF2A2F39, Shader.TileMode.CLAMP));
            c.drawPath(m, f);
        }

        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -202, 0, 202, new int[]{0xFF8A94A5, 0xFF4C5463, 0xFF343B47, 0xFF2A303B, 0xFF2E343F, 0xFF3A414E, 0xFF5A6373},
            new float[]{0, 0.06f, 0.22f, 0.5f, 0.78f, 0.94f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, f);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, 0, 1000, 0, new int[]{0x66080A0E, 0x00080A0E, 0x00080A0E, 0x59080A0E}, new float[]{0, 0.10f, 0.86f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, f);
        f.setShader(null);
        // plástico negro sobre las ruedas
        f.setColor(0xFF2C313A);
        for (int d = -1; d <= 1; d += 2) for (int i = 0; i < 2; i++) {
            float x = i == 0 ? rearAxle : 800;
            c.drawPath(poly(d, x - 104, -195, x - 60, -206, x + 60, -206, x + 104, -195, x + 56, -189, x - 56, -189, x - 104, -195), f);
        }

        for (int d = -1; d <= 1; d += 2) {                          // pliegues del capó, parachoques y puertas
            l.setStrokeWidth(9); l.setColor(0x14FFFFFF); l.setMaskFilter(new BlurMaskFilter(6, BlurMaskFilter.Blur.NORMAL));
            c.drawPath(curve(d, 760, -130, 830, -124, 900, -106, 960, -84), l);
            l.setMaskFilter(null); l.setStrokeWidth(1.6f); l.setColor(0x4DFFFFFF);
            c.drawPath(curve(d, 760, -130, 830, -124, 900, -106, 960, -84), l);
            l.setColor(0x66000000); l.setStrokeWidth(2.2f);
            c.drawPath(curve(d, 693, -150, 712, -163, 800, -168, 880, -176), l);           // borde del capó
            c.drawPath(curve(d, 964, 0, 964, -40, 962, -70, 956, -92), l);
            c.drawPath(curve(d, 16, 0, 16, -60, 20, -100, 34, -130), l);                   // escalón del parachoques de atrás
            c.drawPath(curve(d, 694, -196, 696, -186, 696, -176, 696, -168), l);
            c.drawPath(curve(d, 463, -196, 463, -186, 463, -176, 463, -164), l);
            c.drawPath(curve(d, 236, -198, 236, -186, 238, -176, 240, -164), l);
            l.setColor(0x40FFFFFF); l.setStrokeWidth(2);
            c.drawPath(curve(d, 126, -186, 330, -188, 640, -188, 850, -184), l);           // línea del costado
        }

        int glassA = 0xF20C0F14, glassB = 0xF2242B37;
        Path wind = sym(553, 0, 551, -50, 548, -85, 543, -117, 596, -130, 643, -139, 676, -143, 691, -117, 701, -65, 704, 0);
        Path rear = sym(38, 0, 38, -60, 42, -104, 56, -140, 74, -138, 92, -132, 108, -124, 96, -84, 82, -44, 82, 0);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(543, -150, 704, 150, new int[]{glassB, glassA, glassA, 0xF21A202A}, null, Shader.TileMode.CLAMP));
        c.drawPath(wind, f);
        f.setColor(0xFF000000); f.setShader(new LinearGradient(38, -140, 108, 140, new int[]{glassB, glassA, glassA, 0xF21A202A}, null, Shader.TileMode.CLAMP));
        c.drawPath(rear, f);
        for (int d = -1; d <= 1; d += 2) {
            Path side = poly(d, 190, -130, 320, -132, 460, -132, 570, -131, 620, -142, 664, -154, 694, -165, 560, -167, 360, -166, 168, -158, 172, -148, 180, -138, 190, -130);
            f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -167 * d, 0, -130 * d, glassA, 0xF2202733, Shader.TileMode.CLAMP));
            c.drawPath(side, f);
            l.setColor(0xFF2A2F39); l.setStrokeWidth(9); c.drawLine(458, -163 * d, 460, -134 * d, l); c.drawLine(250, -160 * d, 258, -134 * d, l);
        }
        Path roof = sym(78, 0, 78, -56, 86, -96, 104, -124, 240, -131, 440, -131, 535, -119, 543, -92, 547, -50, 548, 0);      // hasta el alerón
        f.setColor(0xFF000000); f.setShader(new LinearGradient(0, -131, 0, 131, new int[]{0xFF4A5260, 0xFF2A303B, 0xFF20252E, 0xFF262B35, 0xFF343A46}, null, Shader.TileMode.CLAMP));
        c.drawPath(roof, f);
        f.setShader(null);
        l.setColor(0x38FFFFFF); l.setStrokeWidth(1.6f);
        c.drawPath(roof, l); c.drawPath(wind, l); c.drawPath(rear, l);
        Path sun = sym(382, 0, 382, -60, 382, -84, 393, -95, 425, -97, 455, -97, 487, -95, 498, -84, 498, -60, 498, 0);      // techo de vidrio y su marco
        f.setColor(0xFF000000); f.setShader(new LinearGradient(382, 97, 498, -97, new int[]{0xFF0E131A, 0xFF1B2531, 0xFF3A4B5E}, null, Shader.TileMode.CLAMP));
        c.drawPath(sun, f); f.setShader(null);
        l.setColor(0xFF07090C); l.setStrokeWidth(7); c.drawPath(sun, l);
        l.setColor(0xB3C4CDDA); l.setStrokeWidth(2.2f); c.drawPath(sun, l);
        l.setColor(0x59000000); l.setStrokeWidth(2);
        c.drawPath(sym(150, 0, 150, -50, 148, -90, 140, -124, 140, -124, 140, -124, 140, -124), l);                      // unión con la puerta de atrás
        for (int d = -1; d <= 1; d += 2) {                          // barras del techo
            l.setColor(0xB3080A0E); l.setStrokeWidth(13); c.drawLine(168, -113 * d, 516, -117 * d, l);
            l.setColor(0xFFB9C1CD); l.setStrokeWidth(6); c.drawLine(172, -113 * d, 512, -117 * d, l);
        }
        Path shine = new Path();                                    // reflejo en el parabrisas
        shine.moveTo(556, -115); shine.lineTo(664, -141); shine.lineTo(692, -96); shine.lineTo(558, -40); shine.close();
        f.setColor(0xFF000000); f.setShader(new LinearGradient(606, -140, 642, -50, 0x38C9D8F0, 0x00C9D8F0, Shader.TileMode.CLAMP));
        f.setMaskFilter(new BlurMaskFilter(7, BlurMaskFilter.Blur.NORMAL));
        c.save(); c.clipPath(wind); c.drawPath(shine, f); c.restore();
        f.setMaskFilter(null);
        f.setShader(null);

        l.setStrokeWidth(mini ? 4.5f : 2);
        l.setColor(0xFF000000); l.setShader(new LinearGradient(0, -202, 0, 202, new int[]{0xFFFFFFFF, 0x66FFFFFF, 0x59FFFFFF, 0xB3FFFFFF}, new float[]{0, 0.18f, 0.82f, 1}, Shader.TileMode.CLAMP));
        c.drawPath(body, l);
        l.setShader(null);
    }

    // ───────────────────────── cada cuadro ─────────────────────────

    private static float to(float v, float goal, float dt, float ms) { return v + (goal - v) * (1 - (float) Math.exp(-dt / ms)); }

    static int mix(int a, int b, float q) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * q), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * q),
            Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * q));
    }

    private static int alpha(int c, float a) { return (c & 0x00FFFFFF) | Math.round(Math.max(0, Math.min(1, a)) * 255) << 24; }

    static int color(int st) {
        return st == Flow.CHARGING ? GREEN : st == Flow.ENGINE || st == Flow.HYBRID || st == Flow.ENGINE_CHARGE ? AMBER : st == Flow.BATTERY ? BLUE : GREY;
    }

    @Override protected void onDraw(Canvas c) {
        if (u <= 0) return;
        if (car == null) bitmaps();
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(100, now - last);
        last = now;
        boolean fill = state == Flow.CHARGING || state == Flow.ENGINE_CHARGE, bat = state == Flow.BATTERY || state == Flow.HYBRID || fill, eng = state == Flow.ENGINE || state == Flow.HYBRID || state == Flow.ENGINE_CHARGE;
        aBat = to(aBat, bat ? 1 : 0, dt, 110);
        aEng = to(aEng, eng ? 1 : 0, dt, 110);
        aWheel = to(aWheel, bat || eng ? 1 : 0, dt, 110);
        aBrake = to(aBrake, state == Flow.CHARGING ? 1 : 0, dt, 120);
        aGear = to(aGear, !hybrid || state == Flow.ENGINE || state == Flow.ENGINE_CHARGE ? 1 : 0, dt, 180);
        glow = to(glow, bat || eng ? 1 : 0.35f, dt, 300);
        aLimit = to(aLimit, limit > 0 ? 1 : 0, dt, 240); aNext = to(aNext, next > 0 && limit > 0 ? 1 : 0, dt, 220); aOver = to(aOver, over && limit > 0 ? 1 : 0, dt, 240); aAlarm = to(aAlarm, alarm == 2 ? 1 : 0, dt, 260);
        aSoc = soc < 0 ? -1 : aSoc < 0 ? soc : to(aSoc, soc, dt, 500);
        float q = 1 - (float) Math.exp(-dt / 100);
        if (bat) cBat = mix(cBat, fill ? GREEN : BLUE, q);
        cWheel = mix(cWheel, state == Flow.CHARGING ? GREEN : state == Flow.ENGINE || state == Flow.ENGINE_CHARGE ? AMBER : BLUE, q);
        cGlow = mix(cGlow, color(state), q);
        roll = (roll + mph * dt * 0.0042f) % 14;
        road = (road + mph * dt * 0.020f) % 220;
        lane = (lane + (rev ? -1 : 1) * mph * dt * 0.0075f + 70) % 70;
        flow = (flow + dt * 0.00055f) % 1;

        low = to(low, goalLow, dt, 140); high = to(high, goalHigh, dt, 140); aRev = to(aRev, rev ? 1 : 0, dt, 140);
        aSteer = to(aSteer, steer, dt, 90); bend = to(bend, bendGoal, dt, 350);
        for (int i = 0; i < 6; i++) aDoor[i] = to(aDoor[i], (doors >> i & 1) != 0 && !closed ? 1 : 0, dt, 160);
        if (rev) { roll = (roll - 2 * (mph * dt * 0.0042f) % 14 + 28) % 14; }

        c.save();
        c.scale(u, u);
        float h = getHeight() / u;
        if (mini) { if (floating) overMap(c); else card(c, h); c.restore(); boolean mv = bat || eng || mph > 1; next(now, mv || now - changedAt < 1500 ? 45 : 1000); return; }
        { p.setShader(bg); c.drawRect(0, 0, w, h, p); p.setShader(null); }
        blob(c, cx, cy + 10, 760 * k + 160, 330 * k + 80, cGlow, 0.30f * glow);
        road(c);
        c.save();
        c.translate(cx - 500 * k, cy);
        c.scale(k, k);
        wheels(c);
        body(c);
        c.restore();
        if (tall) textsTall(c, h); else textsWide(c, h);
        c.restore();
        boolean moving = bat || eng || mph > 1;
        next(now, moving || now - changedAt < 1500 ? 33 : 100);
    }

    /**
     * El cuadro siguiente: 30 por segundo como mucho. Si este llegó tarde es que la pantalla va cargada, y se espera otro
     * tanto: así el dibujo nunca ocupa más de la mitad del tiempo y los toques, el mapa y la música siguen respondiendo.
     */
    private void next(long now, long every) {
        long late = asked == 0 ? 0 : Math.max(0, now - asked);
        busy = busy * 0.8f + Math.max(late, SystemClock.uptimeMillis() - now) * 0.2f;
        long wait = Math.round(Math.max(every, Math.min(500, every + 2 * busy)));
        asked = SystemClock.uptimeMillis() + wait;
        removeCallbacks(frame);
        if (isShown()) postDelayed(frame, wait);
    }

    private long asked;
    private float busy;
    private final Runnable frame = new Runnable() { public void run() { invalidate(); } };

    /** Milisegundos de espera de más por cuadro (0 = la pantalla va sobrada); para las pruebas. */
    float busy() { return busy; }

    private void blob(Canvas c, float x, float y, float rx, float ry, int color, float a) {
        if (a < 0.01f) return;
        p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        p.setAlpha(Math.round(255 * Math.min(1, a)));
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.drawBitmap(blob, null, r, p);
        p.setColorFilter(null);
        p.setAlpha(255);
    }

    /** Las líneas del carril corren hacia atrás con la velocidad. */
    private void road(Canvas c) {
        float a = 0.12f + 0.26f * Math.min(1, mph / 40), top = cy - 252 * k, bottom = cy + 252 * k;
        s.setStrokeWidth(4);
        float half = Math.min(w / 2, 470 * k);
        for (float x = cx - half - road; x < cx + half; x += 220) {
            float m = 1 - Math.abs(x + 55 - cx) / half;       // se apagan hacia los lados, sin llegar a los textos
            m = Math.min(1, m * 1.9f);
            if (m <= 0) continue;
            s.setColor(alpha(0xFFFFFFFF, a * m));
            c.drawLine(x, top, x + 110, top, s);
            c.drawLine(x, bottom, x + 110, bottom, s);
        }
    }

    private void wheels(Canvas c) {
        for (int i = 0; i < 4; i++) {
            float x = i < 2 ? 800 : rearAxle, y = (suv ? 186 : 178) * (i % 2 == 0 ? -1 : 1);
            r.set(x - 60, y - 17, x + 60, y + 17);
            p.setColor(0xFF050608); c.drawRoundRect(r, 12, 12, p);
        }
    }

    /** Llanta vista a través de la carrocería, con el dibujo girando. */
    private void tyre(Canvas c, float x, int d, float lit) {
        float y = 171 * d;
        r.set(x - 60, y - 19, x + 60, y + 19);
        p.setColor(0xF20A0C10); c.drawRoundRect(r, 11, 11, p);
        s.setStrokeWidth(3);
        s.setColor(alpha(mix(0xFF59616F, cWheel, lit), 0.75f));
        for (float q = x - 54 + (14 - roll); q < x + 56; q += 14) c.drawLine(q, y - 12, q, y + 12, s);
        s.setStrokeWidth(2);
        s.setColor(alpha(mix(0xFF7D8694, cWheel, lit), 0.9f));
        c.drawRoundRect(r, 11, 11, s);
    }

    private static final Path HL = curve(-1, 912, -156, 944, -146, 966, -122, 976, -92), HR = curve(1, 912, -156, 944, -146, 966, -122, 976, -92),
        TL = curve(-1, 18, -84, 18, -118, 28, -144, 58, -160), TR = curve(1, 18, -84, 18, -118, 28, -144, 58, -160),
        HL2 = curve(-1, 876, -187, 912, -178, 940, -140, 962, -88), HR2 = curve(1, 876, -187, 912, -178, 940, -140, 962, -88),
        TL2 = curve(-1, 34, -72, 42, -118, 62, -160, 124, -183), TR2 = curve(1, 34, -72, 42, -118, 62, -160, 124, -183);
    /** Bisagra de cada puerta, lado y largo. */
    private static final float[][] DOORS = {{640, -186, -1, 178}, {640, 186, 1, 178}, {440, -188, -1, 158}, {440, 188, 1, 158}},
        DOORS2 = {{690, -192, -1, 188}, {690, 192, 1, 188}, {464, -192, -1, 166}, {464, 192, 1, 166}};
    private static final int WARN = 0xFFFFB457;
    private final Path lid = line(170, -140, 170, -140);

    /** El carro completo: luces en el piso, puertas, carrocería, faros y lo que lo mueve. */
    /** Direccionales (ver {@link Mtc.Car#turn}). */
    private int turnSig;
    private float litL, litR;
    void turnSignal(int v) { if (v != turnSig) { turnSig = v; invalidate(); } }

    private void indicators(Canvas c) {
        long at = SystemClock.uptimeMillis(); boolean beat = CarView.beat(at);
        float goalL = beat && (turnSig & 1) != 0 ? 1 : 0, goalR = beat && (turnSig & 2) != 0 ? 1 : 0;
        litL += (goalL - litL) * 0.55f; litR += (goalR - litR) * 0.55f;
        if (Math.abs(goalL - litL) < 0.06f) litL = goalL; if (Math.abs(goalR - litR) < 0.06f) litR = goalR;
        for (int d = -1; d <= 1; d += 2) {                          // hacia adelante = x; la izquierda queda en y negativa
            float a = d < 0 ? litL : litR;
            if (a < 0.02f) continue;
            blob(c, 948, 128 * d, 95, 75, 0xFFFF9A1F, 0.95f * a); blob(c, 28, 116 * d, 95, 75, 0xFFFF9A1F, 0.95f * a);
            s.setStrokeCap(Paint.Cap.ROUND); s.setStrokeWidth(13); s.setColor(alpha(0xFFFFB43C, a));
            c.drawLine(905, 142 * d, 955, 118 * d, s); if (suv) c.drawLine(50, 134 * d, 82, 164 * d, s); else c.drawLine(22, 98 * d, 40, 126 * d, s);
        }
        // solo se repinta mientras la luz cambia; entre destello y destello, nada: la señal puede durar mucho junto al mapa
        if (litL != goalL || litR != goalR) postInvalidateDelayed(33);
        else if (turnSig != 0) postInvalidateDelayed(CarView.untilBeat(at));
    }

    private void body(Canvas c) {
        car(c);
        indicators(c);
    }

    private void car(Canvas c) {
        float on = Math.max(low, high);
        if (on > 0.02f) for (int d = -1; d <= 1; d += 2) {
            c.save();
            c.translate(958, 124 * d);
            c.scale(1, d);
            float far = 1 + 0.75f * high;
            r.set(0, -200 * far * 0.9f, 440 * far, 200 * far * 0.9f);
            c.rotate(aSteer * 0.25f * d);
            p.setAlpha(Math.round(255 * Math.min(1, 0.80f * low + 0.55f * high) * (mini ? 1 : 0.55f)));
            c.drawBitmap(beam, null, r, p);
            p.setAlpha(255);
            c.restore();
        }
        if (aRev > 0.02f) for (int d = -1; d <= 1; d += 2) blob(c, -60, 118 * d, 130, 90, 0xFFEBF0FF, 0.60f * aRev);
        for (int i = 0; i < 4; i++) {
            float o = aDoor[i];
            if (o < 0.02f) continue;
            float[] a = (suv ? DOORS2 : DOORS)[i];
            c.save();
            c.translate(a[0], a[1]);
            c.rotate(-a[2] * o * 57);
            blob(c, -a[3] * 0.6f, 0, 130, 60, WARN, 0.45f * o);
            r.set(-a[3], -8, 0, 8);
            p.setColor(0xFF59636F); c.drawRoundRect(r, 6, 6, p);
            s.setStrokeWidth(3.5f); s.setColor(alpha(WARN, o)); c.drawRoundRect(r, 6, 6, s);
            c.restore();
        }
        r.set(-ML, -MY, 1000 + MR, MY);
        p.setColor(0xFF000000);
        c.drawBitmap(car, null, r, p);
        lid(c, aDoor[4], suv ? 146 : 170, suv ? 8 : 20, 90);
        lid(c, aDoor[5], suv ? 712 : 772, 972, suv ? 850 : 880);
        // faros y stops: los stops se ven con las luces puestas y brillan al frenar
        float tail = Math.max(0.38f * low, aBrake);
        for (int d = -1; d <= 1; d += 2) {
            blob(c, 952, 130 * d, 92, 72, 0xFFCFE0FF, 0.80f * on);
            blob(c, 24, 122 * d, 112, 88, 0xFFFF2B3A, 0.90f * tail);
        }
        s.setStrokeWidth(mini ? 10 : 7);
        s.setColor(mix(0xFF6A7382, 0xFFFFFFFF, on)); c.drawPath(suv ? HL2 : HL, s); c.drawPath(suv ? HR2 : HR, s);
        s.setColor(mix(0xFF6B2A33, 0xFFFF404C, Math.min(1, tail * 1.7f))); c.drawPath(suv ? TL2 : TL, s); c.drawPath(suv ? TR2 : TR, s);
        machinery(c);
    }

    private void lid(Canvas c, float o, float a, float b, float mid) {
        if (o < 0.02f) return;
        blob(c, mid, 0, 130, 170, WARN, 0.45f * o);
        lid.rewind(); lid.moveTo(a, -138); lid.cubicTo((a + b) / 2, -146, b, -118, b, 0); lid.cubicTo(b, 118, (a + b) / 2, 146, a, 138);
        s.setStrokeWidth(6); s.setColor(alpha(WARN, o)); c.drawPath(lid, s);
    }

    // ───────────────────────── la tarjeta del inicio ─────────────────────────

    private final Path edge = new Path();
    private Shader fade;

    /** Corrimiento de la vía a esa altura: derecha junto al carro, y se dobla más adelante. */
    private float lane(float off, float y) { float f = (cy - y) / cy; return 150 + off * (1 - 0.18f * f) + bend * 92 * f * Math.abs(f); }

    private void side(Canvas c, float off, float h) {
        edge.rewind();
        for (float y = h; y >= -4; y -= 12) if (y == h) edge.moveTo(lane(off, y), y); else edge.lineTo(lane(off, y), y);
        c.drawPath(edge, s);
    }

    private void card(Canvas c, float h) {
        p.setColor(0xFF000000);
        p.setShader(bg); c.drawRect(0, 0, w, h, p); p.setShader(null);
        edge.rewind();
        for (float y = h; y >= -4; y -= 12) if (y == h) edge.moveTo(lane(-88, y), y); else edge.lineTo(lane(-88, y), y);
        for (float y = -4; y <= h; y += 12) edge.lineTo(lane(88, y), y);
        edge.close();
        p.setColor(0xFF1E232B); c.drawPath(edge, p);
        blob(c, cx, cy, 170, 170, cGlow, 0.28f * glow);
        s.setStrokeWidth(3); s.setColor(0x8CF4F6FA);
        side(c, -88, h); side(c, 88, h);
        s.setColor(0x2BF4F6FA);
        for (int d = -150; d <= 150; d += 300) for (float y = lane - 70; y < h; y += 70) c.drawLine(lane(d, y), y, lane(d, y + 32), y + 32, s);

        c.save();
        c.translate(cx, cy);
        c.rotate(-90 + aSteer * 0.12f * Math.min(1, mph / 8));
        c.scale(k, k);
        c.translate(-500, 0);
        body(c);
        c.restore();

        float top = Math.min(150, cy - 500 * k - 8);
        if (fade == null) fade = new LinearGradient(0, 0, 0, top, new int[]{0xFF171B22, 0xF0171B22, 0x00171B22}, new float[]{0, 0.70f, 1}, Shader.TileMode.CLAMP);
        p.setColor(0xFF000000); p.setShader(fade); c.drawRect(0, 0, w, top, p); p.setShader(null);
        float big = Math.min(76, top * 0.56f), y = big * 0.95f + 8;
        text(c, val[0], 20, y, big, INK, light, Paint.Align.LEFT, 170);
        text(c, unit[0], 28 + width(val[0], big), y, 17, SOFT, regular, Paint.Align.LEFT, 60);
        text(c, title, 22, y + 25, 16, mix(cGlow, 0xFFFFFFFF, 0.5f), medium, Paint.Align.LEFT, 256);
        text(c, val[1], 280, 34, 17, INK, medium, Paint.Align.RIGHT, 90);
        text(c, unit[1], 280, 51, 12, SOFT, regular, Paint.Align.RIGHT, 90);
    }

    /** Cuánto se ve el carro plano: 0 mientras está el de tres dimensiones (ver {@link CarView}). */
    private float flat = 1, turned;
    /** El plano no abre nada: de eso se encarga el carro en 3D. */
    boolean closed;
    void flat(float v, float turn) { if (v != flat || turn != turned) { flat = v; turned = turn; invalidate(); } }

    private void overMap(Canvas c) {
        int ink = Main.LIGHT ? 0xFF12171F : INK, soft = Main.LIGHT ? 0xFF55606F : SOFT, tone = mix(cGlow, Main.LIGHT ? 0xFF000000 : 0xFFFFFFFF, Main.LIGHT ? 0.45f : 0.5f);
        int amber = mix(0xFFFFB02E, 0xFFFF4838, aAlarm);
        boolean ajar = doors != 0;
        blob(c, cx + 72 * turned, cy + 20, 300, 340, ajar ? amber : cGlow, 0.22f * (ajar ? 0.7f : glow));
        if (ajar) tone = mix(amber, Main.LIGHT ? 0xFF000000 : 0xFFFFFFFF, Main.LIGHT ? 0.45f : 0.35f);
        if (flat > 0.01f) {
            if (flat < 1) c.saveLayerAlpha(100, 0, w, 656, Math.round(255 * flat)); else c.save();
            c.translate(cx, cy);
            c.rotate(-90 + aSteer * 0.10f * Math.min(1, mph / 8));
            c.scale(k, k);
            c.translate(-500, 0);
            body(c);
            c.restore();
        }
        text(c, val[0], 36, 266, 148, mix(ink, Main.LIGHT ? 0xFFD42A1C : 0xFFFF4838, aOver), light, Paint.Align.LEFT, 226);
        if (aLimit > 0.02f) {
            // con dos cifras cabe al lado; con tres, debajo y más chica
            boolean wide = val[0] != null && val[0].length() > 2;
            if (wide) sign(c, 200, 280, 0.72f, sLimit, aLimit, aOver);
            else {
                sign(c, 210, 156, 1, sLimit, aLimit, aOver);
                boolean two = same.length() > 0;
                if (two) text(c, same, 240, 252, 19, Floating.alpha(soft, aLimit), medium, Paint.Align.CENTER, 66);
                if (aNext > 0.02f) { sign(c, 219, two ? 262 : 246, 0.7f, sNext, aNext * aLimit, 0); text(c, I18n.t("adelante"), 210, two ? 316 : 300, 21, Floating.alpha(soft, aNext), regular, Paint.Align.RIGHT, 104); }
            }
        }
        text(c, unit[0], 42, 300, 28, soft, regular, Paint.Align.LEFT, 200);
        p.setColor(ajar ? amber : cGlow); c.drawCircle(50, 350, 7, p);
        float y = 388;
        String line = "";
        for (String word : title.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && next.length() > 12) { text(c, line, 42, y, 28, tone, medium, Paint.Align.LEFT, 226); y += 34; line = word; } else line = next;
        }
        text(c, line, 42, y, 28, tone, medium, Paint.Align.LEFT, 226);
        float down = aSoc >= 0 ? 34 : 0;
        if (aSoc >= 0) {
            text(c, Math.round(aSoc) + "%", 42, 502, 28, ink, medium, Paint.Align.LEFT, 226);
            text(c, batLabel, 42, 526, 19, soft, regular, Paint.Align.LEFT, 226);
        }
        text(c, val[1], 42, 536 + down, 28, ink, medium, Paint.Align.LEFT, 226);
        text(c, unit[1], 42, 562 + down, 19, soft, regular, Paint.Align.LEFT, 226);
    }

    /** Sobre el mapa solo recibe los toques la parte del carro; lo demás es del mapa. */
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
        if (floating && e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN && (e.getX() > 500 * u || e.getY() < 100 * u)) return false;
        return super.onTouchEvent(e);
    }

    private float width(String v, float size) { t.setTypeface(light); t.setTextSize(size); return v == null ? 0 : t.measureText(v); }

    private void machinery(Canvas c) {
        for (int d = -1; d <= 1; d += 2) {
            blob(c, 800, 168 * d, 120, 74, cWheel, 0.55f * aWheel);
            c.save(); c.translate(800, 171 * d); c.rotate(aSteer); c.translate(-800, -171 * d); tyre(c, 800, d, aWheel); c.restore();      // las de adelante doblan
            tyre(c, rearAxle, d, 0);
        }
        boolean back = state == Flow.CHARGING;
        if (hybrid) stream(c, pBat, cBat, aBat, back || state == Flow.ENGINE_CHARGE, 1);     // con el motor encendido, lo que sobra vuelve a la batería
        stream(c, pUp, cWheel, aWheel, back, 2);
        stream(c, pDown, cWheel, aWheel, back, 2);
        stream(c, pEng, AMBER, aEng, false, 3);
        if (hybrid) battery(c);
        engine(c);
        hub(c);
    }

    /** Una pista de energía: canal apagado, resplandor y destellos con cola. */
    private void stream(Canvas c, Path t0, int color, float a, boolean back, int kind) {
        s.setStrokeWidth(15); s.setColor(0xB3080A0E); c.drawPath(t0, s);
        s.setStrokeWidth(3); s.setColor(0x4DAEB7C6); c.drawPath(t0, s);
        if (a < 0.02f) return;
        s.setStrokeWidth(40); s.setColor(alpha(color, 0.10f * a)); c.drawPath(t0, s);
        s.setStrokeWidth(24); s.setColor(alpha(color, 0.20f * a)); c.drawPath(t0, s);
        s.setStrokeWidth(11); s.setColor(alpha(color, 0.55f * a)); c.drawPath(t0, s);
        pm.setPath(t0, false);
        float len = pm.getLength(), gap = kind == 1 ? 76 : 58, tail = Math.min(46, len * 0.7f), run = flow * gap * 6 % gap;
        for (float x = run - gap; x < len + tail; x += gap) {
            for (int j = 0; j < 3; j++) {                                            // tres trozos: la cola se afina
                float from = x - tail * (1 - j / 3f), end = x;
                if (back) { float m = len - from; from = len - end; end = m; }
                from = Math.max(0, from); end = Math.min(len, end);
                if (end - from < 1) continue;
                seg.rewind();
                pm.getSegment(from, end, seg, true);
                s.setStrokeWidth(4 + j * 2.5f);
                s.setColor(alpha(mix(color, 0xFFFFFFFF, 0.35f + 0.3f * j), (0.35f + 0.3f * j) * a));
                c.drawPath(seg, s);
            }
        }
    }

    private void battery(Canvas c) {
        blob(c, 362, 0, 170, 170, cBat, 0.60f * aBat);
        r.set(296, -92, 428, 92);
        p.setColor(0xF0101319); c.drawRoundRect(r, 16, 16, p);
        s.setStrokeWidth(3.5f); s.setColor(mix(0xFF7D8694, cBat, aBat)); c.drawRoundRect(r, 16, 16, s);
        if (aSoc >= 0) { charge(c); return; }
        // el nivel no se conoce: las celdas solo laten cuando la batería trabaja, sin dar a entender cuánta carga tiene
        for (int i = 0; i < 8; i++) {
            float beat = 0.5f + 0.5f * (float) Math.sin((flow * 6 + (state == Flow.CHARGING || state == Flow.ENGINE_CHARGE ? i : -i) * 0.09f) * Math.PI * 2);
            p.setColor(mix(0xFF2B313C, cBat, aBat * (0.16f + 0.24f * beat)));
            r.set(309, -79 + i * 20, 415, -79 + i * 20 + 14);
            c.drawRoundRect(r, 5, 5, p);
        }
    }

    /** Nivel conocido: las celdas se llenan hasta el porcentaje y, al cargar o gastar, corre un brillo por las llenas. */
    private void charge(Canvas c) {
        boolean in = state == Flow.CHARGING || state == Flow.ENGINE_CHARGE;
        int full = aSoc < 20 ? AMBER : GREEN;
        for (int i = 0; i < 8; i++) {
            float y = -79 + i * 20, f = Math.max(0, Math.min(1, aSoc / 12.5f - i));
            p.setColor(0xFF2B313C); r.set(309, y, 415, y + 14); c.drawRoundRect(r, 5, 5, p);
            if (f <= 0.02f) continue;
            float beat = 0.5f + 0.5f * (float) Math.sin((flow * 6 + (in ? -i : i) * 0.09f) * Math.PI * 2);
            c.save(); c.clipRect(309, y, 415, y + 14 * f);
            p.setColor(mix(mix(0xFF2B313C, full, 0.62f), full, aBat * beat)); c.drawRoundRect(r, 5, 5, p);
            c.restore();
        }
    }

    private void engine(Canvas c) {
        blob(c, 912, 0, 130, 150, AMBER, 0.65f * aEng);
        r.set(866, -78, 956, 78);
        p.setColor(0xF0101319); c.drawRoundRect(r, 16, 16, p);
        s.setStrokeWidth(3.5f); s.setColor(mix(0xFF7D8694, AMBER, aEng)); c.drawRoundRect(r, 16, 16, s);
        for (int i = 0; i < 4; i++) {
            float y = -54 + i * 36, beat = (float) Math.sin((flow * 18 + (i == 1 || i == 2 ? 0.5f : 0)) * Math.PI * 2) * aEng;   // 1 y 4 suben juntos
            p.setColor(0xFF1C2129); c.drawCircle(911, y, 14, p);
            p.setColor(mix(0xFF4A5260, AMBER, aEng * (0.55f + 0.35f * beat))); c.drawCircle(911, y, 9 + 2.5f * beat, p);
        }
    }

    /** El motor eléctrico, o la caja de cambios si no es híbrido; con el motor de gasolina unido a las ruedas aparece un engranaje. */
    private void hub(Canvas c) {
        blob(c, 770, 0, 110, 110, cWheel, 0.70f * aWheel);
        p.setColor(0xFF101319); c.drawCircle(770, 0, 38, p);
        s.setStrokeWidth(3.5f); s.setColor(mix(0xFF7D8694, cWheel, aWheel)); c.drawCircle(770, 0, 38, s);
        c.save();
        c.translate(770, 0);
        c.rotate(road / 220 * 360 * (state == Flow.CHARGING ? -1 : 1));
        if (aGear < 0.98f) {
            s.setStrokeWidth(5); s.setColor(alpha(mix(0xFF59616F, cWheel, aWheel), 1 - aGear));
            for (int i = 0; i < 6; i++) { c.rotate(60); c.drawLine(0, 13, 0, 25, s); }
        }
        if (aGear > 0.02f) { p.setColor(alpha(0xFFFFFFFF, aGear)); c.drawPath(gear, p); }
        c.restore();
        p.setColor(mix(0xFF2B313C, 0xFF101319, aGear)); c.drawCircle(770, 0, 8, p);
    }

    // ───────────────────────── textos y gráfico ─────────────────────────

    private void text(Canvas c, String v, float x, float y, float size, int color, Typeface f, Paint.Align al, float max) {
        if (v == null) return;
        t.setTypeface(f); t.setTextSize(size); t.setColor(color); t.setTextAlign(al);
        float m = t.measureText(v);
        if (m > max) t.setTextSize(size * max / m);
        c.drawText(v, x, y, t);
    }

    private void textsWide(Canvas c, float h) {
        float m = 56, col = Math.max(200, cx - 500 * k - m - 30);
        text(c, title, m, 72, 38, INK, medium, Paint.Align.LEFT, w * 0.5f);
        text(c, detail, m, 106, 22, SOFT, regular, Paint.Align.LEFT, w * 0.5f);
        text(c, val[0], m - 6, 388, 168, INK, light, Paint.Align.LEFT, col);
        text(c, unit[0], m, 432, 28, SOFT, regular, Paint.Align.LEFT, col);
        temps(c, m, 506, Math.max(130, col / 2), Paint.Align.LEFT);
        text(c, groupName, w - m, 158, 21, INK, medium, Paint.Align.RIGHT, col);
        dots(c, w - m - 4, 180, -1);
        for (int i = 2; i < 4; i++) {
            float y = 226 + (i - 2) * 100;
            text(c, val[i], w - m, y + 22, 54, INK, light, Paint.Align.RIGHT, col);
            text(c, unit[i], w - m, y + 50, 20, SOFT, regular, Paint.Align.RIGHT, col);
        }
        hit.set(w - m - Math.max(col, 220), 124, w, 396);
        s.setStrokeWidth(1.5f); s.setColor(0x2EFFFFFF); c.drawLine(w - m - 130, 406, w - m, 406, s);
        text(c, val[1], w - m, 468, 54, INK, light, Paint.Align.RIGHT, col);
        text(c, unit[1], w - m, 496, 20, SOFT, regular, Paint.Align.RIGHT, col);
        if (chartLabel.length() > 0) chart(c, m, 612, w - 2 * m, 70);
        text(c, chartLabel, m, 592, 19, SOFT, regular, Paint.Align.LEFT, w * 0.4f);
        text(c, note, w - m, 592, 19, SOFT, regular, Paint.Align.RIGHT, w * 0.4f);
    }

    private void textsTall(Canvas c, float h) {
        float m = 44, y = cy + 300 * k + 60;
        text(c, title, m, 130, 42, INK, medium, Paint.Align.LEFT, w - 2 * m);
        text(c, detail, m, 170, 24, SOFT, regular, Paint.Align.LEFT, w - 2 * m);
        text(c, val[0], m - 4, y + 110, 150, INK, light, Paint.Align.LEFT, w * 0.5f);
        text(c, unit[0], m, y + 148, 26, SOFT, regular, Paint.Align.LEFT, w * 0.5f);
        text(c, groupName, w - m, y + 60, 24, INK, medium, Paint.Align.RIGHT, w * 0.45f);
        dots(c, w - m - 4, y + 86, -1);
        temps(c, w - m, y - 8, w * 0.21f, Paint.Align.RIGHT);
        hit.set(0, y + 170, w, y + 290);
        for (int i = 1; i < 4; i++) {
            float x = m + (i - 1) * (w - 2 * m) / 3;
            text(c, val[i], x, y + 240, 46, INK, light, Paint.Align.LEFT, w / 3 - m);
            text(c, unit[i], x, y + 270, 19, SOFT, regular, Paint.Align.LEFT, w / 3 - m);
        }
        text(c, chartLabel, m, h - 176, 19, SOFT, regular, Paint.Align.LEFT, w - 2 * m);
        if (chartLabel.length() > 0) chart(c, m, h - 156, w - 2 * m, 74);
        text(c, note, m, h - 44, 18, SOFT, regular, Paint.Align.LEFT, w - 2 * m);
    }

    /** Una barra por segundo: el alto es la aguja del consumo y el color, quién movía el carro. */
    private void chart(Canvas c, float x, float y, float cw, float ch) {
        float step = cw / BARS, bw = step * 0.56f;
        long now = SystemClock.uptimeMillis();
        float slide = hAt == 0 ? 0 : Math.min(1, (now - hAt) / (float) BAR_MS) * step;
        s.setStrokeWidth(1.5f); s.setColor(0x24FFFFFF); c.drawLine(x, y + ch + 6, x + cw, y + ch + 6, s);
        p.setColor(0x1FFFFFFF);
        for (int i = 0; i < BARS - hn; i++) { r.set(x + i * step, y + ch - 3, x + i * step + bw, y + ch); c.drawRoundRect(r, 1.5f, 1.5f, p); }
        for (int i = BARS - hn; i < BARS; i++) {
            float bx = x + (i - 1) * step - slide + step, fade = Math.min(1, (bx - x) / (cw * 0.22f));
            if (bx < x || fade <= 0) continue;
            float v = hEco[i] < 0 ? 0 : hEco[i] / Mtc.Car.ECO_MAX, bh = Math.max(3, ch * v);
            p.setColor(alpha(color(hState[i]), (0.35f + 0.55f * i / BARS) * fade));
            r.set(bx, y + ch - bh, bx + bw, y + ch);
            c.drawRoundRect(r, bw / 2, bw / 2, p);
        }
        if (eco >= 0) {
            float ly = y + ch - Math.max(3, ch * eco / Mtc.Car.ECO_MAX);
            blob(c, x + cw, ly, 26, 26, cGlow, 0.8f);
            p.setColor(0xFFFFFFFF); c.drawCircle(x + cw, ly, 5, p);
        }
    }
}
