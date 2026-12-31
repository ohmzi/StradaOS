package com.stradaos.launcher;
public class ArrivalTest {
    static final int B = Flow.BATTERY; static final long MIN = 60000;
    static void eq(String w, int a, int b) { if (a != b) throw new AssertionError(w + ": " + a + " != " + b); }
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static Trips t; static long up = 1, wall; static double trip, avg;
    /** Drives km at l100 (0.1 km per second-ish steps), from now on. */
    static void drive(double km, double l100) {
        double base = trip; t.tick(up += 250, wall += 250, 0, B, true, trip, Double.NaN, 500);           // the car starts a new average
        for (double d = 0.1; d <= km + 1e-9; d += 0.1) { trip = base + d; for (int i = 0; i < 40; i++) t.tick(up += 250, wall += 250, 36, B, true, trip, l100, 500); }
    }
    static void rest(long ms) { wall += ms; }
    public static void main(String[] x) {
        java.util.Calendar c = java.util.Calendar.getInstance(); c.set(2027, 0, 10, 9, 0, 0); wall = c.getTimeInMillis();
        t = new Trips(); Arrival a = new Arrival();
        eq("nothing driven", a.doors(t, wall, 0, 1), Arrival.NO); a.doors(t, wall, 0, 0);
        drive(0.5, 5); eq("too short", a.doors(t, wall, 0, 1), Arrival.NO); a.doors(t, wall, 0, 0);
        drive(4, 5); eq("passenger door", a.doors(t, wall, 0, 2), Arrival.NO); eq("moving", a.doors(t, wall, 30, 3), Arrival.NO); a.doors(t, wall, 0, 0);
        eq("driver door", a.doors(t, wall, 0, 1), Arrival.ARRIVED); a.shown(t);
        eq("still open", a.doors(t, wall, 0, 1), Arrival.NO); a.doors(t, wall, 0, 0); eq("opened again", a.doors(t, wall, Float.NaN, 1), Arrival.NO); a.doors(t, wall, 0, 0);
        rest(5 * MIN); drive(3, 5); eq("same drive goes on, no GPS", a.doors(t, wall, Float.NaN, 1), Arrival.ARRIVED); eq("one drive", t.drives.size(), 1); a.shown(t); a.doors(t, wall, 0, 0);
        // the screen went dark before it could be shown
        rest(60 * MIN); drive(5, 4); Arrival b = new Arrival(); b.shownId = a.shownId; b.shownKm = a.shownKm;
        eq("restarted while driving", b.start(t, wall + MIN, 0), Arrival.NO); eq("next start", b.start(t, wall + 600 * MIN, 0), Arrival.LAST); eq("already rolling", b.start(t, wall + 600 * MIN, 40), Arrival.NO);
        eq("getting in next day", b.doors(t, wall + 600 * MIN, 0, 1), Arrival.LAST); b.shown(t); eq("only once", b.start(t, wall + 700 * MIN, 0), Arrival.NO);
        is("month of others " + Arrival.month(t, wall), Double.isNaN(Arrival.month(t, wall)));               // 7.5 km is too little to compare
        is("two drives: no best yet", !Arrival.best(t, wall));
        rest(60 * MIN); drive(6, 3); is("best of three", Arrival.best(t, wall)); double m = Arrival.month(t, wall); is("month " + m, m > 4.2 && m < 5);
        rest(60 * MIN); drive(6, 6); is("not the best", !Arrival.best(t, wall)); m = Arrival.month(t, wall); is("month " + m, m > 3.6 && m < 4.6);
        c.set(2027, 1, 2, 9, 0, 0); wall = c.getTimeInMillis(); drive(6, 2); is("new month: nothing to compare", !Arrival.best(t, wall) && Double.isNaN(Arrival.month(t, wall)));
        System.out.println("Arrival OK");
    }
}
