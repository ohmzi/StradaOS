package com.stradaos.launcher;

/**
 * Flujo de energía de un híbrido, ESTIMADO con la aguja del consumo instantáneo ({@link Mtc.Car#eco}), la velocidad y,
 * si la pantalla tiene acelerómetro, el movimiento ({@link Motion}). La caja CAN no manda el flujo real. Java puro, para
 * poder probarlo con un recorrido grabado.
 *
 * <p>La aguja se mueve siempre al mismo paso (10 por segundo), así que su valor llega hasta 4 s tarde, pero hacia dónde va
 * se sabe en décimas de segundo: baja = se empezó a gastar gasolina; sube rápido = se soltó el acelerador. El GPS da una
 * lectura por segundo y confirma.</p>
 *
 * <p>Cómo reparte la fuerza este sistema (visto cuadro por cuadro en dos videos del tablero, 7 minutos, de un Accord híbrido
 * 2020, drives/drive-3 y drive-4): con el motor de gasolina encendido, si se le pide mucho ayuda la batería
 * ({@link #HYBRID}); si se afloja, lo que sobra la carga ({@link #ENGINE_CHARGE}); en el medio, y despacio, el motor solo
 * ({@link #ENGINE}).</p>
 */
final class Flow {
    static final int UNKNOWN = 0, STOPPED = 1, BATTERY = 2, HYBRID = 3, CHARGING = 4, ENGINE = 5, ENGINE_CHARGE = 6;
    /** Sin reparto que estimar: {@link #COAST} solo en los de gasolina; {@link #MOVING}, un híbrido del que no se sabe qué lo mueve. */
    static final int COAST = 7, MOVING = 8;
    private static final double MI = 1.609344;
    /** Un estado nuevo se muestra cuando dura esto, para que no parpadee; entre los dos que gastan gasolina, más. */
    private static final long HOLD = 50, HOLD_FUEL = 300;
    /** Al soltar el acelerador se supone que carga; si en este tiempo el GPS no ve que frena, ya no. */
    private static final long LIFT = 1200;

    /** El motor arranca porque se le pidió fuerza: al principio ayuda la batería, aunque el GPS todavía no vea la acelerada. */
    private static final long KICK = 1800;

    private static final int LIFTV = 30;
    private static final float SLOW = 14, PULL = 1.6f, KW = 12, FEEL_ON = -1.8f, FEEL_OFF = -0.7f;

    private static final int N = 64;
    private final long[] t = new long[N];
    private final int[] eco = new int[N];
    private int n, head;
    // lecturas del GPS (una por segundo), no las repetidas
    private static final int F = 16;
    private final long[] ft = new long[F];
    private final float[] fv = new float[F];
    private int fn;
    private int shown = UNKNOWN, cand = UNKNOWN;
    private long since, liftAt = -LIFT, burnAt = -KICK;
    private boolean burning;

    int state() { return shown; }

    int tick(long now, float kmh, int needle) { return tick(now, kmh, needle, Float.NaN); }

    /**
     * Se llama unas 10 veces por segundo. kmh = NaN sin GPS; needle de 0 a 40, o -1 sin datos; accel = aceleración hacia
     * adelante en mph por segundo según el acelerómetro, o NaN. Devuelve el estado que se muestra.
     */
    int tick(long now, float kmh, int needle, float accel) {
        if (n > 0 && now - t[(head + N - 1) % N] > 3000) { n = 0; fn = 0; }     // venía de una pausa: lo de antes no sirve
        t[head] = now; eco[head] = needle;
        head = (head + 1) % N;
        if (n < N) n++;
        float v = (float) (kmh / MI);
        if (Float.isNaN(v)) fn = 0;
        else if (fn == 0 || v != fv[fn - 1] || now - ft[fn - 1] >= 1200) {
            if (fn == F) { System.arraycopy(ft, 1, ft, 0, F - 1); System.arraycopy(fv, 1, fv, 0, F - 1); fn--; }
            ft[fn] = now; fv[fn++] = v;
        }
        int s = raw(now, v, needle, accel);
        if (s != cand) { cand = s; since = now; }
        boolean fuel = burns(cand) && burns(shown);
        if (cand != shown && (shown == UNKNOWN || now - since >= (fuel ? HOLD_FUEL : HOLD))) shown = cand;
        return shown;
    }

    /**
     * Sin reparto de fuerza: un carro de gasolina (gas), o un híbrido cuya caja no manda la aguja del consumo. Un carro de
     * gasolina siempre anda con el motor; con la aguja llena (si la hay) va sin acelerar.
     */
    int plain(float kmh, int needle, boolean gas) {
        n = 0; fn = 0; cand = UNKNOWN;                       // si después se elige híbrido, empieza limpio
        if (Float.isNaN(kmh)) shown = UNKNOWN;
        else if (kmh < 1.6f) shown = STOPPED;
        else if (!gas) shown = MOVING;
        else shown = needle >= (shown == COAST ? 36 : 40) ? COAST : ENGINE;
        return shown;
    }

