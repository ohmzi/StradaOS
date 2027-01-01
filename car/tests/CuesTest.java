package com.stradaos.launcher;

public class CuesTest {
    static void eq(String w, double a, double b) { if (Math.abs(a - b) > 0.5 || Double.isNaN(a) != Double.isNaN(b)) throw new AssertionError(w + ": " + a + " != " + b); }
    static String run(Cues.Turns t, String road, double... m) { StringBuilder s = new StringBuilder(); for (double x : m) s.append(t.tick(road, x)); return s.toString(); }
    static void is(String w, String a, String b) { if (!a.equals(b)) throw new AssertionError(w + ": " + a + " != " + b); }

    public static void main(String[] a) {
        Cues.Doors d = new Cues.Doors();
        if (d.tick(false, 0) || d.tick(true, 1)) throw new AssertionError("the first reading is not a change");
        d.tick(true, 5); eq("rear left opens", d.opened, 4); eq("nothing closes", d.closed, 0);
        d.tick(true, 16); eq("trunk opens", d.opened, 16); eq("both close", d.closed, 5);
        if (d.tick(true, 16)) throw new AssertionError("no change");
        d.tick(false, 0); if (d.tick(true, 0)) throw new AssertionError("the box went away and came back");

        eq("ft", Cues.meters("500 ft"), 152.4); eq("mi", Cues.meters("0.3 mi"), 482.8); eq("comma", Cues.meters("1,2 km"), 1200); eq("thousands", Cues.meters("1,000 ft"), 304.8);
        eq("yd", Cues.meters("100 yd"), 91.4); eq("m", Cues.meters("200 m"), 200); eq("none", Cues.meters(""), Double.NaN); eq("words", Cues.meters("Rerouting…"), Double.NaN); eq("null", Cues.meters(null), Double.NaN);

        Cues.Turns t = new Cues.Turns();
        is("a far turn: ahead once, now once", run(t, "Oak", 800, 400, 152, 120, 60, 45, 30, 15), "00100200");
        is("the next one is close: only now", run(t, "Main", 200, 150, 45), "002");
        is("same street again", run(t, "Main", 900, 150, 40), "012");
        is("rerouting says nothing", run(t, "Main", Double.NaN, 40), "00");
        is("fast: jumps over the first", run(t, "Exit 5", 600, 48, 20), "020");
        t.clear(); is("a new guide starts over", run(t, "Exit 5", 40), "2");
        System.out.println("Cues OK");
    }
}
