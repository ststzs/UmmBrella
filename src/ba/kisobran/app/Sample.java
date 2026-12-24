package ba.kisobran.app;

/** Izmisljene prognoze za panel za testiranje. Bez Android zavisnosti, da se moze testirati na JVM-u. */
final class Sample {
    static final Text.K[] NAMES = {Text.K.CLEAR, Text.K.PARTLY, Text.K.CLOUDY, Text.K.FOG, Text.K.MAYBE, Text.K.DRIZZLE,
            Text.K.RAIN, Text.K.HEAVY_RAIN, Text.K.THUNDER, Text.K.HAIL, Text.K.FREEZING, Text.K.SNOW, Text.K.HEAVY_SNOW,
            Text.K.BLIZZARD, Text.K.RAINCOAT};
    private static final int[] CODE = {0, 2, 3, 45, 61, 51, 61, 65, 95, 96, 66, 73, 75, 75, 61};
    /** Od ovog primjera nadalje kisobran sigurno treba. */
    private static final int WET = 5;

    /** Pada od ovog sata, najvise cetiri sata; sutra od 7 do 11. */
    static Forecast weather(int which, long now, long offset) {
        long start = Math.floorDiv(now + offset, 86400L) * 86400L - offset;
        int hour = (int) ((now - start) / 3600), n = 72;
        boolean cold = which >= 10 && which <= 13, dry = which < 4;
        long[] time = new long[n];
        int[] prob = new int[n], code = new int[n], wet = new int[n];
        double[] mm = new double[n], temp = new double[n], gust = new double[n], uv = new double[n];
        for (int h = 0; h < n; h++) {
            int from = h < 24 ? hour : 7;
            boolean now4 = h % 24 >= from && h % 24 < from + 4;
            time[h] = start + (h + 1) * 3600L;
            prob[h] = dry || !now4 ? 5 : which < WET ? 35 : 85 - h % 3 * 4;
            mm[h] = now4 && which >= WET ? which == 5 ? 0.3 : which == 7 || which == 12 || which == 13 ? 4 : 1.2 : 0;
            code[h] = dry || now4 ? CODE[which] : 3;
            temp[h] = (cold ? -4 : 12) + 5 * Math.sin((h - 9) / 24.0 * Math.PI * 2);
            gust[h] = which >= 13 ? 75 : 15;
            uv[h] = which == 0 && h % 24 > 8 && h % 24 < 16 ? 7 : 0;
        }
        Forecast f = Forecast.evaluate(new Forecast.Hours(time, prob, mm, code, wet, temp, gust, uv, offset), now, null);
        f.source = "TEST";
        return f;
    }
}
