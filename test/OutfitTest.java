package ba.kisobran.app;

import java.util.List;

public class OutfitTest {
    static final long DAY = 1766534400L;

    static void ok(boolean b, String what) {
        if (!b) throw new AssertionError(what);
        System.out.println("ok  " + what);
    }

    static Forecast f(int code, int prob, double min, double max, double gust, double uv) {
        int n = 48;
        long[] time = new long[n];
        int[] p = new int[n], c = new int[n], w = new int[n];
        double[] mm = new double[n], t = new double[n], g = new double[n], u = new double[n];
        for (int h = 0; h < n; h++) {
            boolean wet = h % 24 >= 9 && h % 24 < 13;
            time[h] = DAY + (h + 1) * 3600L;
            p[h] = wet ? prob : 5;
            c[h] = wet ? code : 0;
            mm[h] = wet && prob >= 50 ? h % 24 == 10 ? 2.4 : 1 : 0;
            t[h] = h % 2 == 0 ? min : max;
            g[h] = gust;
            u[h] = uv;
        }
        return Forecast.evaluate(new Forecast.Hours(time, p, mm, c, w, t, g, u, 0), DAY, null);
    }

    static void is(String want, Forecast f, String what) {
        String got = Outfit.of(f).toString();
        ok(got.equals("[" + want + "]"), what + " " + got);
    }

    public static void main(String[] a) {
        is("SHIRT, SUN_CARE", f(0, 5, 24, 32, 10, 8), "vruce i sunce");
        is("SHIRT, HOODIE", f(0, 5, 15, 21, 10, 3), "blago");
        is("SHIRT, HOODIE, LAYERS", f(0, 5, 10, 25, 10, 3), "velika razlika");
        is("THIN_JACKET", f(0, 5, 11, 15, 10, 1), "svjeze");
        is("JACKET", f(0, 5, 11, 15, 60, 1), "svjeze i vjetar");
        is("JACKET", f(61, 35, 5, 10, 10, 1), "mozda");
        is("WINTER_JACKET, WARM_SET", f(0, 5, -8, -1, 10, 1), "mraz");
        is("HOODIE, WATERPROOF, DRY_SHOES", f(61, 85, 6, 12, 10, 1), "kisa");
        is("SHIRT, WATERPROOF", f(51, 85, 15, 19, 10, 1), "rosulja");
        is("SHIRT, DRY_SHOES", f(61, 85, 24, 30, 10, 1), "ljetna kisa");
        is("HOODIE, RAINCOAT, DRY_SHOES", f(61, 85, 10, 14, 70, 1), "kisa i jak vjetar");
        is("WINTER_JACKET, DRY_SHOES", f(61, 85, 1, 4, 10, 1), "hladna kisa");
        is("WINTER_JACKET, WARM_SET, BOOTS", f(73, 85, -5, 0, 10, 1), "snijeg");
        is("WINTER_JACKET, WARM_SET, BOOTS", f(75, 85, -5, 0, 70, 1), "mecava");
        is("WINTER_JACKET, WARM_SET, BOOTS", f(66, 85, -3, 1, 10, 1), "ledena kisa");
        ok(f(61, 85, 6, 12, 10, 1).peak() == 2.4 && f(0, 5, 6, 12, 10, 1).peak() == 0, "najkisovitiji sat");
        for (Forecast.State s : Forecast.State.values()) {
            int last = -1;
            boolean in = false;
            for (Forecast.State x : Outfit.family(s)) {
                in |= x == s;
                if (Outfit.strength(x) < last) throw new AssertionError("redoslijed " + x);
                last = Outfit.strength(x);
            }
            if (!in || Text.get("sr", Outfit.meaning(s)).isEmpty()) throw new AssertionError(s.name());
        }
        ok(true, "svaka pojava ima porodicu i objasnjenje");
        for (double t = -30; t < 45; t += 1) for (int c : new int[]{0, 51, 61, 65, 66, 73, 75, 95, 96}) for (int g : new int[]{10, 70}) {
            List<Text.K> l = Outfit.of(f(c, c == 0 ? 5 : 85, t, t + 5, g, 7));
            if (l.isEmpty() || new java.util.HashSet<>(l).size() != l.size() || l.size() > 5) throw new AssertionError(t + " " + c + " " + l);
        }
        for (String lang : Text.CODES) System.out.println("ok  " + Outfit.line(lang, f(73, 85, -5, 0, 10, 1)));
    }
}
