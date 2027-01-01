package com.stradaos.launcher;

import java.util.Calendar;

/**
 * Cuándo mostrar el resumen del recorrido y con qué compararlo. Java puro, para poder probarlo (ver ArrivalTest).
 *
 * <p>El carro no avisa que se apagó, así que «llegar» es abrir la puerta del conductor, detenido, después de haber andado.
 * Si la pantalla se apagó antes de poder mostrarlo, sale la próxima vez que arranque. Cada recorrido se muestra una vez; si
 * sigue después de una parada, vuelve a salir con el total.</p>
 */
final class Arrival {
    static final int NO = 0, ARRIVED = 1, LAST = 2;
    /** Menos que esto (km) no vale un resumen; y lo que hay que andar para volver a mostrar el mismo recorrido. */
    static final double MIN_KM = 0.8, MORE_KM = 0.5;
    /** Parado más de esto ya no es «Llegaste». */
    static final long LATE = 10 * 60000L;
    /** Al arrancar StradaOS: si el último movimiento fue hace menos, el recorrido puede seguir. */
    static final long RESTART = 3 * 60000L;

    long shownId = -1;
    double shownKm;
    private int was;

    private boolean pending(Trips t) {
        Trips.Drive d = t.last();
        if (d == null) return false;
        double km = d.total().km;
        return km >= MIN_KM && (d.id != shownId || km - shownKm >= MORE_KM);
    }

    private static boolean still(float kmh) { return !(kmh >= 3); }     // sin GPS (en el garaje) también es quieto: nadie abre la puerta andando

    /** Se llama seguido, con las puertas de ahora (bit 1 = conductor). */
    int doors(Trips t, long wall, float kmh, int doors) {
        boolean opened = (doors & 1) != 0 && (was & 1) == 0;
        was = doors;
        if (!opened || !still(kmh) || !pending(t)) return NO;
        return wall - t.last().to <= LATE ? ARRIVED : LAST;
    }

    /** Al arrancar: el último recorrido, si no se alcanzó a mostrar. */
    int start(Trips t, long wall, float kmh) {
        return still(kmh) && pending(t) && wall - t.last().to > RESTART ? LAST : NO;
    }

    void shown(Trips t) { Trips.Drive d = t.last(); if (d != null) { shownId = d.id; shownKm = d.total().km; } }

    /** Recorridos inventados, solo para ver el resumen en las capturas. */
    static Trips demo(long wall) {
        Trips t = new Trips();
        double[][] d = {{31, 5.2, 2400}, {18, 5.6, 1500}, {22.8, 4.4, 1935}};
        for (int i = 0; i < d.length; i++) {
            Trips.Drive r = new Trips.Drive();
            r.id = i + 1; r.to = wall - (d.length - 1 - i) * 3600000L; r.from = r.to - (long) (d[i][2] * 1000); r.start = t.now.copy();
            t.now.km += d[i][0]; t.now.fuelKm += d[i][0]; t.now.timeKm += d[i][0]; t.now.litres += d[i][0] * d[i][1] / 100; t.now.sec += d[i][2];
            t.now.st[0] += d[i][2] * 0.50; t.now.st[1] += d[i][2] * 0.14; t.now.st[2] += d[i][2] * 0.12; t.now.st[3] += d[i][2] * 0.10; t.now.st[4] += d[i][2] * 0.14;
            r.end = t.now.copy(); t.drives.add(r);
        }
        return t;
    }

    /** El consumo del resto del mes en L/100 km, sin este recorrido; NaN si hay menos de 10 km para comparar. */
    static double month(Trips t, long wall) {
        Trips.Drive d = t.last();
        if (d == null) return Double.NaN;
        Trips.Sum r = t.view(Trips.MONTH, wall).minus(d.total());
        return r.fuelKm >= 10 ? r.avg() : Double.NaN;
    }

    /** ¿Es el que menos gastó del mes? Entre recorridos de 3 km o más, y con al menos otros dos. */
    static boolean best(Trips t, long wall) {
        Trips.Drive d = t.last();
        if (d == null) return false;
        Trips.Sum s = d.total();
        if (s.fuelKm < 3 || Double.isNaN(s.avg())) return false;
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(wall);
        int others = 0;
        for (Trips.Drive o : t.drives) {
            if (o == d) continue;
            b.setTimeInMillis(o.from);
            if (a.get(Calendar.MONTH) != b.get(Calendar.MONTH) || a.get(Calendar.YEAR) != b.get(Calendar.YEAR)) continue;
            Trips.Sum x = o.total();
            if (x.fuelKm < 3 || Double.isNaN(x.avg())) continue;
            if (x.avg() <= s.avg()) return false;
            others++;
        }
        return others >= 2;
    }
}
