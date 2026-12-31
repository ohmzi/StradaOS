package com.stradaos.launcher;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Computador de viaje. Java puro (se guarda en {@link TripDb}), para poder probarlo con recorridos grabados.
 *
 * <p><b>Nada se guarda dos veces.</b> Hay un solo contador que siempre sube, {@link #now}, como el odómetro. Un recorrido
 * es el valor del contador cuando empezó y cuando terminó; «Viaje A», «Desde la recarga», etc. son solo el valor del
 * contador en un momento (una marca). Lo que se ve es siempre una resta. Reiniciar mueve la marca: no borra nada.</p>
 *
 * <p>Distancia: el viaje A del carro (llega aunque StradaOS esté detrás). Combustible: el carro solo da el promedio de su
 * propio recorrido, así que se despeja: litros = (viaje A − inicio) × promedio. El inicio se conoce cuando el carro borra
 * ese promedio (manda «sin dato»); hasta entonces los kilómetros cuentan, pero sin combustible.</p>
 */
final class Trips {
    /** Sin moverse más de esto, lo que siga es otro recorrido. */
    static final long GAP = 30 * 60000L;
    /** Una pausa más larga no se cuenta como tiempo de manejo aunque siga el mismo recorrido. */
    static final double IDLE_MAX = 300;
    /** Salto de autonomía, sin andar, que se toma por una recarga (km). */
    static final double REFUEL = 60;

    static final int DRIVE = 0, REFUELED = 1, A = 2, B = 3, MONTH = 4, ALL = 5, VIEWS = 6;
    static final String[] NAMES = {"Este recorrido", "Desde la recarga", "Viaje A", "Viaje B", "Este mes", "Todo"};

    /** Lo que se acumula. sec por estado: 0 batería, 1 los dos, 2 motor, 3 cargando, 4 detenido; el tiempo total puede ser mayor (sin GPS no se sabe el estado). */
    static final class Sum {
        double km, fuelKm, timeKm, litres, sec;      // fuelKm y timeKm: kilómetros con el combustible y con el tiempo conocidos, para que los promedios no mientan
        final double[] st = new double[5];

        Sum copy() { Sum s = new Sum(); s.add(this, 1); return s; }
        Sum add(Sum o, int sign) {
            km += sign * o.km; fuelKm += sign * o.fuelKm; timeKm += sign * o.timeKm; litres += sign * o.litres; sec += sign * o.sec;
            for (int i = 0; i < 5; i++) st[i] += sign * o.st[i];
            return this;
        }
        /** Esto menos aquello. */
        Sum minus(Sum o) { return copy().add(o, -1); }
        /** L/100 km, o NaN si no hay de qué sacarlo. */
        double avg() { return fuelKm >= 0.3 && litres > 0.001 ? litres / fuelKm * 100 : Double.NaN; }
        double kmh() { return sec >= 30 && timeKm > 0 ? timeKm / (sec / 3600) : Double.NaN; }
        /** Parte (0 a 1) del tiempo en movimiento con estado conocido: 0 batería, 1 motor (solo o con la batería), 2 cargando. */
        double[] share() {
            double t = st[0] + st[1] + st[2] + st[3];
            return t < 10 ? null : new double[]{st[0] / t, (st[1] + st[2]) / t, st[3] / t};
        }
    }

    static final class Drive {
        long id, from, to;          // hora del reloj
        Sum start, end;             // valor del contador
        Sum total() { return end.minus(start); }
    }

    static final class Mark {
        Sum at = new Sum(), before;     // before: la marca anterior, para deshacer
        long when, beforeWhen;
    }

    Sum now = new Sum();
    /** Del más viejo al más nuevo; el último es el de ahora (o el último que hubo). */
    final List<Drive> drives = new ArrayList<Drive>();
    final Mark[] marks = new Mark[VIEWS];
    // lo último que dijo el carro (se guarda, para seguir la cuenta después de un reinicio)
    double carTrip = Double.NaN, carBase = Double.NaN, carFuel, carRange = Double.NaN, rangeTrip = Double.NaN;
    /** Cambió algo que hay que guardar. */
    boolean dirty;
    /** Se acaba de detectar una recarga (lo borra quien avisa). */
    boolean refueled;

    private long lastTick;
    private double pend;                    // segundos quieto que se cuentan solo si vuelve a andar
    private final double[] pendSt = new double[5];

    Trips() { for (int i = REFUELED; i <= B; i++) marks[i] = new Mark(); }

    // ───────────────────────── lo que se ve ─────────────────────────

    Drive last() { return drives.isEmpty() ? null : drives.get(drives.size() - 1); }

    boolean driving(long wall) { Drive d = last(); return d != null && wall - d.to <= GAP && wall >= d.from; }

    Sum view(int v, long wall) {
        if (v == ALL) return now.copy();
        if (v == DRIVE) { Drive d = last(); return d == null ? new Sum() : d.total(); }
        if (v == MONTH) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(wall);
            c.set(Calendar.DAY_OF_MONTH, 1); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            for (Drive d : drives) if (d.from >= c.getTimeInMillis()) return now.minus(d.start);
            return new Sum();
        }
        return now.minus(marks[v].at);
    }

    /** Cuándo empezó esa vista, o 0. */
    long since(int v) {
        if (v == DRIVE) return last() == null ? 0 : last().from;
        if (v == ALL) return drives.isEmpty() ? 0 : drives.get(0).from;
        return v == MONTH ? 0 : marks[v].when;
    }

    /** Lo que duró el tanque anterior, para compararlo con el surtidor; null si no hay. */
    Sum lastTank() { Mark m = marks[REFUELED]; return m.before == null || m.beforeWhen == 0 ? null : m.at.minus(m.before); }

    void reset(int v, long wall) {
        Mark m = marks[v];
        m.before = m.at; m.beforeWhen = m.when;
        m.at = now.copy(); m.when = wall;
        dirty = true;
    }

    /** Se puede deshacer mientras no se haya andado casi nada desde el reinicio. */
    boolean canUndo(int v) { return v >= REFUELED && v <= B && marks[v].before != null && now.km - marks[v].at.km < 3; }

    void undo(int v) {
        if (!canUndo(v)) return;
        Mark m = marks[v];
        m.at = m.before; m.when = m.beforeWhen;
        m.before = null; m.beforeWhen = 0;
        dirty = true;
    }

    // ───────────────────────── lo que llega ─────────────────────────

    /**
     * Se llama varias veces por segundo. up = reloj que no corre con la pantalla dormida; wall = hora. kmh = NaN sin GPS.
     * trip y range en km, avg en L/100 km (NaN = el carro no lo manda). heard = ya llegó alguna trama de viaje.
     */
    void tick(long up, long wall, float kmh, int state, boolean heard, double trip, double avg, double range) {
        double dt = lastTick == 0 ? 0 : Math.max(0, Math.min(2000, up - lastTick)) / 1000.0;
        lastTick = up;
        double moved = heard ? distance(trip) : 0;
        boolean move = moved > 0 || kmh >= 5;
        if (move) {
            Drive d = last();
            if (d == null || wall - d.to > GAP || wall < d.from) {
                d = new Drive();
                d.id = drives.isEmpty() ? 1 : last().id + 1;
                d.from = wall;
                d.start = now.copy();
                d.end = now;                 // el recorrido de ahora termina donde va el contador
                if (last() != null) last().end = last().end.copy();
                drives.add(d);
                clearPend();
            }
            d.to = wall;
            if (pend <= IDLE_MAX) { now.sec += pend; for (int i = 0; i < 5; i++) now.st[i] += pendSt[i]; }
            clearPend();
            now.sec += dt;
            int k = slot(state);
            if (k >= 0) now.st[k] += dt;
            now.km += moved;
            if (moved < 0.5) now.timeKm += moved;       // un salto es lo que se anduvo con StradaOS cerrado: no se sabe en cuánto tiempo
            dirty = true;
        } else if (driving(wall)) {
            pend += dt;
            int k = slot(state);
            if (k >= 0) pendSt[k] += dt;
        }
        if (heard) {
            fuel(trip, avg, moved);
            refuel(range, trip, wall);
        }
    }

    private void clearPend() { pend = 0; for (int i = 0; i < 5; i++) pendSt[i] = 0; }

    private static int slot(int s) {
        return s == Flow.BATTERY ? 0 : s == Flow.HYBRID ? 1 : s == Flow.ENGINE || s == Flow.ENGINE_CHARGE ? 2 : s == Flow.CHARGING ? 3 : s == Flow.STOPPED ? 4 : -1;
    }

    /** Kilómetros nuevos según el viaje A del carro. Si bajó, lo reiniciaron en el tablero: cuenta lo que lleva desde entonces. */
    private double distance(double trip) {
        if (Double.isNaN(trip)) return 0;
        double old = carTrip;
        if (trip == old) return 0;
        carTrip = trip;
        dirty = true;
        if (Double.isNaN(old)) return 0;                            // la primera vez: de aquí en adelante
        if (trip > old) return trip - old < 1500 ? trip - old : 0;  // también lo que se anduvo con StradaOS cerrado
        carBase = Double.NaN;                                       // el promedio del carro ya no se puede despejar
        rangeTrip = Double.NaN;
        return trip < 2 ? trip : 0;
    }

    private double noFuelKm;     // kilómetros que esperan a saber el combustible

    private void fuel(double trip, double avg, double moved) {
        noFuelKm += moved;
        if (Double.isNaN(trip)) return;
        if (Double.isNaN(avg)) {                                    // el carro empezó un promedio nuevo: se conoce el inicio
            if (carBase != trip || carFuel != 0) { carBase = trip; carFuel = 0; noFuelKm = 0; dirty = true; }
            return;
        }
        if (Double.isNaN(carBase)) return;
        double total = (trip - carBase) * avg / 100;                // litros desde ese inicio
        if (total < carFuel - Math.max(0.12, carFuel * 0.15)) {     // bajó mucho: el carro lo borró sin que se viera
            carBase = Double.NaN;
            noFuelKm = 0;
            return;
        }
        if (total > carFuel) {                                      // el promedio viene redondeado: solo se suma lo que pasa del máximo
            now.litres += total - carFuel;
            carFuel = total;
            dirty = true;
        }
        if (noFuelKm > 0) { now.fuelKm += noFuelKm; noFuelKm = 0; dirty = true; }
    }

    private void refuel(double range, double trip, long wall) {
        if (Double.isNaN(range) || Double.isNaN(trip)) return;
        boolean still = !Double.isNaN(rangeTrip) && trip - rangeTrip < 1 && trip >= rangeTrip;
        if (still && !Double.isNaN(carRange) && range - carRange >= REFUEL) { reset(REFUELED, wall); refueled = true; }
        if (range != carRange || trip != rangeTrip) { carRange = range; rangeTrip = trip; dirty = true; }
    }
}
