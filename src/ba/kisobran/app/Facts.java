package ba.kisobran.app;

import java.text.Normalizer;
import java.util.Random;

/** Zanimljivosti o kisobranima: redoslijed bez ponavljanja, i kojom brzinom i kako ih lik izgovara. */
final class Facts {
    static final int COUNT = 100;
    /** Tri dodira, svaki najvise ovoliko poslije prethodnog. */
    static final int TAPS = 3;
    static final long TAP_MS = 650;

    /** Izmijesane sve zanimljivosti; isto sjeme uvijek daje isti redoslijed. */
    static int[] order(long seed) {
        int[] a = new int[COUNT];
        for (int i = 0; i < COUNT; i++) a[i] = i;
        Random r = new Random(seed);
        for (int i = COUNT - 1; i > 0; i--) {
            int j = r.nextInt(i + 1), t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
        return a;
    }

    /** Sjeme za sljedeci krug, takvo da se zadnja zanimljivost ne ponovi odmah. */
    static long reseed(long seed) {
        int last = order(seed)[COUNT - 1];
        do seed = seed * 31 + 7; while (order(seed)[0] == last);
        return seed;
    }

    private static boolean wide(char c) { return c >= 0x2E80 && c <= 0xFFEF; }

    /** Koliko sekundi traje izgovor jednog znaka. */
    static float pace(char c) {
        if (Character.isLowSurrogate(c)) return 0;
        int type = Character.getType(c);
        if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK || type == Character.FORMAT) return 0;
        if (".:?!。？！।؟".indexOf(c) >= 0) return 0.25f;
        if (",;，、；،".indexOf(c) >= 0) return 0.16f;
        return wide(c) ? 0.11f : 0.042f;
    }

    /** Kad se koji znak pojavi; zadnji broj je kraj. Tacka u broju nije kraj recenice. */
    static float[] times(String s) {
        float[] at = new float[s.length() + 1];
        for (int i = 0; i < s.length(); i++) {
            boolean number = i > 0 && i + 1 < s.length() && Character.isDigit(s.charAt(i - 1)) && Character.isDigit(s.charAt(i + 1));
            at[i + 1] = at[i] + (number ? 0.042f : pace(s.charAt(i)));
        }
        return at;
    }

    /** Koliko dugo gotov tekst stoji. */
    static float reading(String s) {
        float n = 0;
        for (int i = 0; i < s.length(); i++) n += pace(s.charAt(i)) == 0 ? 0 : wide(s.charAt(i)) ? 3 : 1;
        return Math.max(2.4f, 1.4f + n * 0.045f);
    }

    /** Koliko su usta otvorena na ovom znaku, od 0 do 1. */
    static float open(char c) {
        if (!Character.isLetterOrDigit(c)) return pace(c) == 0 ? 0.5f : 0.05f;
        char b = Character.toLowerCase(Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).charAt(0));
        if ("mbpмбп".indexOf(b) >= 0) return 0;
        if ("aeouаеэоуяюәөұү".indexOf(b) >= 0) return 1;
        if ("iyrиыріø".indexOf(b) >= 0) return 0.55f;
        if (b < 0x590) return 0.34f; // ostala latinica i cirilica
        return new float[]{0.95f, 0.3f, 0.7f, 0.1f}[b * 7 % 4]; // pisma bez jasnih samoglasnika: samo ritam
    }

    private Facts() { }
}
