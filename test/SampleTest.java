package ba.kisobran.app;

public class SampleTest {
    static void ok(boolean b, String what) {
        if (!b) throw new AssertionError(what);
        System.out.println("ok  " + what);
    }
    public static void main(String[] a) {
        long day = 1766534400L; // 24.12.2025. u ponoc
        for (int i = 0; i < Sample.NAMES.length; i++) {
            String name = Sample.NAMES[i].name();
            for (long offset : new long[]{-18000, 0, 3600, 20700}) for (int m = 0; m < 1440; m += 7) {
                Forecast f = Sample.weather(i, day + m * 60 - offset, offset);
                int want = i < 4 ? Forecast.NO : i == 4 ? Forecast.MAYBE : Forecast.YES;
                boolean good = f.answer == want && f.raincoat == name.equals("RAINCOAT") && f.next(null) != null
                        && (name.equals("MAYBE") || f.raincoat || f.state.name().equals(name)) && Forecast.load(f.save()) != null;
                if (!good) throw new AssertionError(name + " u minuti " + m + ": " + f.save());
            }
            ok(true, "primjer " + name + " u svako doba dana");
        }
    }
}
