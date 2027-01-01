package com.stradaos.launcher;

import java.util.Calendar;

/** Recorridos inventados para las capturas y las pruebas (solo se llega aquí con los ganchos de la versión de prueba). */
final class Demo {
    private Demo() { }

    /** Un año entero, casi todos los días. */
    static Trips year(int year) {
        Trips t = new Trips();
        double[] mpg = {43.9, 42.8, 45.6, 48.9, 51.2, 49.7, 47.1, 46.5, 48.8, 49.4, 46.0, 43.2};
        Calendar c = Calendar.getInstance();
        c.clear(); c.set(year, Calendar.JANUARY, 2, 7, 40, 0);
        for (int i = 0; c.get(Calendar.YEAR) == year; i++) {
            Trips.Drive d = new Trips.Drive();
            double km = i == 240 ? 344 : 20 + i * 37 % 31, sec = km / (i == 240 ? 89 : 46) * 3600, l100 = 235.215 / mpg[c.get(Calendar.MONTH)];
            d.id = i + 1; d.from = c.getTimeInMillis(); d.to = d.from + (long) (sec * 1000); d.start = t.now.copy();
            Trips.Sum s = t.now;
            s.km += km; s.fuelKm += km; s.timeKm += km; s.litres += km * l100 / 100; s.sec += sec;
            s.st[0] += sec * 0.37; s.st[1] += sec * 0.25; s.st[2] += sec * 0.16; s.st[3] += sec * 0.12; s.st[4] += sec * 0.10;
            d.end = s.copy(); t.drives.add(d);
            c.add(Calendar.HOUR, i % 2 == 0 ? 10 : 38 - i % 5);
        }
        return t;
    }
}
