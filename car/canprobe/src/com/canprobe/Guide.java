package com.canprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * The guided test: tells you what to press, and compares what the box sent while it was on with what it sent before.
 * Pure Java, tested off the device. Nothing here sends anything.
 */
final class Guide {
    static final class Phase {
        final String say; final int sec; final boolean on;
        Phase(String say, int sec, boolean on) { this.say = say; this.sec = sec; this.on = on; }
    }

    static final class Step {
        final String name, prepare; final boolean extra; final Phase[] phases;
        String result = "";
        Step(boolean extra, String name, String prepare, Phase... p) { this.extra = extra; this.name = name; this.prepare = prepare; phases = p; }
    }

    static Phase on(String s, int sec) { return new Phase(s, sec, true); }
    static Phase off(String s, int sec) { return new Phase(s, sec, false); }
    static Step twice(boolean extra, String name, String prepare, String on, String off, int a, int b) { return new Step(extra, name, prepare, on(on, a), off(off, b), on(on, a), off(off, b)); }
    private static Step seat(String who) {
        return new Step(false, who + " seat heat", "Find the " + who.toLowerCase(java.util.Locale.US) + " seat heat button. Start with it OFF. If it is an on-screen button, you may need to come back here after each press",
            on("Press seat heat ONCE", 9), on("Press it AGAIN", 9), on("Press it AGAIN", 9), off("Press until it is OFF", 9));
    }

    static List<Step> steps() {
        List<Step> l = new ArrayList<Step>();
        l.add(new Step(false, "Quiet", "Car ON (READY), in Park, doors closed. Do not touch anything during this one", off("Do not touch anything", 12)));
        l.add(twice(false, "Left signal", "Hand on the turn signal lever", "LEFT signal ON", "Signal OFF", 8, 5));
        l.add(twice(false, "Right signal", "Hand on the turn signal lever", "RIGHT signal ON", "Signal OFF", 8, 5));
        l.add(twice(false, "Hazards", "Find the red triangle button", "HAZARDS ON", "Hazards OFF", 8, 5));
        l.add(seat("Driver"));
        l.add(seat("Passenger"));
        l.add(twice(true, "Low beams", "Light switch at OFF", "LOW BEAMS ON", "Lights OFF", 6, 5));
        l.add(twice(true, "High beams", "Low beams ON first", "HIGH BEAMS ON", "Back to low beams", 6, 5));
        l.add(twice(true, "Front defrost", "Climate on, defrost off", "FRONT DEFROST ON", "Front defrost OFF", 7, 6));
        String[] d = {"Driver door", "Passenger door", "Rear left door", "Rear right door", "Trunk", "Hood"};
        for (String s : d) l.add(new Step(true, s, "Someone ready at: " + s.toLowerCase(java.util.Locale.US), on(s.toUpperCase(java.util.Locale.US) + " OPEN", s.equals("Hood") ? 15 : 9), off("CLOSE it", s.equals("Hood") ? 12 : 8)));
        return l;
    }

    // ── what the box says ──
    private static final class Seen { byte[] last, before; int[] noise = new int[64], changed = new int[64], flips = new int[512], during = new int[512]; byte[] first; }
    private final TreeMap<String, Seen> all = new TreeMap<String, Seen>();
    private boolean active, listening;
    private int bit;

    /** Before the first phase of a step: what is on now is the starting point. */
    synchronized void begin() {
        for (Seen s : all.values()) { s.before = s.last; s.changed = new int[64]; s.flips = new int[512]; s.during = new int[512]; s.first = null; }
        listening = true; active = false; bit = 0;
    }

    synchronized void phase(boolean on) { active = on; if (on) bit++; }

    synchronized void end() { listening = false; active = false; }

    /** One frame. key names its kind; the last byte of a RAW frame is a checksum and is ignored. */
    synchronized void frame(String key, byte[] b) {
        Seen s = all.get(key);
        if (s == null) { all.put(key, s = new Seen()); if (listening && active) s.first = b.clone(); }      // this kind of message had never come: that is an answer too
        if (listening && s.before == null) s.before = s.last == null ? null : s.last;
        int n = Math.min(64, key.startsWith("RAW") ? b.length - 1 : b.length);
        for (int i = 0; i < n; i++) {
            int now = b[i] & 0xFF, old = s.last == null || i >= s.last.length ? now : s.last[i] & 0xFF, x = now ^ old;
            if (!listening) s.noise[i] |= x;                          // it moves by itself: not an answer
            else if (active) {
                int from = s.before == null || i >= s.before.length ? now : s.before[i] & 0xFF;
                s.changed[i] |= now ^ from;
                for (int k = 0; k < 8; k++) { if ((x >> k & 1) != 0) s.flips[i * 8 + k]++; if (((now ^ from) >> k & 1) != 0) s.during[i * 8 + k] |= 1 << Math.min(30, bit - 1); }
            }
        }
        s.last = b.clone();
    }

    /** The quiet step teaches what changes with nobody touching anything. */
    synchronized void quiet(boolean yes) { listening = !yes; }

    /**
     * Is the answer of a step worth anything? With the direct link to the CAN service, messages must have come during the step, without a gap.
     * Without it (other stereos may not have that service) the broadcasts are all there is. They come only when something changes, so a quiet
     * step is an answer too, as long as they do come here.
     * direct: the link is up now. messages: from it since the app started. during: from it in this step. gap: it went quiet. broadcasts: since the app started.
     */
    static boolean counts(boolean direct, long messages, long during, boolean gap, long broadcasts, boolean found) {
        if (messages > 0 || direct && !found) return during > 0 && !gap;       // up but silent: the broadcasts that go on do not have everything
        return broadcasts > 0;
    }

    /** What moved while the thing was on, or "" if nothing did. want: how many "on" phases there were. */
    synchronized String result(int want) {
        StringBuilder b = new StringBuilder();
        for (java.util.Map.Entry<String, Seen> e : all.entrySet()) {
            Seen s = e.getValue();
            if (s.first != null) b.append(b.length() > 0 ? "\n" : "").append(e.getKey()).append("  first message ever: ").append(Frames.hex(s.first));
            for (int i = 0; i < 64; i++) {
                int x = s.changed[i] & ~s.noise[i];
                for (int k = 0; k < 8; k++) {
                    if ((x >> k & 1) == 0) continue;
                    int times = Integer.bitCount(s.during[i * 8 + k]);
                    b.append(b.length() > 0 ? "\n" : "").append(e.getKey()).append("  byte ").append(i).append(" bit ").append(k).append(": in ").append(times).append(" of ").append(want);
                    if (s.flips[i * 8 + k] >= 6) b.append(", BLINKS ").append(s.flips[i * 8 + k]).append(" changes");
                }
            }
        }
        return b.toString();
    }
}
