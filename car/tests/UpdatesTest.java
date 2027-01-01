package com.stradaos.launcher;

/** The number that «Check for updates» reads, and which of two is newer. */
public class UpdatesTest {
    public static void main(String[] a) throws Exception {
        for (String ok : new String[]{"2.61.0-car.20", "3.0-car.1", a.length > 0 ? a[0] : "2.61.0-car.21"}) if (!Updates.forkVersion(ok).equals(ok)) throw new AssertionError(ok);
        for (String no : new String[]{"2.61.0", "2.61.0-prueba", "2.61.0-car.", "https://x/2.61.0-car.20", "2.61.0-car.20\nx", ""}) {
            boolean bad = false;
            try { Updates.forkVersion(no); } catch (Exception e) { bad = true; }
            if (!bad) throw new AssertionError("accepted: " + no);
        }
        check("2.61.0-car.21", "2.61.0-car.20", 1);
        check("2.61.0-car.20", "2.61.0-car.20", 0);
        check("2.61.0-car.9", "2.61.0-car.20", -1);
        check("2.62.0-car.21", "2.61.0-car.30", 1);      // a newer StradaOS underneath counts first
        check("2.61.0-car.20", "2.61.0-prueba", 1);
        System.out.println("Updates: OK");
    }
    private static void check(String x, String y, int want) { int r = Updates.compare(x, y); if (Integer.signum(r) != want) throw new AssertionError(x + " / " + y + " = " + r); }
}
