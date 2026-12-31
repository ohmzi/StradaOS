package com.stradaos.launcher;

import java.util.List;

/** ¿Alcanza la gasolina para esta ruta? Con la autonomía que da el carro. Java puro (ver ExtrasTest). Todo en km. */
final class FuelPlan {
    static final class Station { double lat, lon, at, off; String name; }        // at: a qué altura de la ruta; off: cuánto se aparta

    double range, route, left;      // left: lo que quedaría al llegar (negativo: lo que falta)
    /** Alcanza con el margen pedido. */
    boolean ok;
    Station stop;

    /** ¿Hace falta buscar gasolineras? */
    static boolean tight(double range, double route, double margin) {
        if (!(range > 0) || !(route > 0) || margin <= 0) return false;
        double left = range - route;
        return left < margin && (route > 16 || left < 16);         // ir aquí cerca con el tanque bajo no interrumpe: se dice en un renglón
    }

    static FuelPlan of(double range, double route, double margin, List<Station> l) {
        FuelPlan p = new FuelPlan();
        p.range = range; p.route = route; p.left = range - route;
        p.ok = !tight(range, route, margin);
        if (p.ok || l == null) return p;
        // con un colchón para llegar a la gasolinera: la autonomía del carro es una estimación
        double reach = Math.min(route, range - Math.max(8, range * 0.12)), best = 1e9;
        for (Station s : l) {
            if (s.at + s.off > reach) continue;
            // mejor cerca de la ruta y más bien tarde (cabe más gasolina), pero no al límite
            double late = reach <= 0 ? 0 : s.at / reach, cost = s.off * 6 + Math.abs(late - 0.7) * 10;
            if (cost < best) { best = cost; p.stop = s; }
        }
        return p;
    }

    /** Pone a cada gasolinera su lugar en la ruta y quita las que se apartan más de max km. pts: lat, lon, lat, lon… */
    static void along(double[] pts, List<Station> l, double max) {
        for (int k = l.size() - 1; k >= 0; k--) {
            Station s = l.get(k);
            double run = 0, d = 1e9, at = 0, kx = 111.32 * Math.cos(Math.toRadians(s.lat)), ky = 111.32;
            for (int i = 0; i + 3 < pts.length; i += 2) {
                double ax = (pts[i + 1] - s.lon) * kx, ay = (pts[i] - s.lat) * ky, bx = (pts[i + 3] - s.lon) * kx, by = (pts[i + 2] - s.lat) * ky;
                double vx = bx - ax, vy = by - ay, n = vx * vx + vy * vy, u = n < 1e-12 ? 0 : Math.max(0, Math.min(1, -(ax * vx + ay * vy) / n));
                double q = Math.hypot(ax + vx * u, ay + vy * u), len = Math.sqrt(n);
                if (q < d) { d = q; at = run + len * u; }
                run += len;
            }
            if (d > max) l.remove(k); else { s.at = at; s.off = d; }
        }
    }
}
