package ba.kisobran.app;

import java.util.Locale;

/** Odluka o kisobranu. Bez Android zavisnosti, da se moze testirati na JVM-u. */
public final class Forecast {
    public static final int NO = 0, MAYBE = 1, YES = 2;

    /** Vremenske pojave, od najblaze do najopasnije. Imena su ista kao u Text.K. */
    enum State {
        CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, HEAVY_RAIN, HEAVY_SNOW, FREEZING, THUNDER, HAIL, BLIZZARD;

        Text.K text() { return Text.K.valueOf(name()); }
    }

    public final int answer;
    /** Najcesca pojava u periodu fromHour-toHour, ili u ostatku dana ako nema padavina. */
    public final State state;
    /** Opasnija pojava koja traje krace, npr. grmljavina tokom kisnog dana; null ako je nema. */
    public final State also;
    public final int alsoFrom, alsoTo;
    public final int maxProb;
    public final double totalMm;
    /** Sati (0-24) prvog perioda u kojem se ocekuju padavine; -1 ako ga nema. */
    public final int fromHour, toHour;
    public final boolean snow, strongWind;
    public final double minTemp, maxTemp;
    /** Odakle su podaci, za prikaz na ekranu. */
    public String source = "Open-Meteo";

    /** Kraj dana na koji se odgovor odnosi, po vremenu tog mjesta, u sekundama. */
    long dayEnd;
    /** Starija prognoza se ne prikazuje kao odgovor. */
    static final long KEEP_MS = 3 * 3600_000L;

    /** Da li sacuvana prognoza jos vrijedi. */
    boolean current(long savedAt, long now) {
        return now >= savedAt && now - savedAt <= KEEP_MS && now / 1000 < dayEnd;
    }

    /** Za widget, koji se crta i kad nema interneta. */
    String save() {
        return answer + "|" + maxProb + "|" + totalMm + "|" + fromHour + "|" + toHour + "|" + snow + "|" + strongWind
                + "|" + minTemp + "|" + maxTemp + "|" + state + "|" + (also == null ? "" : also) + "|" + alsoFrom
                + "|" + alsoTo + "|" + dayEnd;
    }

