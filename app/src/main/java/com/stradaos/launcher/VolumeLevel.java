package com.stradaos.launcher;

/** Lo que se muestra. Java puro, para probarlo sin Android. */
final class VolumeLevel {
    int now = -1, max = 1;
    boolean mute;

    /**
     * Aviso de Microntek. En silencio llegó volume = 0 con curvolume = 11, y luego volume = 11.
     * @return si cambió algo que valga la pena mostrar
     */
    boolean mtc(int volume, int cur, int top) {
        if (volume < 0 && cur < 0) return false;
        boolean m = volume == 0 && cur > 0;
        return set(m ? cur : volume >= 0 ? volume : cur, top > 0 ? top : max, m);
    }

    boolean set(int n, int top, boolean m) {
        top = Math.max(1, top); n = Math.max(0, Math.min(top, n));
        boolean news = n != now || top != max || m != mute;
        now = n; max = top; mute = m;
        return news;
    }

    float part() { return mute || now < 0 ? 0 : now / (float) max; }
}
