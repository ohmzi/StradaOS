package com.canprobe;

import java.util.Locale;

/** Pure Java frame handling, so it can be tested off the device. */
final class Frames {
    /** Everything seen for one kind of frame. */
    static final class Row {
        final String key;
        byte[] last = new byte[0];
        int[] min = new int[0], max = new int[0];
        long count, lastAt;
        Row(String key) { this.key = key; }

        /** Stores a frame. Returns true if it differs from the previous one (or is the first). */
        boolean add(byte[] b, long now) {
            boolean changed = count == 0 || !java.util.Arrays.equals(last, b);
            if (b.length > min.length) {
                int old = min.length;
                min = java.util.Arrays.copyOf(min, b.length);
                max = java.util.Arrays.copyOf(max, b.length);
                for (int i = old; i < b.length; i++) { min[i] = 256; max[i] = -1; }
            }
            for (int i = 0; i < b.length; i++) {
                int v = b[i] & 0xFF;
                if (v < min[i]) min[i] = v;
                if (v > max[i]) max[i] = v;
            }
            last = b.clone();
            count++;
            lastAt = now;
            return changed;
        }

        boolean varies(int i) { return i < min.length && max[i] > min[i]; }
    }

    /**
     * Microntek "syncdata" is [cmd, len, data...]. Some commands carry several pages, with the page number in the
     * first data byte (0x41 on Raise boxes), so that one is part of the key there.
     */
    static String key(String action, String extra, byte[] b) {
        String k = action + " / " + extra;
        if (b.length == 0) return k;
        k += " cmd=" + hex(b[0]);
        if ((b[0] & 0xFF) == 0x41 && b.length > 2) k += " page=" + hex(b[2]);
        return k;
    }

    /** What the unit's CAN app does with each command of box type 21; anything else is one it throws away. */
    static String name(int cmd) {
        switch (cmd) {
            case 0x1F: return "HYBRID on other boxes";
            case 0x21: return "climate";
            case 0x22: return "rear radar";
            case 0x23: return "front radar";
            case 0x24: return "doors";
            case 0x29: return "steering";
            case 0x30: return "box version";
            case 0x32: return "unknown 32";
            case 0x33: return "trip";
            case 0xD0: return "unknown D0";
            default: return "NEW";
        }
    }

    static String rawKey(byte[] b) {
        if (b.length < 3 || b[0] != 0x2E) return "RAW odd";
        return "RAW " + hex(b[1]) + " " + name(b[1] & 0xFF) + ((b[1] & 0xFF) == 0x33 ? " " + hex(b[2]) : "");
    }

    static String hex(byte b) { return String.format(Locale.US, "%02X", b & 0xFF); }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(b.length * 3);
        for (int i = 0; i < b.length; i++) { if (i > 0) s.append(' '); s.append(hex(b[i])); }
        return s.toString();
    }

    private static int u16(byte[] b, int i) { return (b[i] & 0xFF) << 8 | (b[i + 1] & 0xFF); }

    /** The one layout known from another car (AutoVolume project). A guess here: compare it with the dash. */
    static String guess(byte[] b) {
        if (b.length < 14 || (b[0] & 0xFF) != 0x41 || b[2] != 2) return null;
        return String.format(Locale.US, "GUESS rpm=%d speed=%.1f km/h battery=%.2f V temp=%.1f C odo=%d km",
            u16(b, 3), u16(b, 5) * 0.01, u16(b, 7) * 0.01, (short) u16(b, 9) / 10.0,
            (b[11] & 0xFF) << 16 | u16(b, 12));
    }
}
