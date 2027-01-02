package com.canprobe;
public class GuideTest {
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static byte[] f(int... v) { byte[] b = new byte[v.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) v[i]; return b; }
    public static void main(String[] x) {
        Guide g = new Guide(); String K = "RAW 24 doors", T = "RAW 33 trip 01";
        g.quiet(true); for (int i = 0; i < 9; i++) { g.frame(K, f(0x2E, 0x24, 2, 0, 6, 1)); g.frame(T, f(0x2E, 0x33, 1, i & 3, i)); }
        // signal: bit 5 of byte 4 blinks in both turns; the trip gauge keeps moving by itself; the checksum always changes
        g.begin(); for (int p = 0; p < 2; p++) { g.phase(true); for (int i = 0; i < 10; i++) { g.frame(K, f(0x2E, 0x24, 2, 0, i % 2 == 0 ? 0x26 : 6, i)); g.frame(T, f(0x2E, 0x33, 1, i & 3, i)); } g.frame(K, f(0x2E, 0x24, 2, 0, 6, 1)); g.phase(false); }
        g.end(); String r = g.result(2); System.out.println(r); is("one line", r.indexOf('\n') < 0); is("where", r.startsWith("RAW 24 doors  byte 4 bit 5: in 2 of 2, BLINKS"));
        // nothing answers
        g.begin(); g.phase(true); g.frame(K, f(0x2E, 0x24, 2, 0, 6, 1)); g.phase(false); g.end(); is("nothing", g.result(1).equals(""));
        // a box that only talks when something changes, and a kind of frame never seen before
        g.begin(); g.phase(true); g.frame("RAW 21 climate", f(0x2E, 0x21, 1, 3, 9)); g.frame("RAW 21 climate", f(0x2E, 0x21, 1, 2, 9)); g.phase(false); g.end(); r = g.result(1); is("new kind: " + r, r.contains("RAW 21 climate  first message ever: 2E 21 01 03 09") && r.contains("RAW 21 climate  byte 3 bit 0")); g.begin(); g.phase(true); g.phase(false); g.end(); is("said once", g.result(1).equals(""));
        // does a step count?  direct, messages, during, gap, broadcasts, found
        is("link, quiet step", Guide.counts(true, 500, 9, false, 80, false)); is("link, gap", !Guide.counts(true, 500, 9, true, 80, true)); is("link lost", !Guide.counts(false, 500, 0, true, 80, false));
        is("link up, never a message", !Guide.counts(true, 0, 0, true, 80, false)); is("but a broadcast answered", Guide.counts(true, 0, 0, true, 80, true));
        is("no link here", Guide.counts(false, 0, 0, true, 80, true) && Guide.counts(false, 0, 0, true, 80, false)); is("nothing at all", !Guide.counts(false, 0, 0, true, 0, false));
        is("steps", Guide.steps().size() == 15 && Guide.steps().get(4).phases.length == 4);
        System.out.println("Guide OK");
    }
}
