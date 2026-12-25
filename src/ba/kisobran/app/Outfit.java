package ba.kisobran.app;

import java.util.ArrayList;
import java.util.List;

/** Jacina pojava i preporuka sta obuci. Bez Android zavisnosti, da se moze testirati na JVM-u. */
final class Outfit {
    /** Od najslabije do najjace; pojava se objasnjava uz srodne, da se vidi koliko je jaka. */
    private static final Forecast.State[][] FAMILIES = {
            {Forecast.State.CLEAR, Forecast.State.PARTLY, Forecast.State.CLOUDY},
            {Forecast.State.DRIZZLE, Forecast.State.RAIN, Forecast.State.HEAVY_RAIN},
            {Forecast.State.SNOW, Forecast.State.HEAVY_SNOW, Forecast.State.BLIZZARD},
            {Forecast.State.THUNDER, Forecast.State.HAIL},
            {Forecast.State.FREEZING}, {Forecast.State.FOG}};

    static Forecast.State[] family(Forecast.State s) {
        for (Forecast.State[] f : FAMILIES) for (Forecast.State x : f) if (x == s) return f;
        throw new IllegalArgumentException(s.name());
    }

    /** Od 1 do 5; 0 ako pojava nema jacinu. */
    static int strength(Forecast.State s) {
        switch (s) {
            case DRIZZLE: return 1;
            case RAIN: case SNOW: return 2;
            case HEAVY_RAIN: case HEAVY_SNOW: case FREEZING: case THUNDER: return 4;
            case HAIL: case BLIZZARD: return 5;
            default: return 0;
        }
    }

    static Text.K meaning(Forecast.State s) { return Text.K.valueOf("IS_" + s.name()); }

    /** Sta obuci za sate na koje se prognoza odnosi, od najvaznijeg. */
    static List<Text.K> of(Forecast f) {
        List<Text.K> l = new ArrayList<>();
        double t = (f.minTemp + f.maxTemp) / 2;
        if (f.strongWind && t < 18) t -= 3; // vjetar pojacava hladnocu
        boolean yes = f.answer == Forecast.YES, ice = yes && (is(f, Forecast.State.FREEZING));
        boolean snow = yes && (f.snow || is(f, Forecast.State.SNOW) || is(f, Forecast.State.HEAVY_SNOW) || is(f, Forecast.State.BLIZZARD));
        boolean rain = yes && !(f.snow || f.blizzard());
        boolean shell = rain && (f.raincoat || t < 24); // po vrucini je kisobran dovoljan
        if (t >= 16) {
            l.add(Text.K.SHIRT);
            if (t < 21 && !shell) l.add(Text.K.HOODIE);
        } else if (t >= 11) {
            l.add(shell ? Text.K.HOODIE : Text.K.THIN_JACKET);
        } else if (t >= 4) {
            l.add(shell ? Text.K.HOODIE : Text.K.JACKET);
        } else {
            l.add(Text.K.WINTER_JACKET);
            if (t < 1) l.add(Text.K.WARM_SET);
        }
        if (shell && f.raincoat) l.add(Text.K.RAINCOAT);
        else if (shell && t >= 4) l.add(Text.K.WATERPROOF);
        if (snow || ice) l.add(Text.K.BOOTS);
        else if (rain && (f.state != Forecast.State.DRIZZLE || f.also != null)) l.add(Text.K.DRY_SHOES);
        if (f.maxUv >= 6) l.add(Text.K.SUN_CARE);
        if (f.maxTemp - f.minTemp >= 11) l.add(Text.K.LAYERS);
        return l;
    }

    private static boolean is(Forecast f, Forecast.State s) { return f.state == s || f.also == s; }

    /** Najvaznije u jednom redu, za glavni ekran. */
    static String line(String lang, Forecast f) {
        StringBuilder s = new StringBuilder();
        List<Text.K> l = of(f);
        for (int i = 0; i < Math.min(3, l.size()); i++) s.append(i == 0 ? "" : "\u00A0· ").append(Text.get(lang, l.get(i)));
        return s.toString();
    }
}
