package com.stradaos.launcher;

/** Which car it is, the gas-only view, and trips counted without a CAN box. */
public class VehicleTest {
    static int n;
    static void ok(boolean b, String what) { n++; if (!b) throw new AssertionError(what); }
    static void near(double a, double b, double e, String what) { ok(Math.abs(a - b) <= e, what + ": " + a + " not " + b); }

    public static void main(String[] x) {
        // hybrid: only from data or the owner
        ok(!Vehicle.hybridData(-1, -1), "no data"); ok(!Vehicle.hybridData(1, 0), "gas car that answers 0 % pack");
        ok(Vehicle.hybridData(17, -1), "fuel type hybrid gasoline"); ok(Vehicle.hybridData(1, 48), "pack level"); ok(!Vehicle.hybridData(23, -1), "bi-fuel diesel");
        ok(!Vehicle.hybrid(Vehicle.AUTO, false), "unknown is gas"); ok(Vehicle.hybrid(Vehicle.AUTO, true), "seen"); ok(Vehicle.hybrid(Vehicle.HYBRID, false), "chosen"); ok(!Vehicle.hybrid(Vehicle.GAS, true), "chosen gas wins");
        // emblem: made-up serial numbers
        ok("honda".equals(Vehicle.vinBrand("1HGCV3F00LA000000")), "Honda VIN"); ok("".equals(Vehicle.vinBrand("19UUB0000LA000000")), "Acura is not Honda"); ok("".equals(Vehicle.vinBrand("4T1B00000LU000000")), "other maker");
        ok(Vehicle.vinBrand(null) == null && Vehicle.vinBrand("1HG") == null && Vehicle.vinBrand("?????????????????") == null, "not a VIN");
        ok("honda".equals(Vehicle.brand(null, 21)), "box 21"); ok("".equals(Vehicle.brand(null, 5)) && "".equals(Vehicle.brand(null, -1)), "unknown box"); ok("".equals(Vehicle.brand("", 21)), "the VIN wins over the box"); ok("honda".equals(Vehicle.brand("honda", -1)), "VIN alone");

        // gas view: never a battery state
        Flow f = new Flow();
        for (int kmh = 0; kmh < 140; kmh++) for (int g = -1; g <= 40; g++) { int s = f.plain(kmh, g, true); ok(s == Flow.STOPPED || s == Flow.ENGINE || s == Flow.COAST, "gas state " + s); }
        ok(f.plain(Float.NaN, 20, true) == Flow.UNKNOWN, "no speed"); ok(f.plain(0, 20, true) == Flow.STOPPED, "stopped"); ok(f.plain(50, -1, true) == Flow.ENGINE, "no gauge");
        ok(f.plain(50, 40, true) == Flow.COAST && f.plain(50, 37, true) == Flow.COAST && f.plain(50, 30, true) == Flow.ENGINE && f.plain(50, 37, true) == Flow.ENGINE, "coasting does not flicker");
        ok(f.plain(50, 30, false) == Flow.MOVING, "hybrid without the split says only that it moves");
        for (int s = 0; s <= 8; s++) if (s != Flow.UNKNOWN) ok(!Flow.detail(s, false).contains("bater"), "no battery text in gas");

        // 30 min at 60 km/h burning 4.2 L/h: 30 km, 7 L/100 km, no battery share; then StradaOS restarts
        Trips t = new Trips(); Meter m = new Meter();
        long now = 1000, wall = 1767225600000L;
        for (int i = 0; i < 30 * 60 * 5; i++, now += 200, wall += 200) { m.tick(now, 60, 4.2f); t.tick(now, wall, 60, Flow.forTrips(Flow.ENGINE, false), true, m.trip, m.avg, Double.NaN); }
        near(t.now.km, 30, 0.05, "km"); near(t.now.avg(), 7, 0.05, "average"); ok(t.now.share() == null, "no share"); ok(t.drives.size() == 1, "one drive");
        m = new Meter();
        for (int i = 0; i < 10 * 60 * 5; i++, now += 200, wall += 200) { m.tick(now, 60, Float.NaN); t.tick(now, wall, 60, Flow.UNKNOWN, true, m.trip, m.avg, Double.NaN); }
        near(t.now.km, 40, 0.05, "km after restart"); near(t.now.avg(), 7, 0.05, "average untouched without fuel data"); near(t.now.fuelKm, 30, 0.1, "only km with fuel data");
        for (int i = 0; i < 1000; i++, now += 200, wall += 200) { m.tick(now, 1.5f, Float.NaN); t.tick(now, wall, 1.5f, Flow.STOPPED, true, m.trip, m.avg, Double.NaN); }
        near(t.now.km, 40, 0.05, "GPS drift while parked adds nothing");
        System.out.println("VehicleTest: " + n + " checks OK");
    }
}
