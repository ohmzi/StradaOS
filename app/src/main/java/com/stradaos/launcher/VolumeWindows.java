package com.stradaos.launcher;

import android.accessibilityservice.AccessibilityService;
import android.annotation.TargetApi;
import android.graphics.Rect;
import android.util.SparseArray;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/**
 * Encuentra el aviso de volumen de fábrica entre las ventanas a la vista: la del sistema que apareció junto con el cambio de
 * volumen. Aparte de {@link VolumeGuard} porque estas clases no existen antes de Android 5. Solo mira el tamaño y de qué app es.
 */
@TargetApi(21)
final class VolumeWindows {
    /** Cuánto antes o después del cambio puede aparecer. */
    private static final long BEFORE = 1200, AFTER = 3000;

    private final AccessibilityService a;
    private SparseArray<Long> seen = new SparseArray<Long>();
    private int popup = -1, ignored = -1;

    VolumeWindows(AccessibilityService a) { this.a = a; }

    /** El hueco del aviso si está a la vista, o null. changedAt: cuándo cambió el volumen. usual: donde sale siempre, si ya se sabe. */
    Rect find(long now, long changedAt, int w, int h, Rect usual) {
        List<AccessibilityWindowInfo> all = a.getWindows();
        SparseArray<Long> next = new SparseArray<Long>();
        Rect hit = null, b = new Rect();
        boolean still = false;
        for (AccessibilityWindowInfo i : all) {
            int id = i.getId();
            Long first = seen.get(id);
            long at = first == null ? now : first;
            next.put(id, at);
            if (id == ignored || i.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY || i.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            i.getBoundsInScreen(b);
            boolean known = id == popup;
            if (!known && !(changedAt != 0 && b.equals(usual)) && (changedAt == 0 || at < changedAt - BEFORE || at > changedAt + AFTER)) continue;
            if (!VolumeBox.fits(w, h, new int[]{b.left, b.top, b.right, b.bottom}) || !known && !factory(i, w, h, b)) continue;
            popup = id; still = true;
            if (hit == null) hit = new Rect(b); else hit.union(b);
        }
        if (!still) popup = -1;
        seen = next;
        return hit;
    }

    /** Lleva demasiado a la vista: no era el aviso de volumen. */
    void giveUp() { ignored = popup; popup = -1; }

    /** De la pantalla o de Android, no de otra app. */
    private boolean factory(AccessibilityWindowInfo i, int w, int h, Rect b) {
        if (i.getType() != AccessibilityWindowInfo.TYPE_SYSTEM) return false;
        AccessibilityNodeInfo n = i.getRoot();
        String p = n == null || n.getPackageName() == null ? "" : n.getPackageName().toString();
        if (n != null) n.recycle();
        if (p.length() == 0 || p.startsWith("android.microntek") || p.startsWith("com.microntek") || p.startsWith("com.hct")) return true;
        if (p.equals(a.getPackageName())) return false;
        if (p.equals("com.android.systemui") && VolumeBox.bar(w, h, new int[]{b.left, b.top, b.right, b.bottom})) return false;     // la barra de estado o la de botones, que salen al cambiar de app
        try { return (a.getPackageManager().getApplicationInfo(p, 0).flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0; }
        catch (Throwable e) { return true; }
    }
}
