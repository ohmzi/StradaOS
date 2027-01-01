package com.stradaos.launcher;

/** Puerta abierta andando: 0 nada, 1 aviso, 2 urgente. Java puro (ver ExtrasTest). Puertas como en {@link Mtc.Car#doors}. */
final class DoorWarn {
    static final int NONE = 0, SLOW = 1, FAST = 2;
    /** Millas por hora en que empieza cada nivel; para bajar hay que ir un poco más lento, y así no va y viene. */
    static final float START = 3, URGENT = 10;
    private static final int CABIN = 1 | 2 | 4 | 8;
    int level;
    /** true un momento después de cerrar todo, si hubo aviso. */
    boolean fine;
    /** Hay que sonar ahora (lo borra quien suena). */
    boolean chime;
    private long moving = -1, still = -1, fineAt = -1, rang = -1;

    /** now en ms; mph = NaN sin velocidad. */
    int tick(long now, int doors, float mph) {
        float v = mph >= 0 ? mph : 0;
        if (fine && now - fineAt > 2600) fine = false;
        if (doors == 0) {
            if (level != NONE) { fine = true; fineAt = now; }
            level = NONE; moving = still = -1;
            return level;
        }
        fine = false;
        moving = v >= START ? moving < 0 ? now : moving : -1;
        still = v < 1 ? still < 0 ? now : still : -1;
        int was = level;
        // un salto del GPS quieto en el garaje no avisa: tiene que andar más de un segundo
        if (level == NONE) { if (moving >= 0 && now - moving >= 1200) level = SLOW; }
        if (level != NONE) {
            // la cajuela o el capó: se avisa, pero a veces se anda así a propósito (algo largo atrás)
            boolean cabin = (doors & CABIN) != 0;
            if (level == SLOW && cabin && v >= URGENT) level = FAST;
            else if (level == FAST && (v < URGENT - 2 || !cabin)) level = SLOW;
            if (still >= 0 && now - still > 20000) level = NONE;       // detenido un rato: ya se vio
        }
        if (level > was || level == FAST && now - rang >= 4000) { chime = true; rang = now; }
        return level;
    }

    /** Nombre en español de lo que está abierto (clave de I18n). */
    static String name(int d) {
        return d == 1 ? "La puerta del conductor está abierta" : d == 2 ? "La puerta del copiloto está abierta" : d == 4 ? "La puerta trasera izquierda está abierta"
            : d == 8 ? "La puerta trasera derecha está abierta" : d == 16 ? "La cajuela está abierta" : d == 32 ? "El capó está abierto" : "Hay puertas abiertas";
    }
}
