package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

/**
 * Pantallas Microntek / HCT (Dasaita, Xtrons…; app de sistema {@code android.microntek.canbus}): datos del carro que
 * manda la caja CAN, sin escáner OBD-II.
 *
 * <p>La app CAN de fábrica reenvía las tramas de la caja con el aviso {@code com.microntek.sync}, dato
 * {@code byte[] syncdata = [orden, largo, datos…]}, sin permisos. Aquí solo se escucha: nunca se le pide ni se le manda
 * nada a la caja.</p>
 *
 * <p>La misma orden significa otra cosa en otra caja, así que solo se leen los tipos conocidos
 * ({@code Settings.System last_canbustype}). Hoy: el 21 (Honda), visto en una Dasaita G13 (QCM6125, Android 13) con un
 * Accord híbrido 2020. Viaje A, autonomía y consumo promedio coincidieron con el tablero; del clima se vieron
 * encendido, A/C y ventilador. Esa caja no manda RPM ni velocidad, y las puertas solo las usa la pantalla.</p>
 */
final class Mtc extends BroadcastReceiver {

    static final String PKG = "android.microntek.canbus";
    static final String SYNC = "com.microntek.sync";
    static final String CAN_TYPE = "last_canbustype";
    static final int HONDA = 21;

    private static Boolean detected;

    /** ¿Tiene la app CAN de Microntek / HCT? Se calcula una vez. */
    static boolean detect(Context c) {
        if (detected != null) return detected;
        boolean d = false;
        try { c.getPackageManager().getPackageInfo(PKG, 0); d = true; } catch (Throwable ignored) { }
        detected = d;
        return d;
    }

    /** Lo que ya se supo con {@link #detect}, sin Context. */
    static boolean seen() { return detected != null && detected; }

    /** Tipo de caja CAN elegido en la pantalla, o -1 si no se sabe. */
    static int canType(Context c) {
        try {
            return android.provider.Settings.System.getInt(c.getContentResolver(), CAN_TYPE, -1);
        } catch (Throwable e) { return -1; }
    }

    static boolean known(int canType) { return canType == HONDA; }

    /** Ajuste «Probar con esta caja»: leer una caja desconocida como la 21. Apagado: la misma orden puede ser otra cosa. */
    static final String TRY = "mtc_try";

    /** Lo último que mandó la caja, siempre en métricas. Java puro, para poder probarlo sin Android. */
    static final class Car {
        private static final double MI = 1.609344, MPG = 235.214583;   // mpg de EE. UU. ↔ L/100 km
        /** Autonomía (km), viaje A (km) y consumo promedio del viaje (L/100 km); NaN = la caja no lo ha mandado. */
        double range = Double.NaN, trip = Double.NaN, avg = Double.NaN;
        /** Clima: 1 encendido, 0 apagado, -1 sin datos. */
        int clima = -1;
        boolean ac;
        int fan;
        /** Salida del aire (vidrio, cara, pies), recirculación y automático. Vistos: pies, A/C y la recirculación, que llega al revés (bit 20 = aire de afuera); lo demás es como lo lee la app de fábrica. */
        boolean up, mid, down, recirc, auto;
        /** Temperatura elegida a cada lado, como la manda el carro; {@link #HI}, {@link #LO} o -1 sin dato. */
        int tempL = -1, tempR = -1;
        boolean fahrenheit;
        static final int HI = 0xFF, LO = 0;
        /** ¿Sale aire? */
        boolean blows() { return clima == 1 && fan > 0; }

        /** Una temperatura, de -1 a 1: 60 °F frío, 72 °F neutro, 84 °F caliente. */
        static float warm(int v) { return v == HI ? 1 : v == LO ? -1 : v < 0 ? 0 : Math.max(-1, Math.min(1, (v - 72) / 12f)); }

        /** Lo que sopla con esa temperatura elegida: sin A/C no puede salir frío, solo fresco de afuera. */
        float air(int v) { float w = warm(v); return ac ? w : Math.max(0, w); }

