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

    /** Vjetar bi izvrnuo kisobran, pa se umjesto DA savjetuje kabanica. */
    boolean raincoat;
    /** Izabrani sati kad je korisnik vani; null ako se gleda cijeli dan. */
    boolean[] out;
    /** Ti sati su za danas prosli, pa se opet gleda ostatak dana. */
    boolean over;
    /** Kad je u izabranim satima suho, a inace nije: prognoza za ostatak dana. */
    Forecast otherwise;
    boolean tomorrow;
    double maxUv;
    /** Najjaci udar vjetra dok pada; 0 u prognozi sacuvanoj za widget. */
    private double storm;

    double gust() { return storm; }

    /** Najvise padavina u jednom satu dok padaju, u mm; 0 ako je suho ili nema sati. */
    double peak() {
        double most = 0;
        for (int h = fromHour; answer != NO && hours != null && h < toHour; h++) {
            int i = at(h);
            if (i >= 0) most = Math.max(most, hours.mm[i]);
        }
        return most;
    }

    /** Kad pocinju padavine, u sekundama. */
    long starts() { return dayEnd - 86400L + fromHour * 3600L; }
    /** Svi sati; nema ih u prognozi sacuvanoj za widget. */
    Hours hours;

    /** Prognoza po satima. Oznaka vremena je kraj sata. */
    static final class Hours {
        final long[] time;
        final int[] prob, code, wet;
        final double[] mm, temp, gust, uv;
        final long offset;

        Hours(long[] time, int[] prob, double[] mm, int[] code, int[] wet, double[] temp, double[] gust, double[] uv,
              long offset) {
            this.time = time; this.prob = prob; this.mm = mm; this.code = code; this.wet = wet;
            this.temp = temp; this.gust = gust; this.uv = uv; this.offset = offset;
        }

        int level(int i) { return Forecast.level(prob[i], mm[i], wet[i]); }
    }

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
                + "|" + alsoTo + "|" + dayEnd + "|" + raincoat;
    }

    /** null ako tekst nije ispravan. */
    static Forecast load(String s) {
        String[] p = s.split("\\|");
        if (p.length != 14 && p.length != 15) return null; // 14 je iz verzije 2.9
        try {
            Forecast f = new Forecast(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Double.parseDouble(p[2]),
                    Integer.parseInt(p[3]), Integer.parseInt(p[4]), Boolean.parseBoolean(p[5]), Boolean.parseBoolean(p[6]),
                    Double.parseDouble(p[7]), Double.parseDouble(p[8]), State.valueOf(p[9]),
                    p[10].isEmpty() ? null : State.valueOf(p[10]), Integer.parseInt(p[11]), Integer.parseInt(p[12]));
            f.dayEnd = Long.parseLong(p[13]);
            f.raincoat = p.length > 14 && Boolean.parseBoolean(p[14]);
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
        return evaluate(new Hours(time, prob, mm, code, wet, temp, gust, new double[time.length], utcOffset), now, null);
    }

    /** Uz outing se gledaju samo sati kad je korisnik vani, dok ih danas jos ima. */
    static Forecast evaluate(Hours all, long now, Outing outing) {
        long[] time = all.time;
        int[] prob = all.prob, code = all.code, wet = all.wet;
        double[] mm = all.mm, temp = all.temp, gust = all.gust;
        long day = (now + all.offset) / 86400L, dayStart = day * 86400L - all.offset;
        long dayEnd = dayStart + 86400L;
        boolean[] out = outing == null ? null : outing.of(day), skip = new boolean[time.length];
        boolean left = false;
        for (int i = 0; i < time.length; i++) {
            skip[i] = time[i] <= now || time[i] > dayEnd;
            if (skip[i] || out == null) continue;
            if (out[(int) ((time[i] - dayStart - 1) / 3600)]) left = true;
            else skip[i] = true;
        }
        if (out != null && !left) {
            Forecast f = evaluate(all, now, null);
            f.over = true;
            return f;
        }
        double uv = 0, storm = 0;
        int answer = NO, maxProb = 0, from = -1, to = -1, seen = 0;
        double total = 0, min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        boolean snow = false, rain = false, wind = false;
        for (int i = 0; i < time.length; i++) {
            if (skip[i]) continue;
            seen++;
            uv = Math.max(uv, all.uv[i]);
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
            if (skip[i] || level(prob[i], mm[i], wet[i]) != answer) continue;
            storm = Math.max(storm, gust[i]);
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
        f.hours = all;
        f.out = out;
        f.maxUv = uv;
        f.storm = storm;
        f.raincoat = answer == YES && rain && storm >= 60 && !f.blizzard();
        if (out != null && answer == NO) {
            Forecast whole = evaluate(all, now, null);
            if (whole.answer != NO) f.otherwise = whole;
        }
        return f;
    }

    /** Isti podaci, a novi izbor sati. */
    Forecast again(long now, Outing outing) {
        try {
            Forecast f = evaluate(hours, now, outing);
            f.source = source;
            return f;
        } catch (IllegalArgumentException e) { // dan je u medjuvremenu prosao
            return this;
        }
    }

    /** Prognoza za dan poslije ovog; null ako je nema. */
    Forecast next(Outing outing) {
        try {
            Forecast f = evaluate(hours, dayEnd, outing);
            f.tomorrow = true;
            return f;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Mjesto u podacima za sat koji pocinje u hour tog dana; -1 ako ga nema. */
    int at(int hour) {
        long end = dayEnd - 86400L + (hour + 1) * 3600L;
        for (int i = 0; i < hours.time.length; i++) if (hours.time[i] == end) return i;
        return -1;
    }

    /** Najduzi suh period od 7 do 22 h, bez proslih sati. Prazno ako je sve suho, a null ako nista nije. */
    int[] dry(long now) {
        int from = -1, best = -1, to = -1;
        boolean all = true;
        int first = 7, last = 22;
        if (now >= dayEnd - 86400L + last * 3600L) last = 24; // kasno uvece ostatak dana
        for (int h = first; h <= last; h++) {
            int i = h == last ? -1 : at(h);
            if (h < last && (i < 0 || hours.time[i] <= now)) continue;
            if (i >= 0 && hours.level(i) == NO) {
                if (from < 0) from = h;
                continue;
            }
            if (i >= 0) all = false;
            if (from >= 0 && h - from > to - best) {
                best = from;
                to = h;
            }
            from = -1;
        }
        return best < 0 ? null : all ? new int[0] : new int[]{best, to};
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

    /** Duza rijec od DA i NE, pa ide manjim slovima. */
    boolean longTitle() { return blizzard() || raincoat; }

    String title(String lang) {
        if (raincoat) return Text.get(lang, Text.K.RAINCOAT).toUpperCase(Locale.ROOT);
        if (blizzard()) return Text.get(lang, Text.K.BLIZZARD).toUpperCase(Locale.ROOT);
        return answerText(lang);
    }

    String subtitle(String lang) {
        if (blizzard()) return Text.get(lang, Text.K.NO_USE);
        if (raincoat) return Text.get(lang, Text.K.TOO_WINDY);
        if (tomorrow && answer == NO) return Text.get(lang, Text.K.NOT_TOMORROW);
        if (answer == YES) return Text.get(lang, snow ? Text.K.TAKE_SNOW : Text.K.TAKE);
        return Text.get(lang, answer == MAYBE ? Text.K.TAKE_MAYBE : Text.K.NOT_NEEDED);
    }

    private String when(String lang) {
        String s = answer == NO ? Text.get(lang, state.text()) : Text.during(lang, state.text(), fromHour, toHour);
        return also == null ? s : s + "\n" + Text.during(lang, also.text(), alsoFrom, alsoTo);
    }

    String temperature(String lang) {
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
        if (strongWind && answer != NO && !blizzard() && !raincoat) s.append('\n').append(Text.get(lang, Text.K.WIND));
        if (answer == NO && maxUv >= 6) s.append('\n').append(Text.get(lang, Text.K.UV, Math.round(maxUv)));
        if (out != null) s.append('\n').append(Text.get(lang, Text.K.OUT_ONLY, Outing.text(out)));
        if (otherwise != null) s.append('\n').append(Text.get(lang, Text.K.OTHERWISE, otherwise.weather(lang)));
        return s.toString();
    }
}
