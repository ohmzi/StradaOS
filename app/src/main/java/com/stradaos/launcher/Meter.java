package com.stradaos.launcher;

/**
 * Distancia y consumo de un carro cuya caja CAN no los manda (o no se sabe leer): se suman la velocidad (GPS u OBD) y los
 * litros por hora del escáner OBD, y salen como los daría el carro, para {@link Trips}. Java puro (ver VehicleTest).
 */
final class Meter {
    /** Más despacio que esto el GPS quieto también «anda». */
    private static final float STILL = 2;
    /** Un hueco más largo entre lecturas no se rellena. */
    private static final long HOLE = 2000;

    /** Kilómetros desde que se abrió StradaOS, y L/100 km desde que se sabe el gasto (NaN = no se sabe). */
    double trip, avg = Double.NaN;
    private double base, litres;
    private long last;

    /** kmh y lph (litros por hora): NaN sin datos. */
    void tick(long now, float kmh, float lph) {
        long dt = last == 0 ? 0 : now - last;
        last = now;
        if (dt < 0 || dt > HOLE) dt = 0;
        if (kmh >= STILL) trip += kmh * dt / 3600000.0;
        if (Float.isNaN(lph)) { base = trip; litres = 0; }          // un tramo sin el gasto no entra en el promedio
        else litres += lph * dt / 3600000.0;
        avg = trip > base ? litres / (trip - base) * 100 : Double.NaN;
    }
}
