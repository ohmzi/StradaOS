package com.stradaos.launcher;
import java.io.File;
import java.util.*;
/** Door warning, fuel check, habits, route files, year numbers. Args (optional): a limits pack, lat, lon. */
public class ExtrasTest {
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static int run(DoorWarn d, long[] t, int doors, double mph, int ms) { int top = 0; for (int i = 0; i < ms; i += 300) top = Math.max(top, d.tick(t[0] += 300, doors, (float) mph)); return top; }
    public static void main(String[] x) throws Exception {
        // doors
        DoorWarn d = new DoorWarn(); long[] t = {0};
        is("parked", run(d, t, 4, 0, 5000) == 0); is("gps jump", run(d, t, 4, 5, 900) == 0); run(d, t, 4, 0, 600);
        is("moving", run(d, t, 4, 5, 3000) == 1); is("one chime", d.chime); d.chime = false; run(d, t, 4, 5, 9000); is("quiet while slow", !d.chime);
        is("fast", run(d, t, 4, 14, 600) == 2 && d.chime); d.chime = false; run(d, t, 4, 9, 3000); is("still urgent at 9", d.level == 2); run(d, t, 4, 6, 600); is("calms at 6", d.level == 1);
        run(d, t, 0, 0, 300); is("closed", d.level == 0 && d.fine); run(d, t, 0, 0, 3300); is("fine goes", !d.fine);
        is("trunk never urgent", run(d, t, 16, 40, 9000) == 1); is("no speed", run(new DoorWarn(), t, 1, Double.NaN, 9000) == 0);
        DoorWarn e = new DoorWarn(); run(e, t, 1, 5, 3000); run(e, t, 1, 0, 21500); is("stopped long: gone", e.level == 0);
        // fuel
        is("plenty", FuelPlan.of(800, 80, 48, null).ok); is("no range", !FuelPlan.tight(0, 80, 48) && !FuelPlan.tight(Double.NaN, 80, 48));
        is("short hop does not stop you", !FuelPlan.tight(35, 5, 48)); is("nearly empty does", FuelPlan.tight(15, 5, 48)); is("off", !FuelPlan.tight(15, 5, 0));
        double[] pts = new double[202]; for (int i = 0; i <= 100; i++) { pts[2 * i] = 39; pts[2 * i + 1] = -76 + i * 0.01; }        // 86.5 km east
        List<FuelPlan.Station> l = new ArrayList<FuelPlan.Station>(); for (double[] q : new double[][]{{39.001, -75.9}, {39.002, -75.55}, {39.2, -75.6}, {39.001, -75.2}}) { FuelPlan.Station s = new FuelPlan.Station(); s.lat = q[0]; s.lon = q[1]; l.add(s); }
        FuelPlan.along(pts, l, 1.5); is("far one dropped", l.size() == 3); is("along", Math.abs(l.get(1).at - 38.9) < 0.3 && l.get(1).off < 0.3);
        FuelPlan p = FuelPlan.of(66, 86.5, 48, l); is("tight", !p.ok && p.left < -20 && p.stop == l.get(1)); is("none reachable", FuelPlan.of(9, 86.5, 48, l).stop == null);
        // habits
        Habits h = new Habits(); Calendar c = Calendar.getInstance(); c.set(2026, Calendar.NOVEMBER, 2, 7, 40, 0); long id = 1; double[] home = {39.10, -75.50}, work = {39.20, -75.60}, gym = {39.05, -75.45};
        for (int day = 0; day < 14; day++, c.add(Calendar.DATE, 1)) { int w = c.get(Calendar.DAY_OF_WEEK); boolean we = w == 1 || w == 7; double[] to = we ? gym : work; long a = c.getTimeInMillis() + (day % 3) * 600000L; h.at(id, a, home[0] + 0.0003, home[1]); h.at(id, a + 1500000, to[0], to[1] + 0.0002 * (day % 4)); id++; h.at(id, a + 36000000, to[0], to[1]); h.at(id, a + 37500000, home[0], home[1]); id++; }
        c.set(2026, Calendar.NOVEMBER, 17, 7, 55, 0); Habits.Guess g = h.guess(home[0], home[1], c.getTimeInMillis()); is("tuesday morning: work", g != null && Habits.dist(g.lat, g.lon, work[0], work[1]) < 100 && g.times == 10);
        c.set(2026, Calendar.NOVEMBER, 21, 7, 55, 0); g = h.guess(home[0], home[1], c.getTimeInMillis()); is("saturday: gym", g != null && Habits.dist(g.lat, g.lon, gym[0], gym[1]) < 100);
        c.set(2026, Calendar.NOVEMBER, 17, 13, 0, 0); is("odd hour", h.guess(home[0], home[1], c.getTimeInMillis()) == null); is("odd place", h.guess(39.5, -75, c.getTimeInMillis()) == null);
        File dir = new File(System.getProperty("java.io.tmpdir"), "extras" + System.nanoTime()); dir.mkdirs(); File hf = new File(dir, "h"); Habits.write(hf, h.text() + "t 9 12"); Habits k = new Habits(); k.load(hf); is("saved", k.trips.size() == h.trips.size() && k.text().equals(h.text()));
        // route file
        Track w = new Track(); long t0 = 1780000000000L; for (int i = 0; i < 400; i++) w.add(dir, 7, t0 + i * 1000L, 39 + i * 0.0002, -75, i < 100 || i > 300 ? 60 : 0.5f, i < 90 ? Flow.BATTERY : i < 100 ? Flow.ENGINE : i <= 300 ? Flow.STOPPED : Flow.BATTERY); w.close();
        File tf = Track.file(dir, 7); java.io.FileOutputStream junk = new java.io.FileOutputStream(tf, true); junk.write(new byte[]{1, 2, 3}); junk.close();
        w = new Track(); w.add(dir, 7, t0 + 500000, 39.1, -75, 50, Flow.ENGINE); w.close(); Track.Points q = Track.read(tf); is("points " + q.n, q.n > 250 && q.t0 == t0 && q.ds[q.n - 1] == 5000 && q.st[q.n - 1] == Flow.ENGINE);
        is("time to point", Track.at(q, -5) == 0 && Track.at(q, 1e9f) == q.n - 1 && Math.abs(q.ds[(int) Track.at(q, 500)] - 500) <= 10); int[] b = Track.best(q); is("battery stretch", b != null && q.km[b[1]] - q.km[b[0]] > 1.8 && q.km[b[1]] - q.km[b[0]] < 2.5);
        is("prune", Track.prune(dir, System.currentTimeMillis(), 90) == 0 && Track.prune(dir, System.currentTimeMillis(), 0) == 1);
        // year
        Trips tr = Arrival.demo(System.currentTimeMillis()); c.setTimeInMillis(tr.last().from); YearStats y = YearStats.of(tr, c.get(Calendar.YEAR)); is("year", y.drives >= 1 && Math.abs(y.longest.total().km - 31) < 0.01 || y.drives < 3); is("other year", YearStats.of(tr, 1999).drives == 0 && !YearStats.of(tr, 1999).enough());
        c.set(2026, Calendar.DECEMBER, 31); is("season", YearStats.season(c.getTimeInMillis()) == 2026); c.set(2027, Calendar.JANUARY, 3); is("january", YearStats.season(c.getTimeInMillis()) == 2026); c.set(2027, Calendar.JUNE, 3); is("june", YearStats.season(c.getTimeInMillis()) == 0);
        System.out.println("Extras OK");
        if (x.length < 3) return;
        LimitPack pk = new LimitPack(new File(x[0])); int tx = (int) ((Double.parseDouble(x[2]) + 180) / 0.015), ty = (int) ((Double.parseDouble(x[1]) + 90) / 0.015); long ns = System.nanoTime(); List<LimitPack.Road> r = pk.tile(tx, ty); System.out.println(pk.n + " tiles; here " + (r == null ? "none" : r.size() + " roads, " + (System.nanoTime() - ns) / 1000 + " us")); if (r != null) for (int i = 0; i < Math.min(12, r.size()); i++) System.out.println("  " + r.get(i).name + "  " + (r.get(i).metric ? r.get(i).all + " km/h  " : Math.round(r.get(i).all / 1.609344) + " mph  ") + r.get(i).p[0] + "," + r.get(i).p[1]);
        int roads = 0; for (int i = 0; i < 200; i++) for (int j = 0; j < 200; j++) { List<LimitPack.Road> v = pk.tile(tx - 100 + i, ty - 100 + j); if (v != null) roads += v.size(); } System.out.println("read " + roads + " roads without errors");
    }
}
