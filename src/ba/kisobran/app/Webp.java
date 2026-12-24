package ba.kisobran.app;

import java.io.ByteArrayOutputStream;
import java.util.List;

/** Slaze gotove WebP slicice u jednu pokretnu sliku, jer Android to sam ne umije. */
final class Webp {
    /** Svaka slicica je cijela slika iste velicine; ponavlja se bez kraja. */
    static byte[] animate(List<byte[]> frames, int w, int h, int ms) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        put(body, "WEBP");
        put(body, "VP8X");
        number(body, 10, 4);
        number(body, 2, 4); // pokretna, bez providnosti
        number(body, w - 1, 3);
        number(body, h - 1, 3);
        put(body, "ANIM");
        number(body, 6, 4);
        number(body, 0, 4);
        number(body, 0, 2);
        for (byte[] frame : frames) {
            int at = picture(frame), size = 8 + padded(frame, at);
            put(body, "ANMF");
            number(body, 16 + size, 4);
            number(body, 0, 6); // od gornjeg lijevog ugla
            number(body, w - 1, 3);
            number(body, h - 1, 3);
            number(body, ms, 3);
            number(body, 2, 1); // zamijeni prethodnu slicicu
            body.write(frame, at, size);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        put(out, "RIFF");
        number(out, body.size(), 4);
        out.write(body.toByteArray(), 0, body.size());
        return out.toByteArray();
    }

    /** Gdje u fajlu pocinje sama slika ("VP8 " ili "VP8L"). */
    private static int picture(byte[] f) {
        for (int at = 12; at + 8 <= f.length; at += 8 + padded(f, at)) {
            if (f[at] == 'V' && f[at + 1] == 'P' && f[at + 2] == '8' && f[at + 3] != 'X') return at;
        }
        throw new IllegalArgumentException("Nije WebP");
    }

    private static int padded(byte[] f, int at) {
        int size = 0;
        for (int i = 3; i >= 0; i--) size = size << 8 | f[at + 4 + i] & 0xFF;
        if (size < 0 || size > f.length - at - 8) throw new IllegalArgumentException("Prekinut WebP");
        return size + (size & 1);
    }

    private static void put(ByteArrayOutputStream o, String s) { for (char c : s.toCharArray()) o.write(c); }

    private static void number(ByteArrayOutputStream o, int v, int bytes) {
        for (int i = 0; i < bytes; i++) o.write(i < 4 ? v >> 8 * i : 0);
    }

    private Webp() { }
}
