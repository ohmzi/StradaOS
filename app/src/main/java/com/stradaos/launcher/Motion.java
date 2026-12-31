package com.stradaos.launcher;

/**
 * Aceleración hacia adelante con el acelerómetro de la pantalla, en mph por segundo. El GPS avisa que el carro frena con
 * uno o dos segundos de retraso; el acelerómetro, en décimas.
 *
 * <p>La pantalla puede estar montada en cualquier ángulo, así que «adelante» se aprende solo: se busca la dirección (y el
 * retraso del GPS) en que el acelerómetro mejor explica los cambios de velocidad del GPS. Mientras no haya una dirección
 * clara, {@link #accel} da NaN y se sigue solo con el GPS. La gravedad y las cuestas se descuentan comparando con el GPS.
 * Java puro, para poder probarlo.</p>
 */
final class Motion {
    /** Retrasos del GPS que se prueban: 0, 0,25 … 2,5 s. */
    private static final int LAGS = 11, STEP = 250;
    private static final float G = 2.23694f;            // m/s² → mph por segundo
    private static final int H = 128;                   // historia del acelerómetro: una muestra cada 50 ms, 6,4 s
    private static final double KEEP = 0.997;           // olvida despacio (unos 5 minutos andando)

    private final float[] lp = new float[3];
    private boolean any;
    private long at, slotAt;
    private final long[] ht = new long[H];
    private final float[][] ha = new float[H][3];
    private int hn, hh;

    private float gv = Float.NaN;
    private long gt;
    // por cada retraso: sumas para la regresión de la aceleración del GPS contra los tres ejes
    private final double[][] sum = new double[LAGS][15];    // n, x3, y, xx6, xy3, yy
    private final float[] f = new float[3];
    private int lag = -1;
    private float fit, bias;
    private boolean ready;

    /** Lecturas del GPS que ya se usaron para aprender. */
    int samples() { double n = 0; for (double[] s : sum) n = Math.max(n, s[0]); return (int) n; }

    boolean ready() { return ready; }
    /** Qué tan bien explica el acelerómetro lo que ve el GPS, de 0 a 1. */
    float fit() { return fit; }
    int lagMs() { return lag * STEP; }

    /** Lectura del acelerómetro, en m/s², con la gravedad. */
    void sensor(long now, float x, float y, float z) {
        float q = !any || now - at > 1000 ? 1 : 1 - (float) Math.exp(-(now - at) / 200.0);   // quita la vibración
        lp[0] += (x - lp[0]) * q; lp[1] += (y - lp[1]) * q; lp[2] += (z - lp[2]) * q;
        if (any && now - at > 1000) hn = 0;
        any = true; at = now;
        if (hn > 0 && now - slotAt < 50) return;
        slotAt = now;
        ht[hh] = now;
        System.arraycopy(lp, 0, ha[hh], 0, 3);
        hh = (hh + 1) % H;
        if (hn < H) hn++;
    }

    /** Promedio del acelerómetro entre esos dos momentos; false si no hay lecturas. */
    private boolean mean(long from, long to, double[] out) {
        int c = 0; boolean older = false;
        out[0] = out[1] = out[2] = 0;
        for (int i = 1; i <= hn; i++) {
            int j = (hh + H - i) % H;
            if (ht[j] > to) continue;
            if (ht[j] < from) { older = true; break; }
            for (int k = 0; k < 3; k++) out[k] += ha[j][k];
            c++;
        }
        if (c < 3 || !older) return false;
        for (int k = 0; k < 3; k++) out[k] /= c;
        return true;
    }

    /** Una lectura nueva del GPS. */
    void gps(long now, float mph) {
        float v0 = gv; long t0 = gt;
        gv = mph; gt = now;
        if (Float.isNaN(mph) || Float.isNaN(v0) || now - t0 < 700 || now - t0 > 1600) {
            if (now - t0 < 700 && !Float.isNaN(v0)) { gv = v0; gt = t0; }      // GPS rápido: se junta hasta casi un segundo
            return;
        }
        if (mph < 3 && v0 < 3) return;
        double y = (mph - v0) * 1000 / (now - t0);
        if (Math.abs(y) > 25) return;                   // salto del GPS
        double[] x = new double[3];
        for (int l = 0; l < LAGS; l++) {
            if (!mean(t0 - l * STEP, now - l * STEP, x)) continue;
            double[] s = sum[l];
            for (int i = 0; i < s.length; i++) s[i] *= KEEP;
            s[0]++; s[4] += y; s[14] += y * y;
            int q = 5;
            for (int i = 0; i < 3; i++) {
                s[1 + i] += x[i]; s[11 + i] += x[i] * y;
                for (int j = i; j < 3; j++) s[q++] += x[i] * x[j];
            }
        }
        learn();
        if (ready && mean(t0 - lag * STEP, now - lag * STEP, x)) {
            float e = (float) (f[0] * x[0] + f[1] * x[1] + f[2] * x[2] - y);
            bias += (e - bias) * 0.12f;                 // gravedad y cuestas: cambian despacio
        }
    }