        /** La caja habla pero la app CAN de fábrica dejó de pasar las puertas, las luces y la reversa: no se sabe cómo están. */
        boolean deaf;
        /** Alguien acaba de cambiar el clima: lo apaga quien muestra el aviso. */
        boolean climaNews;
        private int climaKey;
        private boolean climaSeen;
        long frames;
        /** Aguja del consumo instantáneo, de 0 a {@link #ECO_MAX} (llena = casi sin gastar); -1 sin datos. Llega 10 o más veces por segundo. */
        int eco = -1;
        static final int ECO_MAX = 40;

        /** Puertas abiertas: 1 conductor, 2 pasajero, 4 atrás izquierda, 8 atrás derecha, 16 cajuela, 32 capó. */
        /** Asientos con calefacción, 0 a 3. La caja tipo 21 no lo manda, comprobado en el carro: siempre 0, y con 0 el icono no se ve. */
        int seatL, seatR;
        /** Direccionales: 1 izquierda, 2 derecha, 3 las dos. */
        int turn;
        int doors;
        boolean reverse;
        /** Luces: 1 encendidas, 0 apagadas, -1 sin datos. */
        int lights = -1;
        /** Volante en grados (izquierda +); la caja solo lo manda en reversa. */
        float wheel = Float.NaN;
        /** Lo último que llegó de cada una, para comprobar qué significa. */
        boolean front;
        String raw21 = "", raw24 = "", raw29 = "", rawD1 = "";

        /** Tramas que la pantalla no reenvía con el aviso: solo por {@link Raw}. */
        void extra(byte[] b) {
            if (b == null || b.length < 4 || b.length < (b[1] & 0xFF) + 2) return;
            int cmd = b[0] & 0xFF, x = u(b, 0), y = u(b, 1);
            if (cmd == 0x24) {
                raw24 = hex(x) + " " + hex(y);
                doors = ((x & 0x40) != 0 ? 1 : 0) | ((x & 0x80) != 0 ? 2 : 0) | ((x & 0x10) != 0 ? 4 : 0) | ((x & 0x20) != 0 ? 8 : 0) | ((x & 0x08) != 0 ? 16 : 0) | ((x & 0x04) != 0 ? 32 : 0);
                reverse = (y & 0x01) != 0;
                lights = (y & 0x04) != 0 ? 1 : 0;
                if (!reverse) wheel = Float.NaN;
            } else if (cmd == 0x29) {
                raw29 = hex(x) + " " + hex(y);
                wheel = (short) (y << 8 | x) * 0.1f;
            } else if (cmd == 0xD1) {
                rawD1 = hex(x) + " " + hex(y);
                turn = ((y & 0x04) != 0 ? 1 : 0) | ((y & 0x80) != 0 ? 2 : 0);       // visto en el carro; las dos juntas, las de parqueo, es una suposición
            }
        }

        /**
         * Se cortó el enlace de {@link #extra}: una puerta o la reversa no pueden quedarse «abiertas» en la pantalla, porque la alerta
         * sonaría todo el viaje. Al volver, la caja repite las puertas cada 5 s. Las luces se dejan: cambiarían el tema de noche. true si cambió algo.
         */
        boolean lost() {
            boolean ch = doors != 0 || reverse || turn != 0 || !Float.isNaN(wheel);
            doors = 0; reverse = false; turn = 0; wheel = Float.NaN;
            return ch;
        }

        private static String hex(int v) { return String.format("%02X", v); }

        /** Lee una trama de la caja 21. true si cambió algo de lo que se muestra. */
        boolean frame(byte[] b) {
            if (b == null || b.length < 2) return false;
            int len = b[1] & 0xFF;
            if (b.length < len + 2) return false;
            int cmd = b[0] & 0xFF;
            if (cmd == 0x33 && len == 0x0F) { frames++; return trip(b); }
            if (cmd == 0x21 && (len == 6 || len == 9)) { frames++; return clima(b); }
            return false;
        }

        private static int u(byte[] b, int d) { return b[d + 2] & 0xFF; }     // byte de datos «d»

