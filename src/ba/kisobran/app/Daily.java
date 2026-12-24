package ba.kisobran.app;

import java.util.Calendar;
import java.util.TimeZone;

/** Racunanje vremena dnevnog obavjestenja. Bez Android zavisnosti. */
final class Daily {
    /** Koliko poslije zakazanog vremena jos ima smisla nadoknaditi propusteno. */
    static final long CATCH_UP_MS = 4 * 3600_000L;

    static long today(long now, int minutes, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    static long next(long now, int minutes, TimeZone tz) {
        long t = today(now, minutes, tz);
        if (t > now) return t;
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(t);
        c.add(Calendar.DAY_OF_MONTH, 1);
        return today(c.getTimeInMillis(), minutes, tz);
    }

    /** Telefon je bio ugasen u zakazano vrijeme, a danas jos nije provjereno. */
    static boolean missed(long now, int minutes, String lastDone, TimeZone tz) {
        long t = today(now, minutes, tz);
        return now >= t && now - t < CATCH_UP_MS && !day(now, tz).equals(lastDone);
    }

    static final int WATCH_END = 21 * 60;
    static final long WATCH_MS = 3600_000L, ALERT_GAP_MS = 3 * 3600_000L;

    /** Sljedeca provjera naglih promjena: svaki sat od jutarnjeg termina do 21 h. */
    static long nextWatch(long now, int minutes, TimeZone tz) {
        long first = today(now, minutes, tz) + WATCH_MS, t = Math.max(first, now + WATCH_MS);
        return t <= today(now, WATCH_END, tz) ? t : next(now, minutes, tz) + WATCH_MS;
    }

    /** MOZDA ne spusta DA, da se ne javlja zbog malih kolebanja prognoze. */
    static int remember(int previous, int answer) {
        return previous == Forecast.YES && answer == Forecast.MAYBE ? previous : answer;
    }

    /** Jutarnje obavjestenje: MOZDA samo ako je ukljuceno, ali mecavu uvijek javi. */
    static boolean worthTelling(int answer, boolean blizzard, boolean maybeToo) {
        return answer == Forecast.YES || (answer == Forecast.MAYBE && (maybeToo || blizzard));
    }

    static boolean suddenRain(int previous, int answer, long sinceLastAlert) {
        return answer == Forecast.YES && previous != Forecast.YES && sinceLastAlert >= ALERT_GAP_MS;
    }

    /** Oko 5 km: ista prognoza, pa nema smisla javljati dvaput. */
    static boolean near(double lat1, double lon1, double lat2, double lon2) {
        return Math.abs(lat1 - lat2) < 0.05 && Math.abs(lon1 - lon2) < 0.07;
    }

    /** Od 15. decembra do 14. januara, zakljucno. */
    static boolean festive(long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        int m = c.get(Calendar.MONTH), d = c.get(Calendar.DAY_OF_MONTH);
        return (m == Calendar.DECEMBER && d >= 15) || (m == Calendar.JANUARY && d <= 14);
    }

    static int hour(long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        return c.get(Calendar.HOUR_OF_DAY);
    }

    static String day(long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }
}
