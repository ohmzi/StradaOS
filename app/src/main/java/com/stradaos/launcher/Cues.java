package com.stradaos.launcher;

/** Cuándo suena cada cosa. Java puro, para poder probarlo (ver CuesTest). Lo que suena está en {@link Sounds}. */
final class Cues {
    private Cues() { }

    /** Qué puertas se acaban de abrir y cerrar. Bits como en {@link Mtc.Car#doors}. */
    static final class Doors {
        int opened, closed;
        private int was = -1;

        /** known = false: la caja todavía no dijo nada de las puertas. Lo primero que dice no es un cambio: así estaban. */
        boolean tick(boolean known, int doors) {
            opened = closed = 0;
            if (!known) { was = -1; return false; }
            if (was >= 0) { opened = doors & ~was; closed = was & ~doors; }
            was = doors;
            return (opened | closed) != 0;
        }
    }

    static final int NONE = 0, AHEAD = 1, NOW = 2;

    /** Los giros de Google Maps: su notificación solo trae la calle y cuánto falta. Las distancias, como las de la voz de {@link Nav}. */
    static final class Turns {
        private String road;
        private double far, last;
        private boolean ahead, now;

        int tick(String road, double meters) {
            if (!(meters >= 0)) return NONE;                               // «Recalculando…»
            // otro giro: cambió la calle, o la distancia volvió a crecer (dos giros seguidos hacia la misma)
            if (!road.equals(this.road) || meters > last + 100) { this.road = road; far = meters; ahead = now = false; }
            last = meters; far = Math.max(far, meters);
            if (meters <= 50 && !now) { now = ahead = true; return NOW; }
            if (meters <= 160 && far > 240 && !ahead) { ahead = true; return AHEAD; }
            return NONE;
        }

        void clear() { road = null; }
    }

    /** «500 ft», «0.3 mi», «1,2 km», «1,000 ft» en metros; NaN si no se entiende. */
    static double meters(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d[\\d.,]*)\\s*(\\p{L}+)").matcher(s == null ? "" : s.trim());
        if (!m.find()) return Double.NaN;
        String u = m.group(2).toLowerCase(java.util.Locale.ROOT), n = m.group(1);
        double k = u.equals("ft") || u.equals("pies") ? 0.3048 : u.equals("yd") ? 0.9144 : u.equals("mi") ? 1609.344 : u.equals("m") || u.equals("м") ? 1 : u.equals("km") || u.equals("км") ? 1000 : Double.NaN;
        // en pies, yardas y metros no hay decimales: el punto o la coma separan los miles
        n = k < 2 ? n.replaceAll("[.,]", "") : n.replace(',', '.');
        try { return Double.parseDouble(n) * k; } catch (NumberFormatException e) { return Double.NaN; }
    }
}