        /**
         * d1: el carro manda de 1 a 41, pero la caja solo pasa 5 bits, así que 33…41 llegan como 1…9. Se deshace con la
         * lectura anterior (la aguja se mueve de a poco): 10…31 y 0 (= 32) no dejan dudas y corrigen cualquier salto perdido.
         */
        private void eco(int raw) {
            if (raw > 31) { eco = -1; return; }
            int v = raw == 0 ? 32 : raw;
            if (raw >= 1 && raw <= 9 && eco >= 0 && Math.abs(v + 32 - (eco + 1)) < Math.abs(v - (eco + 1))) v += 32;
            eco = v - 1;
        }

        /** d2-3 promedio ×0,1 · d8-10 viaje A ×0,1 · d11-12 autonomía · d13 unidades. Todo en FF = sin dato. */
        private boolean trip(byte[] b) {
            eco(u(b, 1));
            int un = u(b, 13);
            int a = u(b, 2) << 8 | u(b, 3), t = u(b, 8) << 16 | u(b, 9) << 8 | u(b, 10), r = u(b, 11) << 8 | u(b, 12);
            double nr = r == 0xFFFF ? Double.NaN : (un & 0x80) != 0 ? r * MI : r;
            double nt = t == 0xFFFFFF ? Double.NaN : (un & 0x40) != 0 ? t * 0.1 * MI : t * 0.1;
            double na = Double.NaN;
            if (a != 0xFFFF && a != 0) {
                double v = a * 0.1;
                na = (un & 0x08) != 0 ? v : (un & 0x04) != 0 ? 100 / v : MPG / v;
            }
            boolean ch = Double.compare(nr, range) != 0 || Double.compare(nt, trip) != 0 || Double.compare(na, avg) != 0;
            range = nr; trip = nt; avg = na;
            return ch;
        }

        /** d0: 80 encendido, 40 A/C · d1: ventilador en los 4 bits bajos (el bit 10 solo abre el aviso de la pantalla). */
        private boolean clima(byte[] b) {
            int on = (u(b, 0) & 0x80) != 0 ? 1 : 0, f = u(b, 1) & 0x0F;
            boolean c = (u(b, 0) & 0x40) != 0;
            boolean ch = on != clima || c != ac || f != fan;
            clima = on; ac = c; fan = f;
            recirc = (u(b, 0) & 0x20) == 0; auto = (u(b, 0) & 0x08) != 0;
            up = (u(b, 1) & 0x80) != 0; mid = (u(b, 1) & 0x40) != 0; down = (u(b, 1) & 0x20) != 0;
            tempL = u(b, 2); tempR = u(b, 3); fahrenheit = (u(b, 4) & 0x01) != 0;
            // solo el desempañador: la caja lo marca aparte (d4, bit 80) y puede no decir por dónde sale el aire ni a qué nivel
            front = on == 1 && (u(b, 4) & 0x80) != 0;
            if (on == 1 && !up && !mid && !down && (front || f > 0)) up = true;
            if (front) up = true;
            if (on == 1 && f == 0 && up && !mid && !down) fan = f = 7;
            raw21 = hex(u(b, 0)) + " " + hex(u(b, 1)) + " " + hex(u(b, 2)) + " " + hex(u(b, 3)) + " " + hex(u(b, 4));
            // la primera trama solo cuenta como cambio si la caja pide mostrarlo (bit 10); al apagar, las temperaturas llegan en 0
            int key = on == 0 ? 0 : ((u(b, 0) & 0xE8) << 24 | (u(b, 1) & 0xEF) << 16 | tempL << 8 | tempR) ^ (front ? 0x1234567 : 0);
            boolean news = climaSeen ? key != climaKey : (u(b, 1) & 0x10) != 0;
            climaKey = key; climaSeen = true;
            if (news) climaNews = true;
            return ch || news;
        }
    }

    /**
     * Cuándo volver a engancharse. La caja 21 habla cada 2 s por el servicio, también estacionado: 15 s sin nada es un enlace muerto.
     * Visto en el carro (CAN Probe): la pantalla se apagó y volvió, y el servicio siguió ahí sin mandar nada. Java puro, para probarlo.
     */
    static final class Silence {
        static final long SILENT = 15000, MOST = 60000;
        private long heard, next;
        int tries;

