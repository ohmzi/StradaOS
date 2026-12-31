package com.stradaos.launcher;

import java.util.Calendar;

/** Los números del año, sacados del computador de viaje. Java puro (ver ExtrasTest). Todo en métricas. */
final class YearStats {
    int year, drives, months, bestMonth = -1;
    /** Desde cuándo hay datos ese año: la pantalla no sabe de antes. */
    long since;
    final Trips.Sum all = new Trips.Sum();
    final Trips.Sum[] month = new Trips.Sum[12];
    Trips.Drive longest;

    static YearStats of(Trips t, int year) {
        YearStats y = new YearStats();
        y.year = year;
        for (int i = 0; i < 12; i++) y.month[i] = new Trips.Sum();
        Calendar c = Calendar.getInstance();
        for (Trips.Drive d : t.drives) {
            c.setTimeInMillis(d.from);
            if (c.get(Calendar.YEAR) != year) continue;
            Trips.Sum s = d.total();
            if (s.km < 0.3) continue;
            if (y.drives++ == 0) y.since = d.from;
            y.all.add(s, 1);
            y.month[c.get(Calendar.MONTH)].add(s, 1);
            if (y.longest == null || s.km > y.longest.total().km) y.longest = d;
        }
        for (int i = 0; i < 12; i++) {
            if (y.month[i].km <= 0) continue;
            y.months++;
            double a = y.month[i].avg();
            if (y.month[i].fuelKm >= 30 && !Double.isNaN(a) && (y.bestMonth < 0 || a < y.month[y.bestMonth].avg())) y.bestMonth = i;
        }
        return y;
    }

    /** ¿Hay de qué hablar? */
    boolean enough() { return drives >= 5 && all.km >= 40; }

    /** Días desde el primer recorrido hasta wall (o el fin del año), para el promedio diario. */
    int days(long wall) {
        Calendar c = Calendar.getInstance();
        c.clear(); c.set(year + 1, Calendar.JANUARY, 1);
        return (int) Math.max(1, Math.round((Math.min(wall, c.getTimeInMillis()) - since) / 86400000.0));
    }

    /** El año que toca mostrar: el que termina, desde el 26 de diciembre, o el que terminó, hasta el 10 de enero; 0 = ninguno. */
    static int season(long wall) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(wall);
        int m = c.get(Calendar.MONTH), d = c.get(Calendar.DAY_OF_MONTH), y = c.get(Calendar.YEAR);
        return m == Calendar.DECEMBER && d >= 26 ? y : m == Calendar.JANUARY && d <= 10 ? y - 1 : 0;
    }
}
