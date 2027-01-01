package com.stradaos.launcher;

/**
 * Hacia dónde van giradas las ruedas de adelante, en grados (derecha +). La caja CAN solo manda el ángulo del volante en
 * reversa; andando hacia adelante se ESTIMA: del giroscopio de la pantalla (cuánto gira el carro) y la velocidad, o si no
 * tiene, del empuje de lado del acelerómetro ({@link Motion}), o del rumbo del GPS. Java puro, para poder probarlo.
 */
final class Turn {
    static final float BASE = 2.83f, LOCK = 34, RATIO = 11.8f;      // batalla (m), tope de las ruedas y vueltas del volante por grado de rueda

    private final float[] up = new float[3];
    private boolean any, gyro;
    private long at, gyroAt, stillAt = -1;
    private float yaw, bias, rate, heading = Float.NaN;             // rad/s, izquierda +
    private long headAt;
    private float shown, curve;
    private long last;
    /** -1 si en este carro el ángulo del volante llega al revés; se comprueba solo, con el giroscopio, en reversa. */
    int sign = 1;
    private int votes;

    boolean hasGyro() { return gyro; }

    void accel(long now, float x, float y, float z) {
        float q = !any ? 1 : 1 - (float) Math.exp(-Math.min(1000, now - at) / 1500.0);
        up[0] += (x - up[0]) * q; up[1] += (y - up[1]) * q; up[2] += (z - up[2]) * q;
        any = true; at = now;
    }

    void gyro(long now, float x, float y, float z) {
        float n = (float) Math.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2]);
        if (n < 5) return;
        float w = (x * up[0] + y * up[1] + z * up[2]) / n, q = !gyro ? 1 : 1 - (float) Math.exp(-Math.min(500, now - gyroAt) / 120.0);
        yaw += (w - yaw) * q;
        gyro = true; gyroAt = now;
    }

    /** Rumbo del GPS en grados, o NaN. */
    void gps(long now, float mph, float bearing) {
        if (Float.isNaN(bearing) || mph < 5) { heading = Float.NaN; rate = 0; return; }
        if (!Float.isNaN(heading) && now - headAt > 300 && now - headAt < 2500) {
            float d = (bearing - heading + 540) % 360 - 180;
            rate = (float) Math.toRadians(-d) * 1000 / (now - headAt);
        } else if (!Float.isNaN(heading) && now - headAt <= 300) return;
        heading = bearing; headAt = now;
    }

    /** Curvatura del camino (1/m, derecha +) de la última cuenta. */
    float curve() { return curve; }

    /**
     * mph de ahora; wheel = ángulo del volante que mandó la caja (izquierda +) o NaN; reverse = va en reversa; side = empuje
     * hacia la derecha en m/s² o NaN.
     */
    float tick(long now, float mph, boolean reverse, float wheel, float side) {
        float v = Float.isNaN(mph) ? 0 : mph * 0.44704f, goal = 0, k = 0;
        boolean turning = gyro && now - gyroAt < 500;
        if (v < 0.15f && !reverse) {
            if (stillAt < 0) stillAt = now;
            if (turning && now - stillAt > 1500) bias += (yaw - bias) * 0.03f;      // quieto: lo que marque es error del sensor
        } else stillAt = -1;
        if (reverse) {
            if (!Float.isNaN(wheel)) {
                goal = -sign * wheel / RATIO;
                // hacia atrás con el volante a la izquierda, el carro gira a la derecha: si pasa lo contrario muchas veces, llega al revés
                if (turning && v > 0.6f && Math.abs(wheel) > 90 && Math.abs(yaw - bias) > 0.05f) {
                    votes += (yaw - bias) * wheel * sign < 0 ? 1 : -1;
                    if (votes < -25) { sign = -sign; votes = 0; } else if (votes > 50) votes = 50;
                }
            }
        } else if (v > 1.2f) {
            if (turning) k = -(yaw - bias) / v;
            else if (!Float.isNaN(side) && v > 4) k = side / (v * v);
            else if (now - headAt < 2500) k = -rate / v;
            goal = (float) Math.toDegrees(Math.atan(BASE * k));
        }
        goal = Math.max(-LOCK, Math.min(LOCK, goal));
        float q = last == 0 ? 1 : 1 - (float) Math.exp(-Math.min(500, now - last) / 180.0);
        last = now;
        shown += (goal - shown) * q;
        curve += (k - curve) * q;
        return shown;
    }
}
