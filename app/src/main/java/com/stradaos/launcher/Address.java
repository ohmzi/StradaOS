package com.stradaos.launcher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

/** Entiende una dirección escrita o dictada: «123 N Main St, Dover, DE 19901» → número 123, calle «north main street». Java puro (ver AddressTest). */
final class Address {
    /** null si no trae número de casa. */
    final String number;
    /** Lo que se busca, en minúsculas y con las abreviaturas completas. */
    final String street;

    private static final HashMap<String, String> LONG = new HashMap<String, String>();
    static {
        String[] a = {"st", "street", "ave", "avenue", "av", "avenue", "rd", "road", "dr", "drive", "ln", "lane", "blvd", "boulevard", "ct", "court", "cir", "circle", "pl", "place", "ter", "terrace", "pkwy", "parkway",
            "hwy", "highway", "sq", "square", "trl", "trail", "tpke", "turnpike", "pike", "pike", "aly", "alley", "expy", "expressway", "fwy", "freeway", "xing", "crossing", "rte", "route", "rt", "route", "n", "north", "s", "south", "e", "east", "w", "west",
            "ne", "northeast", "nw", "northwest", "se", "southeast", "sw", "southwest", "mt", "mount", "ft", "fort", "jct", "junction", "ctr", "center", "plz", "plaza", "hts", "heights", "vly", "valley", "crk", "creek", "rdg", "ridge", "spg", "spring", "bch", "beach"};
        for (int i = 0; i < a.length; i += 2) LONG.put(a[i], a[i + 1]);
    }

    private Address(String n, String s) { number = n; street = s; }

    /** ¿Es «street», «north»…? No sirve para distinguir una calle de otra. */
    static boolean common(String t) { return LONG.containsValue(t); }

    /** Completa las abreviaturas. «St» al principio es «Saint» («St Jones Rd»). */
    static String expand(String folded) {
        String[] t = folded.replace(".", "").split("[\\s,]+");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (t[i].length() == 0) continue;
            String l = i == 0 && t.length > 1 && "st".equals(t[i]) ? "saint" : LONG.get(t[i]);
            if (b.length() > 0) b.append(' ');
            b.append(l == null ? t[i] : l);
        }
        return b.toString();
    }

    /** q ya sin tildes y en minúsculas. */
    static Address parse(String q) {
        String s = q.toLowerCase(Locale.US).trim().replaceAll("\\s+", " ");
        // ciudad, estado y código postal: el mapa no dice de qué ciudad es cada calle; se elige la más cercana
        int c = s.indexOf(',');
        if (c > 0 && s.substring(0, c).trim().contains(" ")) s = s.substring(0, c).trim();
        s = s.replaceAll("\\s+\\d{5}(-\\d{4})?$", "");
        // apartamento o local
        s = s.replaceAll("\\s+(#|apt|apartment|suite|ste|unit)\\s*\\S+$", "");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,6}[a-z]?)\\s+(?=.*[a-z])(.+)$").matcher(s);
        // «1st street» y «7 eleven» no son números de casa: el primero no casa y el segundo se busca también entero
        return m.matches() ? new Address(m.group(1), cut(expand(m.group(2)))) : new Address(null, expand(s));
    }

    private static final java.util.List<String> TYPE = java.util.Arrays.asList("street", "avenue", "road", "drive", "lane", "boulevard", "court", "circle", "place", "terrace", "parkway", "highway", "trail", "turnpike", "pike", "alley", "way", "route"),
        SIDE = java.util.Arrays.asList("north", "south", "east", "west", "northeast", "northwest", "southeast", "southwest");

    /** «oak lane dover delaware», dictado sin comas: hasta el tipo de calle (y su lado o número: «highway 13 north»). */
    private static String cut(String s) {
        String[] t = s.split(" ");
        int e = -1;
        for (int i = 1; i < t.length && e < 0; i++) if (TYPE.contains(t[i])) e = i;
        if (e < 0) return s;
        while (e + 1 < t.length && (TYPE.contains(t[e + 1]) || SIDE.contains(t[e + 1]) || t[e + 1].matches("\\d+[a-z]?"))) e++;
        StringBuilder b = new StringBuilder(t[0]);
        for (int i = 1; i <= e; i++) b.append(' ').append(t[i]);
        return b.toString();
    }

    /** Lo que coincide el nombre de una calle o lugar con lo buscado (0 = nada). */
    static int score(String foldedName, String want) {
        String n = expand(foldedName);
        if (n.length() == 0 || want.length() == 0) return 0;
        if (n.equals(want)) return 140;
        String a = bare(n), b = bare(want);
        // «15 North State» nunca es «15 South State»: son otra casa
        if (!a.equals(n) && !b.equals(want) && !n.substring(0, n.indexOf(' ')).equals(want.substring(0, want.indexOf(' ')))) return a.equals(b) ? 60 : 0;
        if (a.equals(b)) return 128;                       // «main street» y «south main street»
        if (n.startsWith(want)) return 115;
        if (n.contains(want)) return 95;
        String[] t = want.split(" ");
        java.util.List<String> w = java.util.Arrays.asList(n.split(" "));
        for (int i = 0; i < t.length; i++) {
            boolean ok = w.contains(t[i]);
            for (int k = 0; !ok && t[i].length() >= 3 && k < w.size(); k++) ok = w.get(k).startsWith(t[i]);
            if (!ok) return 0;
        }
        return 80;
    }

    private static String bare(String s) { return s.replaceAll("^(north|south|east|west|northeast|northwest|southeast|southwest) ", ""); }

    /** Casas con el número buscado y tramos de la calle, juntados mientras se lee el mapa. Cada casa va con la calle más cercana. */
    static final class Finder {
        static final class Seg { double la, lo, lb, lp; String name; int score; }
        static final class House { double lat, lon; }
        final ArrayList<Seg> segs = new ArrayList<Seg>();
        final ArrayList<House> houses = new ArrayList<House>();
    }
}
