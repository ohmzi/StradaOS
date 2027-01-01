package com.stradaos.launcher;

/** Dónde va la ventana del volumen: un sitio fijo arriba, o encima del aviso de fábrica y tapándolo entero. Java puro. */
final class VolumeBox {
    private VolumeBox() { }

    /** Cuánto se sale del aviso de fábrica, por su sombra, en altos de la tarjeta. */
    private static final float PAD = 0.08f;

    /** w, h: lo que mide la tarjeta sola. hide: {izquierda, arriba, derecha, abajo} de lo que hay que tapar, o null. */
    static int[] place(int screenW, int screenH, int w, int h, int[] hide) {
        w = Math.min(w, screenW); h = Math.min(h, screenH);
        if (hide == null) { int x = (screenW - w) / 2, y = Math.min(Math.round(h * 0.06f), screenH - h); return new int[]{x, y, x + w, y + h}; }
        int pad = Math.round(h * PAD);
        int[] a = span(screenW, w, hide[0] - pad, hide[2] + pad), b = span(screenH, h, hide[1] - pad, hide[3] + pad);
        return new int[]{a[0], b[0], a[1], b[1]};
    }

    private static int[] span(int screen, int size, int from, int to) {
        from = Math.max(0, from); to = Math.min(screen, to);
        size = Math.max(size, to - from);
        int at = Math.max(0, Math.min(screen - size, (from + to - size) / 2));
        return new int[]{at, at + size};
    }

    /** ¿Puede ser un aviso de volumen? Ni una raya ni casi toda la pantalla. */
    static boolean fits(int screenW, int screenH, int[] b) {
        long w = b[2] - b[0], h = b[3] - b[1];
        return w >= 24 && h >= 24 && w * h * 2 <= (long) screenW * screenH;
    }
}
