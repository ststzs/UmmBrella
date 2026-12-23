package ba.kisobran.app;
public class UpdateTest {
    static void check(String n, boolean a, boolean b) { if (a != b) throw new AssertionError(n); System.out.println("ok  " + n); }
    public static void main(String[] x) {
        check("2.3 poslije 2.2", Update.newer("v2.3", "2.2"), true);
        check("ista verzija", Update.newer("v2.2", "2.2"), false);
        check("starija", Update.newer("v2.1", "2.2"), false);
        check("2.10 poslije 2.9", Update.newer("v2.10", "2.9"), true);
        check("2.2.1 poslije 2.2", Update.newer("2.2.1", "2.2"), true);
        check("2.2.0 je 2.2", Update.newer("v2.2.0", "2.2"), false);
        check("nepoznata oznaka", Update.newer("test", "2.2") || Update.newer("v3-beta", "2.2") || Update.newer("", "2.2"), false);
        check("jos rano", Update.due(1000, 1000 + 23 * Update.HOUR, Update.CHECK_MS), false);
        check("prosao dan", Update.due(1000, 1000 + 24 * Update.HOUR, Update.CHECK_MS), true);
        check("sat vracen", Update.due(5000, 1000, Update.CHECK_MS), true);
        check("tudja adresa", Update.trusted("https://example.com/a.apk") || Update.trusted("http://github.com/a.apk") || Update.trusted("https://github.com/a.zip"), false);
    }
}