        Silence(long now) { heard = now; }

        /** at: cuándo llegó la última trama (0 = ninguna). true = hay que soltarse y engancharse de nuevo, cada vez más espaciado. */
        boolean retry(long now, long at) {
            if (at > heard) { heard = at; tries = 0; next = 0; }
            if (now - heard < SILENT || now < next) return false;
            next = now + Math.min(MOST, SILENT * ++tries);
            return true;
        }
    }

    /**
     * Cuándo soltar las puertas un rato. Al apagarse o entrar en reposo la pantalla cierra las apps a la fuerza, sin avisarle a cada una; si
     * justo entonces la app CAN nos está hablando, se atasca (ver {@link Raw#watch}). En la Dasaita pasaron 1,9 s entre la primera señal
     * y el cierre, y la pantalla «se encendió» antes de cerrarnos: por eso se vuelve por tiempo y no con ese aviso. Java puro, para probarlo.
     */
    static final class Hold {
        static final String BOOTCHECK = "com.microntek.bootcheck", CLASS = "class";
        /** Tras el aviso de apagado, y tras salir del inicio (abrir otra app se ve igual que el comienzo de un apagado). */
        static final long POWER = 10000, AWAY = 4000;
        private long until;
        private boolean held;

        /** ¿Este aviso dice que la pantalla se apaga? */
        static boolean off(String action, String cls) {
            return BOOTCHECK.equals(action) ? "poweroff".equals(cls) : Intent.ACTION_SCREEN_OFF.equals(action) || Intent.ACTION_SHUTDOWN.equals(action);
        }

        void take(long now, long ms) { held = true; until = Math.max(until, now + ms); }
        void drop() { held = false; until = 0; }
        boolean held() { return held; }
        /** ¿Ya se puede volver? Con la pantalla apagada no. */
        boolean over(long now, boolean lit) { return held && lit && now >= until; }
    }

    /**
     * Las demás tramas (puertas, luces, reversa, volante), directo del servicio de la app CAN de fábrica, que las ofrece sin
     * permisos. Solo se usa «avísame» (2) y «ya no» (3): las otras llamadas le escriben a la caja y no se tocan nunca.
     */
    private final class Raw implements android.content.ServiceConnection {
        private static final String SERVICE = "android.microntek.canbus.aidl.CanBusServiceInf", CALLBACK = "android.microntek.canbus.aidl.ICanBusAidlCallBack";
        private final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        private android.os.IBinder box;
        private Silence silence;
        private volatile long heardAt;
        /** Avisos de la caja por el otro camino ({@link #SYNC}) desde la última trama de este. */
        private volatile int others;
        private long since;
        private boolean resting = true;

        void open() {
            hold.drop(); h.removeCallbacks(again);
            silence = new Silence(android.os.SystemClock.elapsedRealtime());
            heardAt = 0; others = 0; resting = false;
            since = android.os.SystemClock.elapsedRealtime();
            bind();
            h.removeCallbacks(watch); h.postDelayed(watch, 5000);
        }

        /**
         * Cada 5 s: si el enlace se quedó mudo, se suelta y se engancha otra vez, con un aviso («callback») nuevo. Eso sirve si el servicio
         * solo olvidó a quién avisar. También se ha visto que recibe la caja y no le pasa nada a nadie: por lo que se lee en esa app, se atasca
         * si quien escucha muere justo cuando le está hablando, y solo la destraba reiniciar la pantalla. Por eso se dice ({@link Car#deaf}).
         */
        private final Runnable watch = new Runnable() { public void run() {
            if (!on) return;
            if (silence.retry(android.os.SystemClock.elapsedRealtime(), heardAt)) {
                if (heardAt > 0) relinks++;
                unbind();
                if (car.lost()) listener.onCarData();
                bind();
            }
            // cada aviso del otro camino es una trama que también debió llegar por este
            boolean deaf = known(type) && box != null && others >= 3 && android.os.SystemClock.elapsedRealtime() - Math.max(heardAt, since) >= 20000;
            if (deaf != car.deaf) { car.deaf = deaf; listener.onCarData(); }
            h.postDelayed(this, 5000);
        }};