    /** null ako tekst nije ispravan. */
    static Forecast load(String s) {
        String[] p = s.split("\\|");
        if (p.length != 14) return null;
        try {
            Forecast f = new Forecast(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Double.parseDouble(p[2]),
                    Integer.parseInt(p[3]), Integer.parseInt(p[4]), Boolean.parseBoolean(p[5]), Boolean.parseBoolean(p[6]),
                    Double.parseDouble(p[7]), Double.parseDouble(p[8]), State.valueOf(p[9]),
                    p[10].isEmpty() ? null : State.valueOf(p[10]), Integer.parseInt(p[11]), Integer.parseInt(p[12]));
            f.dayEnd = Long.parseLong(p[13]);
            return f;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Forecast(int answer, int maxProb, double totalMm, int fromHour, int toHour,
                     boolean snow, boolean strongWind, double minTemp, double maxTemp,
                     State state, State also, int alsoFrom, int alsoTo) {
        this.answer = answer; this.maxProb = maxProb; this.totalMm = totalMm;
        this.fromHour = fromHour; this.toHour = toHour; this.snow = snow;
        this.strongWind = strongWind; this.minTemp = minTemp; this.maxTemp = maxTemp;
        this.state = state; this.also = also; this.alsoFrom = alsoFrom; this.alsoTo = alsoTo;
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
                State s = state(code[i], gust[i], temp[i], true);
                if (s == State.SNOW || s == State.HEAVY_SNOW || s == State.BLIZZARD) snow = true; else rain = true;
            }
            int end = (int) ((time[i] - dayStart) / 3600);
            if (level > answer) {
                answer = level; from = end - 1; to = end;
            } else if (level == answer && level > NO && to == end - 1) {
                to = end;
            }
        }
        if (seen == 0) throw new IllegalArgumentException("Nema prognoze za danas");

        State[] states = new State[25]; // po satu u kojem pojava zavrsava
        int[] count = new int[State.values().length];
        State worst = null;
        for (int i = 0; i < time.length; i++) {
            if (time[i] <= now || time[i] > dayEnd || level(prob[i], mm[i], wet[i]) != answer) continue;
            int end = (int) ((time[i] - dayStart) / 3600);
            State s = state(code[i], gust[i], temp[i], answer != NO);
            states[end] = s;
            if (answer == NO || (end > from && end <= to)) count[s.ordinal()]++;
            if (worst == null || s.compareTo(worst) > 0) worst = s;
        }
        State main = State.CLEAR;
        for (State s : State.values()) {
            if (count[s.ordinal()] > 0 && count[s.ordinal()] >= count[main.ordinal()]) main = s;
        }
        // Obicna kisa usred rosulje ili oblaci usred vedrog dana nisu vrijedni posebnog reda.
        boolean notable = worst.compareTo(main) > 0 && (worst == State.FOG || worst.compareTo(State.RAIN) > 0);
        int alsoFrom = -1, alsoTo = -1;
        for (int h = 1; notable && h <= 24; h++) {
            if (states[h] != worst) continue;
            if (alsoFrom < 0) alsoFrom = h - 1;
            else if (alsoTo != h - 1) break;
            alsoTo = h;
        }
        Forecast f = new Forecast(answer, maxProb, total, from, to, snow && !rain, wind, min, max,
                main, notable ? worst : null, alsoFrom, alsoTo);
        f.dayEnd = dayEnd;
        return f;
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

    /** WMO oznaka vremena u pojavu. Mecavu Open-Meteo ne oznacava, pa je to snijeg uz udare od 56 km/h. */
    static State state(int c, double gust, double temp, boolean wet) {
        // Modeli predvidjaju padavine, ali ne kazu koje.
        if (wet && c < 51) return temp <= 0 ? State.SNOW : State.RAIN;
        if (isSnow(c)) {
            if (gust >= 56 && c != 71 && c != 77 && c != 85) return State.BLIZZARD;
            return c == 75 || c == 86 ? State.HEAVY_SNOW : State.SNOW;
        }
        if (c >= 96) return State.HAIL;
        if (c == 95) return State.THUNDER;
        if (c == 56 || c == 57 || c == 66 || c == 67) return State.FREEZING;
        if (c == 65 || c == 82) return State.HEAVY_RAIN;
        if (c >= 58) return State.RAIN;
        if (c >= 51) return State.DRIZZLE;
        if (c >= 45) return State.FOG;
        return c == 3 ? State.CLOUDY : c == 2 ? State.PARTLY : State.CLEAR;
    }

    /** Oznaka oko koje se slaze najvise modela; ako je nerijeseno, opasnija. */
    static int agree(int[] codes, int n) {
        int best = 0, votes = 0;
        for (int i = 0; i < n; i++) {
            State s = state(codes[i], 0, 0, false);
            int v = 0;
            for (int j = 0; j < n; j++) if (state(codes[j], 0, 0, false) == s) v++;
            if (v > votes || (v == votes && s.compareTo(state(best, 0, 0, false)) > 0)) {
                best = codes[i];
                votes = v;
            }
        }
        return best;
    }

    /** U mecavi kisobran ne pomaze, pa se umjesto DA pise sama pojava. */
    boolean blizzard() { return answer != NO && state == State.BLIZZARD; }

    String title(String lang) {
        if (blizzard()) return Text.get(lang, Text.K.BLIZZARD).toUpperCase(Locale.ROOT);
        return answerText(lang);
    }

    String subtitle(String lang) {
        if (blizzard()) return Text.get(lang, Text.K.NO_USE);
        if (answer == YES) return Text.get(lang, snow ? Text.K.TAKE_SNOW : Text.K.TAKE);
        return Text.get(lang, answer == MAYBE ? Text.K.TAKE_MAYBE : Text.K.NOT_NEEDED);
    }

    private String when(String lang) {
        String s = answer == NO ? Text.get(lang, state.text()) : Text.during(lang, state.text(), fromHour, toHour);
        return also == null ? s : s + "\n" + Text.during(lang, also.text(), alsoFrom, alsoTo);
    }

    private String temperature(String lang) {
        long lo = Math.round(minTemp), hi = Math.round(maxTemp);
        return lo == hi ? "" + lo : Text.get(lang, Text.K.RANGE, lo, hi);
    }

    /** Jedan red, za spisak mjesta. */
    String weather(String lang) { return when(lang).split("\n")[0]; }

    /** DA, MOZDA ili NE, i u mecavi. */
    String answerText(String lang) {
        return Text.get(lang, answer == YES ? Text.K.YES : answer == MAYBE ? Text.K.MAYBE : Text.K.NO);
    }

    /** Kratko, za obavjestenje. */
    String brief(String lang) {
        return when(lang) + (also == null ? " · " : "\n") + Text.get(lang, Text.K.CHANCE, maxProb)
                + " · " + temperature(lang) + " °C";
    }

    String details(String lang) {
        StringBuilder s = new StringBuilder();
        s.append(when(lang)).append('\n');
        s.append(Text.get(lang, Text.K.CHANCE, maxProb)).append('\n');
        if (totalMm >= 0.1) {
            s.append(Text.get(lang, Text.K.AMOUNT, Text.decimal(lang, totalMm))).append('\n');
        }
        s.append(Text.get(lang, Text.K.TEMP, temperature(lang)));
        if (strongWind && answer != NO && !blizzard()) s.append('\n').append(Text.get(lang, Text.K.WIND));
        return s.toString();
    }
}
