package com.stradaos.launcher;

/**
 * Qué carro es, según lo que él mismo dice: la marca (para el emblema) y si es híbrido (para el flujo de energía).
 * Sin datos no se adivina: sin marca y de gasolina. Java puro (ver VehicleTest).
 */
final class Vehicle {
    private Vehicle() { }

    /** Ajuste «Motor del carro». */
    static final int AUTO = 0, HYBRID = 1, GAS = 2;

    /**
     * ¿Dice el escáner OBD que es híbrido? Tipo de combustible (PID 51, SAE J1979) de 17 a 22, o una carga de la batería
     * híbrida (PID 5B) mayor que cero: algunos carros de gasolina contestan ese dato siempre en cero.
     */
    static boolean hybridData(int fuelType, float packPct) { return fuelType >= 17 && fuelType <= 22 || packPct > 0; }

    /** Lo que eligió el dueño manda; en automático, solo si alguna vez llegó un dato de híbrido. */
    static boolean hybrid(int choice, boolean seen) { return choice == HYBRID || choice == AUTO && seen; }

    /** Inicios de VIN de los autos Honda. Los de Acura (19U, JH4, 5J8…) llevan otro emblema y no están. */
    private static final String HONDA = " 1HG 2HG 3HG 2HK 3CZ 5FN 5FP 5J6 7FA 19X 93H JHL JHM LHG LVH MAK MRH SHH SHS ";

    /** Marca según el VIN: "honda", "" si es otra que no tiene emblema, o null si no es un VIN. */
    static String vinBrand(String vin) {
        if (vin == null) return null;
        String v = vin.trim().toUpperCase(java.util.Locale.US);
        if (!v.matches("[A-HJ-NPR-Z0-9]{17}")) return null;
        return HONDA.contains(" " + v.substring(0, 3) + " ") ? "honda" : "";
    }

    /** El VIN (vinBrand) es del carro; la caja CAN solo dice para qué marca es. "" = sin emblema. */
    static String brand(String byVin, int canType) { return byVin != null ? byVin : canType == Mtc.HONDA ? "honda" : ""; }
}
