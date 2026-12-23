package ba.kisobran.app;
import java.time.*; import java.util.TimeZone;
public class DailyTest {
    static final TimeZone TZ = TimeZone.getTimeZone("Europe/Sarajevo");
    static long at(String s) { return LocalDateTime.parse(s).atZone(TZ.toZoneId()).toInstant().toEpochMilli(); }
    static void next(String now, String want) {
        if (Daily.next(at(now), 420, TZ) != at(want)) throw new AssertionError(now);
        System.out.println("ok  sljedeci termin " + now + " -> " + want);
    }
    static void missed(String now, String done, boolean want) {
        if (Daily.missed(at(now), 420, done, TZ) != want) throw new AssertionError(now);
        System.out.println("ok  propusteno " + now + " = " + want);
    }
    static void watch(String now, String want) { check("provjera " + now, Daily.nextWatch(at(now), 420, TZ) == at(want), true); }
    static void check(String n, boolean got, boolean want) {
        if (got != want) throw new AssertionError(n);
        System.out.println("ok  " + n);
    }
    public static void main(String[] a) {
        next("2026-12-23T06:59:59", "2026-12-23T07:00:00"); next("2026-12-23T07:00:00", "2026-12-24T07:00:00");
        next("2026-12-31T12:00:00", "2027-01-01T07:00:00"); next("2027-03-27T08:00:00", "2027-03-28T07:00:00");
        next("2027-10-30T08:00:00", "2027-10-31T07:00:00");
        watch("2026-12-23T07:00:05", "2026-12-23T08:00:05"); watch("2026-12-23T05:00:00", "2026-12-23T08:00:00");
        watch("2026-12-23T19:59:00", "2026-12-23T20:59:00"); watch("2026-12-23T20:30:00", "2026-12-24T08:00:00");
        check("isto mjesto", Daily.near(44.77, 17.19, 44.78, 17.21), true);
        check("Banja Luka i Prijedor", Daily.near(44.77, 17.19, 44.98, 16.71), false);
        long H = 3600_000L;
        check("NE pa DA", Daily.suddenRain(0, 2, 9 * H), true); check("MOZDA pa DA", Daily.suddenRain(1, 2, 9 * H), true);
        check("DA pa DA", Daily.suddenRain(2, 2, 9 * H), false); check("NE pa MOZDA", Daily.suddenRain(0, 1, 9 * H), false);
        check("prerano opet", Daily.suddenRain(0, 2, H), false); check("nepoznato pa DA", Daily.suddenRain(-1, 2, 9 * H), true);
        check("jutro DA", Daily.worthTelling(2, false, false), true); check("jutro NE", Daily.worthTelling(0, false, true), false);
        check("jutro MOZDA ukljuceno", Daily.worthTelling(1, false, true), true); check("jutro MOZDA iskljuceno", Daily.worthTelling(1, false, false), false);
        check("mecava uvijek", Daily.worthTelling(1, true, false), true);
        check("DA ostaje uz MOZDA", Daily.remember(2, 1) == 2 && Daily.remember(2, 0) == 0, true);
        missed("2026-12-23T08:30:00", "2026-356", true); missed("2026-12-23T08:30:00", "2026-357", false);
        missed("2026-12-23T06:30:00", "2026-356", false); missed("2026-12-23T12:00:00", "2026-356", false);
    }
}
