package ba.kisobran.app;

import java.util.Locale;

/** Odluka o kisobranu. Bez Android zavisnosti, da se moze testirati na JVM-u. */
public final class Forecast {
    public static final int NO = 0, MAYBE = 1, YES = 2;

    public final int answer;
    public final int maxProb;
    public final double totalMm;
    /** Sati (0-24) prvog perioda u kojem se ocekuju padavine; -1 ako ga nema. */
    public final int fromHour, toHour;
    public final boolean snow, strongWind;
    public final double minTemp, maxTemp;
    /** Odakle su podaci, za prikaz na ekranu. */
    public String source = "Open-Meteo";

    private Forecast(int answer, int maxProb, double totalMm, int fromHour, int toHour,
                     boolean snow, boolean strongWind, double minTemp, double maxTemp) {
        this.answer = answer; this.maxProb = maxProb; this.totalMm = totalMm;
        this.fromHour = fromHour; this.toHour = toHour; this.snow = snow;
        this.strongWind = strongWind; this.minTemp = minTemp; this.maxTemp = maxTemp;
    }

    /**
     * Gleda samo ostatak dana. Padavine sa oznakom vremena t vaze za sat PRIJE t,
     * pa se uzimaju oznake poslije "now", zakljucno sa ponoci.
     */
    public static Forecast evaluate(long[] time, int[] prob, double[] mm, int[] code,
                                    int[] wet, double[] temp, double[] gust, long now, long utcOffset) {
        long dayStart = (now + utcOffset) / 86400L * 86400L - utcOffset;
        long dayEnd = dayStart + 86400L;
        int answer = NO, maxProb = 0, from = -1, to = -1, seen = 0;
        double total = 0, min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        boolean snow = false, rain = false, wind = false;
        for (int i = 0; i < time.length; i++) {
            if (time[i] <= now || time[i] > dayEnd) continue;
            seen++;
            int level = level(prob[i], mm[i], wet[i]);
            maxProb = Math.max(maxProb, prob[i]);
            total += mm[i];
            min = Math.min(min, temp[i]);
            max = Math.max(max, temp[i]);
            if (gust[i] >= 50) wind = true;
            if (level > NO) {
                if (isSnow(code[i])) snow = true; else rain = true;
            }
            int end = (int) ((time[i] - dayStart) / 3600);
            if (level > answer) {
                answer = level; from = end - 1; to = end;
            } else if (level == answer && level > NO && to == end - 1) {
                to = end;
            }
        }
        if (seen == 0) throw new IllegalArgumentException("Nema prognoze za danas");
        return new Forecast(answer, maxProb, total, from, to, snow && !rain, wind, min, max);
    }

    /** wet = koliko modela za taj sat predvidja bilo kakve padavine. */
    static int level(int prob, double mm, int wet) {
        if (prob >= 50 || wet >= 2 || (mm >= 0.3 && prob >= 30)) return YES;
        if (prob >= 20 || wet >= 1) return MAYBE;
        return NO;
    }

    /** Rosulja, kisa, snijeg ili grmljavina, i kad je kolicina mala. */
    static boolean isWet(double mm, int code) { return mm >= 0.1 || code >= 51; }

    static boolean isSnow(int c) { return (c >= 71 && c <= 77) || c == 85 || c == 86; }

    String title(String lang) {
        return Text.get(lang, answer == YES ? Text.K.YES : answer == MAYBE ? Text.K.MAYBE : Text.K.NO);
    }

    String subtitle(String lang) {
        if (answer == YES) return Text.get(lang, snow ? Text.K.TAKE_SNOW : Text.K.TAKE);
        return Text.get(lang, answer == MAYBE ? Text.K.TAKE_MAYBE : Text.K.NOT_NEEDED);
    }

    private String when(String lang) {
        return Text.get(lang, snow ? Text.K.SNOW : Text.K.RAIN,
                String.format(Locale.ROOT, "%02d:00–%02d:00", fromHour, toHour));
    }

    private String temperature(String lang) {
        long lo = Math.round(minTemp), hi = Math.round(maxTemp);
        return lo == hi ? "" + lo : Text.get(lang, Text.K.RANGE, lo, hi);
    }

    /** Kratko, za obavjestenje. */
    String brief(String lang) {
        return (answer == NO ? "" : when(lang) + " · ") + Text.get(lang, Text.K.CHANCE, maxProb)
                + " · " + temperature(lang) + " °C";
    }

    String details(String lang) {
        StringBuilder s = new StringBuilder();
        if (answer != NO) s.append(when(lang)).append('\n');
        s.append(Text.get(lang, Text.K.CHANCE, maxProb)).append('\n');
        if (totalMm >= 0.1) {
            s.append(Text.get(lang, Text.K.AMOUNT, Text.decimal(lang, totalMm))).append('\n');
        }
        s.append(Text.get(lang, Text.K.TEMP, temperature(lang)));
        if (strongWind && answer != NO) s.append('\n').append(Text.get(lang, Text.K.WIND));
        return s.toString();
    }
}
