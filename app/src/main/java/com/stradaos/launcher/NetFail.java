package com.stradaos.launcher;

import java.io.IOException;

/** Por qué falló algo de internet, en palabras de quien maneja (nunca el nombre del error), y si vale la pena repetirlo. */
final class NetFail {
    private NetFail() { }

    /** De menos a más informativo: si un servidor contestó y otro no, manda lo que se supo del que contestó. */
    static final int NONE = 0, NO_NET = 1, DOWN = 2, SLOW = 3, BUSY = 4, NO = 5;

    static int kind(Throwable e) {
        for (int i = 0; i < 5 && e != null; i++, e = e.getCause()) {
            if (e instanceof java.net.UnknownHostException) return NO_NET;
            if (e instanceof java.net.SocketTimeoutException) return SLOW;
            if (e instanceof IOException) return DOWN;                 // sin ruta, rechazada, cortada a la mitad, saludo seguro…
            if (e instanceof org.json.JSONException) return BUSY;      // contestó otra cosa (página de error o de un Wi-Fi público)
            String m = String.valueOf(e.getMessage());
            if (m.startsWith("HTTP")) return m.startsWith("HTTP 400") ? NO : BUSY;
        }
        return NO;      // contestó, pero sin ruta
    }

    static int known(int a, int b) { return Math.max(a, b); }

    /** Cortes que suelen durar segundos. Si el servidor contestó no se insiste: pide que no se le repita. */
    static boolean again(int kind) { return kind == NO_NET || kind == DOWN || kind == SLOW; }

    /** ¿Es la conexión, y no el servidor? Solo esto cuenta para dar el internet por caído. */
    static boolean offline(int kind) { return again(kind); }

    static String route(int kind) {
        return kind == NO || kind == NONE ? "No se encontró ruta" : kind == BUSY ? "El servicio de rutas no está respondiendo bien. Intenta en un momento" : text(kind);
    }

    static String search(int kind) {
        return kind == NONE ? "No se encontraron resultados" : kind == BUSY || kind == NO ? "El buscador no está respondiendo bien. Intenta en un momento" : text(kind);
    }

    private static String text(int kind) {
        return kind == NO_NET ? "No hay internet. Revisa el Wi-Fi o el teléfono que lo comparte"
            : kind == SLOW ? "El internet está muy lento. Intenta de nuevo"
            : "No se pudo conectar. Revisa el internet e intenta de nuevo";
    }

    // ── repetir ──
    /** Un intento: devuelve NONE si salió bien. */
    interface Try { int run(); }
    private static final long[] WAIT = {1500, 3500};
    static final long MAX_MS = 15000;

    /** Hasta tres intentos mientras sea un corte y no se haya ido ya mucho tiempo. */
    static int insist(Try t) { return insist(t, WAIT, MAX_MS); }
    static int insist(Try t, long[] wait, long maxMs) {
        long t0 = System.nanoTime();
        for (int i = 0; ; i++) {
            int k = t.run();
            if (!again(k) || i >= wait.length || (System.nanoTime() - t0) / 1000000L + wait[i] > maxMs) return k;
            try { Thread.sleep(wait[i]); } catch (InterruptedException e) { return k; }
        }
    }
}
