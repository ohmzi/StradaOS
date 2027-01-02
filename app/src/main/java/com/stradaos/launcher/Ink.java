package com.stradaos.launcher;

import android.graphics.Paint;

/** Un pincel que se aclara entero con {@link #fade}: así un grupo aparece o se va sin una capa aparte, que le cuesta al chip gráfico. */
final class Ink extends Paint {
    /** De 0 (no se ve) a 1. */
    float fade = 1;

    Ink() { super(ANTI_ALIAS_FLAG | FILTER_BITMAP_FLAG); }

    @Override public void setColor(int c) { super.setColor(fade >= 1 ? c : c & 0x00FFFFFF | Math.round((c >>> 24) * fade) << 24); }
    @Override public void setAlpha(int a) { super.setAlpha(fade >= 1 ? a : Math.round(a * fade)); }
}