        /** La direccional no se queda prendida si dejan de llegar datos. */
        private final Runnable dark = new Runnable() { public void run() { if (car.turn != 0) { car.turn = 0; if (on) listener.onCarData(); } } };
        private final Runnable back = new Runnable() { public void run() { if (on && car.deaf) { car.deaf = false; listener.onCarData(); } } };

        private void bind() {
            try {
                // 0 y no BIND_AUTO_CREATE: se une al servicio si ya está andando; nunca lo arranca
                ctx.bindService(new Intent("com.microntek.canbusserver").setComponent(new android.content.ComponentName(PKG, PKG + ".CanBusServer")), this, 0);
            } catch (Throwable e) { if (silence.tries == 0) Guard.log("Microntek CAN, enlace: " + e); }
        }

        void close() { resting = true; hold.drop(); h.removeCallbacks(again); h.removeCallbacks(watch); unbind(); }

        private final Hold hold = new Hold();
        /** Suelta las puertas un rato. Si ya se soltaron para instalar, no: eso vuelve con {@link #wake}. */
        void hold(long ms, String why) {
            if (resting && !hold.held()) return;
            if (!resting) { android.util.Log.i("StradaMtc", "suelta las puertas: " + why); resting = true; h.removeCallbacks(watch); unbind(); }
            hold.take(android.os.SystemClock.elapsedRealtime(), ms);
            h.removeCallbacks(again); h.postDelayed(again, 1000);
        }
        private final Runnable again = new Runnable() { public void run() {
            if (!on || !hold.held()) return;
            if (!hold.over(android.os.SystemClock.elapsedRealtime(), lit())) { h.postDelayed(this, 1000); return; }
            android.util.Log.i("StradaMtc", "vuelve a escuchar las puertas");
            open();
        } };
        @SuppressWarnings("deprecation") private boolean lit() {
            try { return ((android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE)).isScreenOn(); } catch (Throwable e) { return true; }
        }

        private void unbind() {
            if (box != null) call(3, callback);
            box = null;
            callback = null;
            try { ctx.unbindService(this); } catch (Throwable ignored) { }      // también si no había servicio: Android guarda el pedido igual
        }

        /** La app de fábrica espera cada respuesta: se copia y se vuelve enseguida. */
        private final class Callback extends android.os.Binder {
            @Override protected boolean onTransact(int code, android.os.Parcel d, android.os.Parcel r, int flags) throws android.os.RemoteException {
                if (code == INTERFACE_TRANSACTION) { if (r != null) r.writeString(CALLBACK); return true; }
                if (code < 1 || code > 2) return super.onTransact(code, d, r, flags);
                d.enforceInterface(CALLBACK);
                if (code == 1) {
                    byte[] b = d.createByteArray();     // 2E orden largo datos… suma
                    if (this == callback && b != null && b.length > 2) { heardAt = android.os.SystemClock.elapsedRealtime(); others = 0; if (car.deaf) h.post(back); }
                    int c = b == null || b.length < 5 || (b[0] & 0xFF) != 0x2E ? 0 : b[1] & 0xFF;
                    if (c == 0x24 || c == 0x29 || c == 0xD1) {
                        int sum = 0;
                        for (int i = 1; i < b.length - 1; i++) sum += b[i] & 0xFF;
                        if (((sum ^ 0xFF) & 0xFF) == (b[b.length - 1] & 0xFF)) {
                            final byte[] f = java.util.Arrays.copyOfRange(b, 1, b.length - 1);
                            h.post(new Runnable() { public void run() { if (on && Callback.this == callback) {
                                car.extra(f);
                                h.removeCallbacks(dark);
                                if (car.turn != 0) h.postDelayed(dark, 7000);       // encendida se repite cada 2 s
                                listener.onCarData();
                            } } });
                        }
                    }
                }
                if (r != null) r.writeNoException();
                return true;
            }
        }

        private volatile Callback callback;

