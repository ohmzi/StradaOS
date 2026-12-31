package com.stradaos.launcher;
public class GoogleNavTest {
    static void eq(String w, Object a, Object b) { if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(w + ": <" + a + "> != <" + b + ">"); }
    static void all(GoogleNav.Info i, String... x) { eq("dist", i.dist, x[0]); eq("road", i.road, x[1]); eq("time", i.time, x[2]); eq("left", i.left, x[3]); eq("eta", i.eta, x[4]); }
    public static void main(String[] a) {
        all(GoogleNav.parse("100 yd", "High St towards Blah", "13\u00A0min · 4.6\u00A0mi · 11:55\u00A0ETA"), "100 yd", "High St towards Blah", "13 min", "4.6 mi", "11:55");
        all(GoogleNav.parse("0.3 mi", "Turn right onto Main St", "1 hr 5 min · 52 mi · 6:41\u202FPM ETA"), "0.3 mi", "Turn right onto Main St", "1 hr 5 min", "52 mi", "6:41 PM");
        all(GoogleNav.parse("500 ft - Turn left", "Oak Ave", "8 min · 2.1 mi · 6:20 PM ETA"), "500 ft", "Turn left · Oak Ave", "8 min", "2.1 mi", "6:20 PM");
        all(GoogleNav.parse("Rerouting…", null, "8 min · 2.1 mi · 6:20 PM ETA"), "", "Rerouting…", "8 min", "2.1 mi", "6:20 PM");
        all(GoogleNav.parse("200 m", "Calle 53", "12 min · 5,2 km · Hora de llegada: 17:30"), "200 m", "Calle 53", "12 min", "5,2 km", "17:30");
        eq("shared place", GoogleNav.parse("Alex shared a place", "Tap to see it", null), null); eq("other", GoogleNav.parse("Timeline", "Your month", "Google · Maps"), null);
        System.out.println("GoogleNav OK");
    }
}
