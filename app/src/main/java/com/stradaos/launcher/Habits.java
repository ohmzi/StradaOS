package com.stradaos.launcher;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * A dónde sueles ir y cuándo, aprendido de tus propios recorridos. Vive en un archivo de esta pantalla y no se envía a nadie.
 * Java puro (ver ExtrasTest). Una línea por recorrido: número, salida (hora, lat, lon), llegada (hora, lat, lon).
 */
final class Habits {
    static final int MAX = 500;
    /** Dos lugares a menos de esto (m) son el mismo: casi nunca se parquea en el mismo punto. */
    static final double SAME = 260;
    static final class Trip { long id, dep, arr; double la, lo, tla, tlo; }
    static final class Guess { double lat, lon; int times; double share; }

    final List<Trip> trips = new ArrayList<Trip>();
    boolean dirty;

    /** El recorrido id va por aquí. La primera vez es la salida; las demás, hasta dónde ha llegado. */
    void at(long id, long wall, double la, double lo) {
        Trip t = trips.isEmpty() ? null : trips.get(trips.size() - 1);
        if (t == null || t.id != id) {
            t = new Trip(); t.id = id; t.dep = wall; t.la = la; t.lo = lo;
            // sale de donde se quedó el anterior: el GPS tarda en llegar y el primer punto puede ser ya en la avenida
            Trip p = trips.isEmpty() ? null : trips.get(trips.size() - 1);
            if (p != null && dist(p.tla, p.tlo, la, lo) < 1500) { t.la = p.tla; t.lo = p.tlo; }
            trips.add(t);
            while (trips.size() > MAX) trips.remove(0);
        }
        t.arr = wall; t.tla = la; t.tlo = lo;
        dirty = true;
    }

    /** El destino más probable saliendo de aquí a esta hora, o null si no hay una costumbre clara. */
    Guess guess(double la, double lo, long wall) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(wall);
        int now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        boolean rest = weekend(c);
        List<Guess> l = new ArrayList<Guess>();
        double all = 0;
        for (Trip t : trips) {
            if (wall - t.dep < 0 || wall - t.dep > 120 * 86400000L || dist(t.la, t.lo, la, lo) > SAME || dist(t.la, t.lo, t.tla, t.tlo) < 600) continue;
            c.setTimeInMillis(t.dep);
            int m = Math.abs(c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) - now);
            if (weekend(c) != rest || Math.min(m, 1440 - m) > 75) continue;
            all++;
            Guess g = null;
            for (Guess x : l) if (dist(x.lat, x.lon, t.tla, t.tlo) < SAME) g = x;
            if (g == null) { g = new Guess(); l.add(g); }
            g.lat = t.tla; g.lon = t.tlo; g.times++;           // el lugar más reciente
        }
        Guess best = null;
        for (Guess g : l) if (best == null || g.times > best.times) best = g;
        if (best == null || best.times < 3 || best.times / all < 0.5) return null;
        best.share = best.times / all;
        return best;
    }

    private static boolean weekend(Calendar c) { int d = c.get(Calendar.DAY_OF_WEEK); return d == Calendar.SATURDAY || d == Calendar.SUNDAY; }

    static double dist(double a, double b, double c, double d) { double y = (c - a) * 111320, x = (d - b) * 111320 * Math.cos(Math.toRadians((a + c) / 2)); return Math.sqrt(x * x + y * y); }

    void load(File f) {
        trips.clear();
        try {
            BufferedReader r = new BufferedReader(new FileReader(f));
            try {
                for (String s; (s = r.readLine()) != null; ) {
                    String[] q = s.split(" ");
                    if (q.length != 8 || !"t".equals(q[0])) continue;
                    try {
                        Trip t = new Trip();
                        t.id = Long.parseLong(q[1]); t.dep = Long.parseLong(q[2]); t.la = Double.parseDouble(q[3]); t.lo = Double.parseDouble(q[4]);
                        t.arr = Long.parseLong(q[5]); t.tla = Double.parseDouble(q[6]); t.tlo = Double.parseDouble(q[7]);
                        trips.add(t);
                    } catch (NumberFormatException e) { /* línea cortada a medias */ }
                }
            } finally { r.close(); }
        } catch (java.io.IOException e) { /* todavía no hay */ }
    }

    String text() {
        StringBuilder b = new StringBuilder();
        for (Trip t : trips) b.append("t ").append(t.id).append(' ').append(t.dep).append(' ').append(r(t.la)).append(' ').append(r(t.lo)).append(' ').append(t.arr).append(' ').append(r(t.tla)).append(' ').append(r(t.tlo)).append('\n');
        dirty = false;
        return b.toString();
    }

    private static double r(double v) { return Math.round(v * 1e5) / 1e5; }

    /** Escribe aparte y cambia el nombre: si se corta la corriente queda el anterior. */
    static void write(File f, String s) throws java.io.IOException {
        File t = new File(f.getPath() + ".tmp");
        FileWriter w = new FileWriter(t);
        try { w.write(s); } finally { w.close(); }
        if (!t.renameTo(f)) { f.delete(); if (!t.renameTo(f)) throw new java.io.IOException("no se pudo guardar"); }
    }
}
