package ba.kisobran.app;
public class TextTest {
    static String spec(String s) { return s.replaceAll("%%", "").replaceAll("[^%]*(%[ds])?", "$1"); }
    public static void main(String[] a) {
        int n = Text.K.values().length;
        if (Text.ALL.length != Text.CODES.length || Text.NAMES.length != Text.CODES.length ) throw new AssertionError("jezici");
        for (int i = 0; i < Text.CODES.length; i++) if (Text.flag(i).length() != 4) throw new AssertionError("zastavica");
        for (int l = 0; l < Text.CODES.length; l++) {
            if (Text.ALL[l].length != n) throw new AssertionError(Text.CODES[l] + " " + Text.ALL[l].length + " != " + n);
            for (int k = 0; k < n; k++) {
                if (Text.ALL[l][k].isEmpty() || !spec(Text.ALL[l][k]).equals(spec(Text.ALL[0][k])))
                    throw new AssertionError(Text.CODES[l] + " " + Text.K.values()[k]);
            }
            System.out.println("ok  jezik " + Text.CODES[l] + ": " + Text.get(Text.CODES[l], Text.K.BELL_AT, "07:00")
                    + " / " + Text.get(Text.CODES[l], Text.K.CHANCE, 80));
        }
    }
}
