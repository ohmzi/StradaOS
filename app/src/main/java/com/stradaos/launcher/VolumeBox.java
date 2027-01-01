package com.stradaos.launcher;

/** Dónde va la ventana del volumen: en el centro, como el aviso del clima, y corrida lo justo para tapar entero el aviso de fábrica. Java puro. */
final class VolumeBox {
    private VolumeBox() { }

    /** Cuánto se sale del aviso de fábrica, por su sombra, en altos de la tarjeta. */
    private static final float PAD = 0.08f;

    /** w, h: lo que mide la tarjeta sola. hide: {izquierda, arriba, derecha, abajo} de lo que hay que tapar, o null. */
    static int[] place(int screenW, int screenH, int w, int h, int[] hide) {
        w = Math.min(w, screenW); h = Math.min(h, screenH);
        if (hide == null) { int x = (screenW - w) / 2, y = (screenH - h) / 2; return new int[]{x, y, x + w, y + h}; }
        int pad = Math.round(h * PAD);
        int[] a = span(screenW, w, hide[0] - pad, hide[2] + pad), b = span(screenH, h, hide[1] - pad, hide[3] + pad);
        return new int[]{a[0], b[0], a[1], b[1]};
    }

    private static int[] span(int screen, int size, int from, int to) {
        from = Math.max(0, from); to = Math.min(screen, to);
        size = Math.max(size, to - from);
        int at = Math.max(Math.max(0, to - size), Math.min(Math.min(screen - size, from), (screen - size) / 2));
        return new int[]{at, at + size};
    }

    /** Qué tan redondas pueden ser las esquinas sin que se vea lo de abajo: want, o menos si el aviso de fábrica llega a una. */
    static float round(int[] box, int[] hide, float want) {
        if (hide == null) return want;
        float dx = Math.min(hide[0] - box[0], box[2] - hide[2]), dy = Math.min(hide[1] - box[1], box[3] - hide[3]);
        dx = Math.max(0, dx); dy = Math.max(0, dy);
        for (float r = want; r > 0; r -= want / 20) {
            float x = r - dx, y = r - dy;
            if (x <= 0 || y <= 0 || x * x + y * y <= r * r) return r;
        }
        return 0;
    }

    /** ¿Puede ser un aviso de volumen? Ni una raya ni casi toda la pantalla. */
    static boolean fits(int screenW, int screenH, int[] b) {
        long w = b[2] - b[0], h = b[3] - b[1];
        return w >= 24 && h >= 24 && w * h * 2 <= (long) screenW * screenH;
    }

    /** De lado a lado y pegado a un borde: una barra del sistema. */
    static boolean bar(int screenW, int screenH, int[] b) {
        return b[0] <= 0 && b[2] >= screenW && (b[1] <= 0 || b[3] >= screenH) || b[1] <= 0 && b[3] >= screenH && (b[0] <= 0 || b[2] >= screenW);
    }
}
