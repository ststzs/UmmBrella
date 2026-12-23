package ba.kisobran.app;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Kada i za koju verziju ponuditi novi APK. Bez Android zavisnosti, da se moze testirati na JVM-u. */
final class Update {
    static final long HOUR = 60 * 60 * 1000L;
    static final long CHECK_MS = 24 * HOUR, REMIND_MS = 3 * 24 * HOUR;

    private Update() { }

    /** Da li je oznaka releasa, npr. "v2.10", novija od instalirane verzije, npr. "2.9". */
    static boolean newer(String tag, String installed) {
        int[] a = numbers(tag), b = numbers(installed);
        if (a == null || b == null) return false;
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0, y = i < b.length ? b[i] : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    /** Oznaka bez "v"; null ako nije u obliku brojeva sa tackama. */
    static String version(String tag) {
        String s = tag.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        return s.matches("\\d{1,6}(\\.\\d{1,6}){0,3}") ? s : null;
    }

    private static int[] numbers(String tag) {
        String s = version(tag);
        if (s == null) return null;
        String[] p = s.split("\\.");
        int[] n = new int[p.length];
        for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(p[i]);
        return n;
    }

    /** Proslo je dovoljno vremena, ili je sat na telefonu vracen unazad. */
    static boolean due(long last, long now, long gap) { return now < last || now - last >= gap; }

    /** Preuzima se samo APK sa GitHuba. */
    static boolean trusted(String url) { return url.startsWith("https://github.com/") && url.endsWith(".apk"); }

    /** Otisak iz GitHubovog odgovora, npr. "sha256:55c3..."; prazno ako ga nema. */
    static String digest(String s) { return s.matches("sha256:[0-9a-f]{64}") ? s.substring(7) : ""; }

    static String sha256(InputStream in) throws IOException {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(String.format("%02x", x & 255));
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    static int percent(long done, long size) { return size <= 0 ? 0 : (int) Math.min(100, done * 100 / size); }
}