        private void call(int code, Callback to) {
            android.os.Parcel d = android.os.Parcel.obtain(), r = android.os.Parcel.obtain();
            try { d.writeInterfaceToken(SERVICE); d.writeStrongBinder(to); box.transact(code, d, r, 0); r.readException(); }
            catch (Throwable e) { if (silence.tries == 0) Guard.log("Microntek CAN, enlace: " + e); }     // en los reintentos no: llenaría el registro
            finally { d.recycle(); r.recycle(); }
        }

        @Override public void onServiceConnected(android.content.ComponentName n, android.os.IBinder s) {
            try { if (!on || !SERVICE.equals(s.getInterfaceDescriptor())) return; } catch (Throwable e) { return; }
            box = s;
            callback = new Callback();
            call(2, callback);
        }
        @Override public void onServiceDisconnected(android.content.ComponentName n) { box = null; }
    }

    private final Raw link = new Raw();
    /** Veces que el enlace se quedó mudo y hubo que engancharse de nuevo, para el diagnóstico. */
    private static int relinks;

    interface Listener { void onCarData(); }   // en el hilo principal

    final Car car = new Car();
    /** El carro que se está escuchando, para quien dibuja fuera de Main ({@link VolumeFace}); null si no hay datos. */
    static volatile Car live;
    /** Tipo de caja al empezar a escuchar. */
    final int type;
    /** ¿Se sabe leer (o se está probando)? Si no, no se escucha nada. */
    final boolean reads;
    private final Context ctx;
    private final Listener listener;
    private boolean on;

    Mtc(Context c, Listener l) {
        ctx = c.getApplicationContext();
        listener = l;
        type = canType(c);
        reads = known(type) || type >= 0 && c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean(TRY, false);
    }

    void start() {
        if (on || !reads) return;
        IntentFilter f = new IntentFilter(SYNC);
        if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(this, f, Context.RECEIVER_EXPORTED);
        else ctx.registerReceiver(this, f);
        on = true;
        try {
            IntentFilter p = new IntentFilter(Hold.BOOTCHECK);
            p.addAction(Intent.ACTION_SCREEN_OFF); p.addAction(Intent.ACTION_SHUTDOWN);
            if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(power, p, Context.RECEIVER_EXPORTED); else ctx.registerReceiver(power, p);
        } catch (Throwable e) { Guard.log("Microntek CAN: " + e); }
        live = car;
        link.open();
    }

    void stop() {
        if (on) {
            try { ctx.unregisterReceiver(this); } catch (Throwable ignored) { }
            try { ctx.unregisterReceiver(power); } catch (Throwable ignored) { }
        }
        on = false;
        if (live == car) live = null;
        link.close();
    }

    /** Antes de instalar otra versión: deja de escuchar las puertas, para no irse a mitad de una llamada de la app CAN. */
    void rest() { if (on) link.close(); }
    /** Y si al final no se instaló, vuelve. */
    void wake() { if (on && link.resting && !link.hold.held()) link.open(); }
    /** El inicio dejó de verse: otra app, o la pantalla que se apaga. */
    void away() { if (on) link.hold(Hold.AWAY, "salió del inicio"); }

    private final BroadcastReceiver power = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        try {
            String a = i.getAction(), k = Hold.BOOTCHECK.equals(a) ? i.getStringExtra(Hold.CLASS) : null;
            if (k != null) android.util.Log.i("StradaMtc", a + " " + k);
            if (on && Hold.off(a, k)) link.hold(Hold.POWER, k == null ? a : k);
        } catch (Throwable e) { Guard.log("Microntek CAN: " + e); }
    } };

    @Override public void onReceive(Context c, Intent i) {
        try {
            link.others++;
            if (on && car.frame(i.getByteArrayExtra("syncdata"))) listener.onCarData();
        } catch (Throwable e) { Guard.log("Microntek CAN: " + e); }
    }

    /** Una línea para el diagnóstico. */
    static String report(Context c) {
        return "Pantalla Microntek / HCT: " + (detect(c) ? "sí" : "no") + " · caja CAN: " + canType(c) + " · enlaces de nuevo: " + relinks;
    }
}
