package com.canprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Does the CAN box say anything about Honda Sensing: cruise, lane keeping, the car ahead? NOT TESTED IN THE CAR YET: it has to wait
 * until the front camera is repaired. Two parts: buttons to press while parked, and a drive that records by itself.
 * Pure Java, tested off the device. Nothing here sends anything.
 */
final class Sensing {
    static List<Guide.Step> steps() {
        List<Guide.Step> l = new ArrayList<Guide.Step>();
        l.add(new Guide.Step(false, "Quiet", "Car ON (READY), in Park, cruise and lane keeping OFF. Do not touch anything during this one", Guide.off("Do not touch anything", 12)));
        l.add(Guide.twice(false, "Cruise main", "Find the cruise main button on the steering wheel. Start with cruise OFF", "CRUISE MAIN ON", "Cruise main OFF", 8, 6));
        l.add(new Guide.Step(false, "Following distance", "Cruise main ON first. Find the distance button, the car with bars",
            Guide.on("Press distance ONCE", 7), Guide.on("Press it AGAIN", 7), Guide.on("Press it AGAIN", 7), Guide.on("Press it AGAIN", 7), Guide.off("Cruise main OFF", 7)));
        l.add(Guide.twice(false, "Lane keeping", "Find the LKAS button on the steering wheel. Start with it OFF", "LANE KEEPING ON", "Lane keeping OFF", 8, 6));
        return l;
    }

    /** What a passenger can mark during the drive. Optional: the drive records without it. */
    static final String[] MARKS = {"Car ahead", "Cruise set", "Lane lines"};

    /**
     * The bits that already moved in the drives recorded before, with no word of Honda Sensing in them (recordings that are not in this repo).
     * Anything else is worth a look. true for a kind of message seen before, whose bit is known to move.
     */
    static boolean known(String key, int i, int bit) {
        if (!key.startsWith("RAW ") || key.length() < 6) return false;
        String c = key.substring(4, 6);
        if (c.equals("33")) return (key.endsWith(" 0F") || key.endsWith(" 12")) && i >= 3;              // trip computer; 12 comes when the car or the stereo turns on
        if (c.equals("21") || c.equals("24") || c.equals("29") || c.equals("20")) return i >= 3;      // climate, doors and lights, steering angle, wheel buttons
        if (c.equals("D0")) return i == 3;
        if (c.equals("D1")) return i == 4 && (0x84 >> bit & 1) != 0;
        if (c.equals("FF")) return (i == 4 || i == 5 || i == 6) && bit == 0 || i == 3 && bit == 1;
        if (c.equals("32") || c.equals("14")) return i >= 3;                                            // both change when the car or the stereo turns on
        return false;
    }

    static boolean knownKind(String key) {
        return (key.endsWith(" 0F") || key.endsWith(" 12")) && key.startsWith("RAW 33") || !key.startsWith("RAW 33") && key.length() >= 6 && " 14 20 21 24 29 30 32 D0 D1 FF ".contains(" " + key.substring(4, 6) + " ");
    }

    /** The drive: watches every message, and compares it with the passenger's marks if there are any. */
    static final class Watch {
        private static final class One {
            byte[] first, last; final int[] moved = new int[64];
            final long[][] total = new long[MARKS.length][2]; final long[][][] set = new long[MARKS.length][2][512];
        }
        private final TreeMap<String, One> all = new TreeMap<String, One>();
        final int[] state = {-1, -1, -1}, turns = new int[MARKS.length];
        private long at = -1;

        private void pass(long now) {
            long dt = at < 0 ? 0 : Math.max(0, now - at);
            at = now;
            if (dt == 0 || state[0] < 0 && state[1] < 0 && state[2] < 0) return;
            for (One o : all.values()) for (int m = 0; m < MARKS.length; m++) {
                if (state[m] < 0) continue;
                o.total[m][state[m]] += dt;
                for (int i = 0; i < Math.min(64, o.last.length); i++) for (int k = 0; k < 8; k++) if ((o.last[i] >> k & 1) != 0) o.set[m][state[m]][i * 8 + k] += dt;
            }
        }

        /** One whole box frame; its last byte is a checksum and is left out. */
        synchronized void frame(String key, byte[] raw, long now) {
            pass(now);
            byte[] b = java.util.Arrays.copyOf(raw, Math.max(0, raw.length - 1));
            One o = all.get(key);
            if (o == null) { all.put(key, o = new One()); o.first = b; }
            for (int i = 0; i < Math.min(64, Math.min(b.length, o.first.length)); i++) o.moved[i] |= (b[i] ^ o.first[i]) & 0xFF;
            o.last = b;
        }

        synchronized void mark(int m, boolean on, long now) {
            pass(now);
            if (on && state[m] != 1) turns[m]++;
            state[m] = on ? 1 : 0;
        }

        /** Kinds of message, or bits, that never moved in the earlier drives. "" if there is nothing new. */
        synchronized String news() {
            StringBuilder s = new StringBuilder();
            for (Map.Entry<String, One> e : all.entrySet()) {
                One o = e.getValue(); String k = e.getKey();
                if (!knownKind(k)) line(s, k + "  new kind of message: " + Frames.hex(o.first));
                for (int i = 0; i < 64; i++) {
                    int x = 0;
                    for (int b = 0; b < 8; b++) if ((o.moved[i] >> b & 1) != 0 && !known(k, i, b)) x |= 1 << b;
                    if (x != 0) line(s, k + "  byte " + i + " moved, bits " + Frames.hex((byte) x));
                }
            }
            return s.toString();
        }

        /** Bits that follow a mark: at least twice on, 10 s or more in each state, and 80 points of difference. */
        synchronized String links(long now) {
            pass(now);
            StringBuilder s = new StringBuilder();
            for (int m = 0; m < MARKS.length; m++) if (turns[m] >= 2) for (Map.Entry<String, One> e : all.entrySet()) {
                One o = e.getValue();
                if (o.total[m][0] < 10000 || o.total[m][1] < 10000) continue;
                for (int i = 0; i < 512; i++) {
                    double on = o.set[m][1][i] / (double) o.total[m][1], off = o.set[m][0][i] / (double) o.total[m][0];
                    if (Math.abs(on - off) >= 0.8) line(s, MARKS[m] + ": " + e.getKey() + "  byte " + i / 8 + " bit " + i % 8 + (on > off ? "" : " (upside down)") + ", " + Math.round(Math.abs(on - off) * 100) + " %");
                }
            }
            return s.toString();
        }

        private static void line(StringBuilder s, String t) { if (s.length() > 0) s.append('\n'); s.append(t); }
    }
}
