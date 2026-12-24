package ba.kisobran.app;
import java.nio.file.*;
import java.util.*;
public class FactsTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); System.out.println("ok  " + what); }
    public static void main(String[] a) throws Exception {
        long seed = 5;
        boolean all = true, apart = true;
        for (int round = 0; round < 500; round++) {
            Set<Integer> s = new HashSet<>();
            int[] o = Facts.order(seed);
            for (int i : o) s.add(i);
            all &= s.size() == Facts.COUNT && Collections.min(s) == 0 && Collections.max(s) == Facts.COUNT - 1;
            seed = Facts.reseed(seed);
            apart &= Facts.order(seed)[0] != o[Facts.COUNT - 1];
        }
        ok(all, "svih 100 prije ponavljanja");
        ok(apart, "novi krug ne pocinje zadnjom");
        ok(Facts.open('m') == 0 && Facts.open('a') == 1 && Facts.open('ü') == 1 && Facts.open('я') == 1 && Facts.open(' ') < 0.1f, "usta po slovu");
        ok(Facts.times("1.400 a.")[2] < 0.1f && Facts.times("a. b")[2] > 0.25f, "tacka u broju nije kraj");
        for (String l : Text.CODES) {
            List<String> f = Files.readAllLines(Paths.get("assets/facts/" + l + ".txt"));
            if (f.size() != Facts.COUNT || new HashSet<>(f).size() != Facts.COUNT) throw new AssertionError(l + " " + f.size());
            float longest = 0;
            for (String s : f) {
                float[] t = Facts.times(s);
                for (int i = 0; i < s.length(); i++) {
                    float o = Facts.open(s.charAt(i));
                    if (t[i + 1] < t[i] || o < 0 || o > 1) throw new AssertionError(l + " " + s);
                }
                longest = Math.max(longest, t[s.length()]);
                if (s.isEmpty() || s.length() > 95 || !s.equals(s.trim())) throw new AssertionError(l + " " + s);
            }
            ok(longest > 2.5f && longest < 5.5f, "zanimljivosti " + l + ", najduza " + longest + " s");
        }
    }
}