    private void learn() {
        double best = -1; int bl = -1; double[] bw = null;
        for (int l = 0; l < LAGS; l++) {
            double[] s = sum[l], w = new double[3];
            double n = s[0];
            if (n < 40) continue;
            double vy = s[14] / n - s[4] * s[4] / n / n;
            if (vy < 0.5) continue;                     // sin frenadas ni aceleradas no hay de qué aprender
            double[][] m = new double[3][4];
            int q = 5;
            for (int i = 0; i < 3; i++) for (int j = i; j < 3; j++) { m[i][j] = m[j][i] = s[q++] / n - s[1 + i] * s[1 + j] / n / n; }
            for (int i = 0; i < 3; i++) { m[i][3] = s[11 + i] / n - s[1 + i] * s[4] / n / n; m[i][i] += 0.02; }
            double[] c = {m[0][3], m[1][3], m[2][3]};
            if (!solve(m, w)) continue;
            double r2 = (w[0] * c[0] + w[1] * c[1] + w[2] * c[2]) / vy;
            if (r2 > best) { best = r2; bl = l; bw = w; }
        }
        if (bw == null) return;
        fit = (float) best;
        double len = Math.sqrt(bw[0] * bw[0] + bw[1] * bw[1] + bw[2] * bw[2]);
        // la dirección sale de los datos; el tamaño se sabe (1 m/s² = 2,24 mph/s): si no se parece, no es el movimiento del carro
        boolean ok = best > (ready ? 0.35 : samples() > 120 ? 0.42 : 0.55) && len > G * 0.5 && len < G * 1.5;
        if (ok) {
            double[] s = sum[bl];
            float b = 0;
            for (int i = 0; i < 3; i++) f[i] = (float) (bw[i] / len * G);
            for (int i = 0; i < 3; i++) b += (float) (f[i] * s[1 + i] / s[0]);
            if (!ready || bl != lag) bias = b - (float) (s[4] / s[0]);
            lag = bl;
        }
        ready = ok;
    }

    private static boolean solve(double[][] m, double[] w) {
        for (int i = 0; i < 3; i++) {
            int p = i;
            for (int r = i + 1; r < 3; r++) if (Math.abs(m[r][i]) > Math.abs(m[p][i])) p = r;
            double[] t = m[i]; m[i] = m[p]; m[p] = t;
            if (Math.abs(m[i][i]) < 1e-9) return false;
            for (int r = 0; r < 3; r++) if (r != i) { double q = m[r][i] / m[i][i]; for (int c = i; c < 4; c++) m[r][c] -= q * m[i][c]; }
        }
        for (int i = 0; i < 3; i++) w[i] = m[i][3] / m[i][i];
        return true;
    }

    private final float[] slow = new float[3];
    private long slowAt;
    private float tilt;

    /** Empuje hacia la derecha, en m/s² (doblar a la derecha es +); NaN mientras no se sepa cuál es adelante. */
    float side(long now) {
        if (!ready || now - at > 500) return Float.NaN;
        boolean first = slowAt == 0;
        float dt = Math.min(1000, now - slowAt), q = first ? 1 : 1 - (float) Math.exp(-dt / 20000);
        slowAt = now;
        for (int i = 0; i < 3; i++) slow[i] += (lp[i] - slow[i]) * q;               // la gravedad
        float n = (float) Math.sqrt(slow[0] * slow[0] + slow[1] * slow[1] + slow[2] * slow[2]);
        if (n < 5) return Float.NaN;
        float x = (f[1] * slow[2] - f[2] * slow[1]) / G / n, y = (f[2] * slow[0] - f[0] * slow[2]) / G / n, z = (f[0] * slow[1] - f[1] * slow[0]) / G / n;     // adelante × arriba
        float a = x * lp[0] + y * lp[1] + z * lp[2];
        tilt += (a - tilt) * (first ? 1 : 1 - (float) Math.exp(-dt / 30000));
        return a - tilt;
    }

    /** Las cuentas a medio hacer: cada recorrido sigue aprendiendo donde quedó el anterior. */
    String progress() {
        StringBuilder b = new StringBuilder();
        for (double[] s : sum) for (double x : s) b.append((float) x).append(' ');
        return b.toString();
    }

    void progress(String v) {
        try {
            String[] q = v.trim().split(" ");
            if (q.length != LAGS * 15) return;
            for (int l = 0; l < LAGS; l++) for (int i = 0; i < 15; i++) sum[l][i] = Float.parseFloat(q[l * 15 + i]);
        } catch (Throwable ignored) { for (double[] s : sum) java.util.Arrays.fill(s, 0); }
    }

    /** Lo aprendido, para no empezar de cero cada vez que arranca la pantalla. */
    String save() { return ready ? f[0] + " " + f[1] + " " + f[2] + " " + bias + " " + lag : ""; }

    void load(String v) {
        try {
            String[] q = v.split(" ");
            if (q.length != 5) return;
            for (int i = 0; i < 3; i++) f[i] = Float.parseFloat(q[i]);
            bias = Float.parseFloat(q[3]);
            lag = Math.max(0, Math.min(LAGS - 1, Integer.parseInt(q[4])));
            ready = !Float.isNaN(f[0] + f[1] + f[2] + bias);
        } catch (Throwable ignored) { ready = false; }
    }

    /** Aceleración hacia adelante ahora, en mph por segundo; NaN mientras no se sepa. */
    float accel(long now) {
        if (!ready || now - at > 500) return Float.NaN;
        return f[0] * lp[0] + f[1] * lp[1] + f[2] * lp[2] - bias;
    }
}
