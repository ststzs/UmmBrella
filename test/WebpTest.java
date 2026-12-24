package ba.kisobran.app;
import java.util.*;
public class WebpTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); System.out.println("ok  " + what); }
    static byte[] riff(byte[]... chunks) {
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        for (char c : "RIFF0000WEBP".toCharArray()) o.write(c);
        for (byte[] c : chunks) o.write(c, 0, c.length);
        return o.toByteArray();
    }
    static byte[] chunk(String name, int size) {
        byte[] b = new byte[8 + size + size % 2];
        for (int i = 0; i < 4; i++) b[i] = (byte) name.charAt(i);
        b[4] = (byte) size;
        b[5] = (byte) (size >> 8);
        return b;
    }
    static int le(byte[] b, int at, int n) { int v = 0; while (n-- > 0) v = v << 8 | b[at + n] & 255; return v; }
    public static void main(String[] a) {
        byte[] plain = riff(chunk("VP8 ", 301)), extended = riff(chunk("VP8X", 10), chunk("ICCP", 7), chunk("VP8 ", 20));
        byte[] out = Webp.animate(Arrays.asList(plain, extended), 780, 310, 110);
        ok(le(out, 4, 4) == out.length - 8, "duzina fajla");
        List<String> names = new ArrayList<>();
        int last = 0;
        for (int at = 12; at < out.length; at += 8 + le(out, at + 4, 4)) {
            names.add(new String(out, at, 4));
            last = at;
        }
        ok(names.toString().equals("[VP8X, ANIM, ANMF, ANMF]"), "dijelovi " + names);
        ok(le(out, 24, 3) == 779 && le(out, 27, 3) == 309, "velicina");
        ok(new String(out, last + 24, 4).equals("VP8 ") && le(out, last + 20, 3) == 110, "slicica");
        try { Webp.animate(Arrays.asList(new byte[20]), 1, 1, 1); ok(false, "greska"); } catch (IllegalArgumentException e) { ok(true, "nije slika"); }
        ok(Text.join("sr", "DA", "Ponesi kišobran").equals("DA, ponesi kišobran") && Text.join("zh", "要", "带上雨伞").equals("要，带上雨伞"), "spojena recenica");
    }
}
