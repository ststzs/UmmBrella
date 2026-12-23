package ba.kisobran.app;
public class ForecastTest {
    static final long OFF = 3600, D = 1766358000L; // 22.12.2025. 00:00 po UTC+1
    static int[] p, c, w; static double[] mm, t, g; static long[] tm;
    static void reset() {
        p = new int[48]; c = new int[48]; w = new int[48]; mm = new double[48]; t = new double[48]; g = new double[48]; tm = new long[48];
        for (int i = 0; i < 48; i++) { tm[i] = D + i * 3600L; t[i] = 5; }
    }
    static Forecast at(double h) { return Forecast.evaluate(tm, p, mm, c, w, t, g, D + (long) (h * 3600), OFF); }
    static void eq(String n, Object a, Object b) {
        if (!a.equals(b)) throw new AssertionError(n + ": " + a + " != " + b);
        System.out.println("ok  " + n);
    }
    public static void main(String[] x) {
        reset(); eq("suvo", at(8).title("sr"), "NE");
        reset(); p[15] = 80; p[16] = 90; mm[15] = 2; mm[16] = 1.5;
        eq("kisa popodne", at(8).title("sr"), "DA");
        eq("period", at(8).fromHour + "-" + at(8).toHour, "14-16");
        eq("kisa vec prosla", at(16.5).title("sr"), "NE");
        eq("jos pada", at(15.5).title("sr"), "DA");
        for (String l : Text.CODES) System.out.println(at(8).title(l) + " | " + at(8).subtitle(l) + " | " + at(8).details(l).replace("\n", " | "));
        reset(); p[30] = 100; mm[30] = 9; eq("kisa tek sutra", at(8).title("sr"), "NE");
        reset(); p[24] = 70; eq("zadnji sat do ponoci", at(23.5).title("sr") + at(23.5).toHour, "DA24");
        reset(); p[12] = 30; eq("mozda", at(8).title("sr"), "MOŽDA");
        reset(); p[12] = 90; c[12] = 73; mm[12] = 1; eq("snijeg", at(8).snow, true);
        p[13] = 90; c[13] = 61; eq("snijeg i kisa", at(8).snow, false);
        reset(); p[10] = 30; p[14] = 70; eq("jaci period", at(8).fromHour, 13);
        reset(); eq("odmah poslije ponoci", at(0.01).title("sr"), "NE");
        reset(); w[17] = 1; eq("jedan model vidi kisu", at(15.9).title("sr"), "MOŽDA");
        reset(); w[17] = 2; p[17] = 18; eq("dva modela, 18 %", at(15.9).title("sr"), "DA");
        reset(); p[17] = 18; eq("nijedan model, 18 %", at(15.9).title("sr"), "NE");
        try { at(60); throw new AssertionError("zastarjelo"); } catch (IllegalArgumentException e) { System.out.println("ok  zastarjeli podaci"); }
    }
}
