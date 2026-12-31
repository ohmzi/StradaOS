package com.stradaos.launcher;
import java.util.*;
/** Args (optional): a .map file, lat, lon, then searches: prints what the offline search finds, and routes to the first one. */
public class AddressTest {
    static void p(String q, String num, String st) { Address a = Address.parse(q); if (!Objects.equals(a.number, num) || !a.street.equals(st)) throw new AssertionError(q + " -> " + a.number + " | " + a.street); }
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    public static void main(String[] x) throws Exception {
        p("123 n main st, dover, de 19901", "123", "north main street"); p("loockerman street", null, "loockerman street"); p("55 st jones rd apt 4", "55", "saint jones road"); p("12 oak ln dover", "12", "oak lane"); p("9 old court st dover de", "9", "old court street"); p("88 dupont hwy 13 n smyrna", "88", "dupont highway 13 north"); p("7 park ave s", "7", "park avenue south"); p("1st ave", null, "1st avenue"); p("401 federal st 19901", "401", "federal street");
        p("bayhealth hospital", null, "bayhealth hospital"); p("12b oak ln.", "12b", "oak lane"); p("dover, de", null, "dover delaware".substring(0, 5) + " de");
        is("exact", Address.score("north main street", "north main street") == 140); is("direction left out", Address.score("south main street", "main street") == 128); is("other direction", Address.score("south state street", "north state street") == 60 && Address.score("south state street", "north main street") == 0); is("prefix", Address.score("loockerman street", "loock") == 115); is("no", Address.score("oak lane", "main street") == 0); is("not 'mainland'", Address.score("elm street", "main street") == 0);
        System.out.println("Address OK");
        if (x.length < 4) return;
        OfflineMap m = OfflineMap.open(new java.io.File(x[0])); double la = Double.parseDouble(x[1]), lo = Double.parseDouble(x[2]);
        for (int i = 3; i < x.length; i++) {
            long t = System.nanoTime(); ArrayList<OfflineMap.SearchHit> l = m.searchOffline(x[i], null, la, lo, 5, 9000);
            System.out.printf("%n\"%s\"  %d ms%n", x[i], (System.nanoTime() - t) / 1000000);
            for (OfflineMap.SearchHit h : l) System.out.printf("   %-38s %-8s %.4f,%.4f  %.1f mi  %d%n", h.name, h.tag, h.lat, h.lon, h.distM / 1609, h.score);
        }
        // a route to the first place found, with no internet
        ArrayList<OfflineMap.SearchHit> l = m.searchOffline(x[3], null, la, lo, 1, 9000);
        long t = System.nanoTime(); OfflineMap.RawRoute r = m.routeOffline(la, lo, l.get(0).lat, l.get(0).lon);
        if (r == null) { System.out.println("no route"); return; }
        System.out.printf("%nroute to %s: %.1f mi, %.0f min, %d points, %d ms%n", l.get(0).name, r.totalDistM / 1609, r.totalDurS / 60, r.hops.size(), (System.nanoTime() - t) / 1000000);
        String last = ""; for (OfflineMap.RawHop h : r.hops) if (h.name != null && !h.name.equals(last)) { last = h.name; System.out.print("  > " + h.name); }
        System.out.println();
    }
}