    /** Lo que se suma en el computador de viaje: sin reparto no hay «tanto por ciento con batería». */
    static int forTrips(int s, boolean split) { return split || s == STOPPED ? s : UNKNOWN; }

    /** Cuánto se movió la aguja en los últimos ms; 0 si no hay lecturas de todo ese tiempo. */
    private int moved(long now, long ms) {
        int last = eco[(head + N - 1) % N];
        for (int i = 1; i <= n; i++) {
            int j = (head + N - i) % N;
            if (eco[j] < 0) return 0;
            if (now - t[j] >= ms) return last - eco[j];
        }
        return 0;
    }

    /** mph por segundo entre la última lectura del GPS y la de un segundo antes. */
    private float gps() {
        for (int i = fn - 2; i >= 0; i--) {
            long d = ft[fn - 1] - ft[i];
            if (d >= 800) return d > 2500 ? 0 : (fv[fn - 1] - fv[i]) * 1000 / d;
        }
        return 0;
    }

    private static boolean burns(int s) { return s == HYBRID || s == ENGINE || s == ENGINE_CHARGE; }

    /** Potencia que piden las ruedas (kW) para un sedán de 1650 kg a esa velocidad (mph) y con esa aceleración (mph/s). */
    static float demand(float v, float a) {
        float w = v * 0.44704f;
        return (1730 * a * 0.44704f + 146 + 0.40f * w * w) * w / 1000;
    }

    private int raw(long now, float v, int g, float accel) {
        if (Float.isNaN(v) || g < 0) return UNKNOWN;
        boolean feel = !Float.isNaN(accel);
        float a = feel ? accel : gps();
        if (v < 1) return feel && a > 1 ? BATTERY : STOPPED;            // el GPS tarda en ver que arrancó
        boolean up = moved(now, 700) >= 6, down = moved(now, 200) <= -1 && g < 40;
        // en carretera, aflojar un poco no apaga el motor: tiene que subir más tiempo
        boolean lift = up && (v < LIFTV || moved(now, 1200) >= 11);
        if (lift && v > 8) { if (now - liftAt >= LIFT || shown != CHARGING) liftAt = now; } else if (down) liftAt = -LIFT;
        boolean b = down || g < 36 && !up;
        if (b && !burning) burnAt = now;
        burning = b;
        if (down && v > 8 && !(feel && a < -0.8f)) return fuel(now, v, feel ? a : Math.max(a, 0), feel);
        // con el motor encendido, bajar un poco de velocidad todavía es «mueve y carga»
        if (a < (shown == CHARGING ? (feel ? -0.3f : 0f) : g < 36 && !up ? (feel ? FEEL_ON : -0.9f) : feel ? FEEL_OFF : -0.7f)) return CHARGING;
        if (!feel && now - liftAt < LIFT) return CHARGING;
        if (up && !lift && a > -0.5f) return fuel(now, v, Math.min(a, 1), feel);
        if (g >= 36 || up) return demand(v, a) > KW && a > 1.2f && !up ? HYBRID : BATTERY;      // la aguja todavía no baja
        return fuel(now, v, a, feel);
    }

    /** Con el motor de gasolina encendido, quién más trabaja. Lo que ya se muestra tiene un poco de ventaja. */
    private int fuel(long now, float v, float a, boolean feel) {
        float k = shown == HYBRID ? -0.25f : shown == ENGINE_CHARGE ? 0.25f : 0;
        if (!feel && v >= SLOW && now - burnAt < KICK && a > -0.5f) return HYBRID;
        if (v < SLOW) return a > 1.8f + k ? HYBRID : ENGINE;
        // de ahí en adelante la velocidad no importa, solo cuánto se le pide
        return a > PULL + 0.15f + k ? HYBRID : a > PULL - 0.15f + k ? ENGINE : ENGINE_CHARGE;
    }

    static String title(int s) {
        switch (s) {
            case STOPPED: return "Detenido";
            case BATTERY: return "La batería mueve el carro";
            case HYBRID: return "Motor y batería";
            case CHARGING: return "Frenar carga la batería";
            case ENGINE: return "El motor mueve las ruedas";
            case ENGINE_CHARGE: return "El motor mueve y carga";
            case COAST: return "Sin acelerar";
            case MOVING: return "Va andando";
            default: return "Esperando datos";
        }
    }

    /** split: híbrido con el reparto estimado. Lo de la batería no se dice de los demás. */
    static String detail(int s, boolean split) {
        if (!split && s != UNKNOWN) return s == COAST ? "Casi sin gastar gasolina" : "";
        switch (s) {
            case STOPPED: return "El motor puede encenderse solo";
            case BATTERY: return "Sin gastar gasolina";
            case HYBRID: return "Los dos trabajan juntos para acelerar";
            case CHARGING: return "Las ruedas devuelven energía a la batería";
            case ENGINE: return "La batería descansa";
            case ENGINE_CHARGE: return "Lo que le sobra va a la batería";
            default: return "Necesita la señal del GPS y que el carro se mueva";
        }
    }
}
