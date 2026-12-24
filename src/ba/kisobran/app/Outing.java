package ba.kisobran.app;

/** Sati kad je korisnik obicno vani. Bez Android zavisnosti. */
final class Outing {
    boolean on, weekends = true;
    /** Sat po pocetku: 8 znaci od 08:00 do 09:00. */
    final boolean[] hours = new boolean[24];

    /** Dok nista nije izabrano, odlazak na posao i povratak. */
    static Outing load(String s) {
        Outing o = new Outing();
        String[] p = s == null ? new String[0] : s.split("\\|", -1);
        if (p.length != 3 || p[2].length() != 24) {
            for (int h : new int[]{7, 8, 15, 16}) o.hours[h] = true;
            return o;
        }
        o.on = p[0].equals("1");
        o.weekends = p[1].equals("1");
        for (int i = 0; i < 24; i++) o.hours[i] = p[2].charAt(i) == '1';
        return o;
    }

    String save() {
        StringBuilder s = new StringBuilder(on ? "1|" : "0|").append(weekends ? "1|" : "0|");
        for (boolean h : hours) s.append(h ? '1' : '0');
        return s.toString();
    }

    /** Sati koji se gledaju tog dana (dani od 1.1.1970, cetvrtak), ili null kad se gleda cijeli dan. */
    boolean[] of(long epochDay) {
        if (!on || (!weekends && (epochDay + 3) % 7 >= 5)) return null;
        for (boolean h : hours) if (h) return hours.clone();
        return null;
    }

    /** Npr. "07–09, 15–17". */
    static String text(boolean[] hours) {
        StringBuilder s = new StringBuilder();
        for (int h = 0; h < 24; h++) {
            if (!hours[h]) continue;
            int to = h;
            while (to < 24 && hours[to]) to++;
            if (s.length() > 0) s.append(", ");
            s.append(String.format(java.util.Locale.ROOT, "%02d–%02d", h, to));
            h = to;
        }
        return s.toString();
    }
}
