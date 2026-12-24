package ba.kisobran.app;
import com.sun.net.httpserver.*; import java.net.*; import java.util.*;
public class OutingTest {
    static void eq(String n, Object a, Object b) { if (!String.valueOf(a).equals(String.valueOf(b))) throw new AssertionError(n + ": " + a + " != " + b); System.out.println("ok  " + n); }
    static Forecast at(double h, Outing o) { return Forecast.evaluate(new Forecast.Hours(ForecastTest.tm, ForecastTest.p, ForecastTest.mm, ForecastTest.c, ForecastTest.w, ForecastTest.t, ForecastTest.g, uv, 3600), ForecastTest.D + (long) (h * 3600), o); }
    static double[] uv = new double[48];
    static void rain(int from, int to) { for (int i = from + 1; i <= to; i++) { ForecastTest.p[i] = 90; ForecastTest.c[i] = 61; ForecastTest.mm[i] = 1; } }
    static String s(int[] d) { return Arrays.toString(d); }
    public static void main(String[] a) throws Exception {
        Outing o = Outing.load(null); eq("pocetni sati", Outing.text(o.hours) + o.on + o.weekends, "07–09, 15–17falsetrue");
        o.on = true; o.weekends = false; o = Outing.load(o.save()); eq("sacuvano", Outing.text(o.hours) + o.on + o.weekends, "07–09, 15–17truefalse"); eq("neispravno", Outing.load("1|x").on, false);
        ForecastTest.reset(); rain(11, 13); long now = ForecastTest.D + 6 * 3600;
        Forecast f = at(6, o); eq("kisa dok je na poslu", f.answer + " " + f.otherwise.answer + " " + f.details("en").split("\n", 4)[3].replace("\n", " | "), "0 2 Only for when you're out: 07–09, 15–17 | At other times: Rain · 11:00–13:00");
        eq("bez izbora sati", at(6, null).answer, 2);
        rain(8, 9); f = at(6, o); eq("kisa na putu", f.answer + " " + f.fromHour + "-" + f.toHour, "2 8-9");
        ForecastTest.reset(); rain(8, 9); rain(15, 16); eq("razdvojeni periodi se ne spajaju", at(6, o).fromHour + "-" + at(6, o).toHour, "8-9");
        ForecastTest.reset(); rain(19, 21); f = at(17.5, o); eq("poslije zadnjeg izlaska", f.answer + " " + f.over + " " + (f.out == null), "2 true true");
        eq("ponedjeljak i subota", (o.of(20444) != null) + " " + (o.of(20442) != null) + " " + (o.of(20443) != null), "true false false");
        o.weekends = true; eq("subota ukljucena", o.of(20442) != null, true); Arrays.fill(o.hours, false); eq("nijedan sat", o.of(20444), null);
        o.hours[23] = true; ForecastTest.reset(); rain(23, 24); eq("zadnji sat dana", at(6, o).answer, 2);
        ForecastTest.reset(); eq("sve suho", s(at(6, null).dry(now)), "[]"); rain(0, 24); eq("nista suho", s(at(6, null).dry(now)), "null");
        ForecastTest.reset(); rain(9, 13); rain(15, 18); eq("najduzi suh period", s(at(6, null).dry(now)), "[18, 22]"); eq("tokom dana", s(at(13.5, null).dry(ForecastTest.D + (long) (13.5 * 3600))), "[18, 22]");
        rain(17, 24); eq("od trenutnog sata", s(at(13.5, null).dry(ForecastTest.D + (long) (13.5 * 3600))), "[13, 15]"); eq("kasno uvece", s(at(22.5, null).dry(ForecastTest.D + 81000)), "null");
        ForecastTest.reset(); rain(24 + 10, 24 + 12); f = at(8, null); Forecast t = f.next(null); eq("sutra", f.answer + " " + t.answer + " " + t.fromHour + "-" + t.toHour + " " + s(t.dry(t.dayEnd - 86400)), "0 2 10-12 [12, 22]");
        ForecastTest.reset(); eq("sutra suho", at(8, null).next(null).subtitle("en"), "You won't need an umbrella tomorrow"); eq("prekosutra nema", at(8, null).next(null).next(null), null);
        rain(10, 14); ForecastTest.g[12] = 65; f = at(8, null); eq("kabanica", f.title("sr") + "/" + f.subtitle("sr") + "/" + f.raincoat + "/" + f.details("en").contains("Strong wind"), "KABANICA/Prejak vjetar za kišobran/true/false"); eq("kabanica u widgetu", Forecast.load(f.save()).title("en"), "RAINCOAT");
        eq("zapis iz 2.9", Forecast.load(f.save().replaceAll("\\|true$", "")).raincoat, false);
        ForecastTest.g[12] = 0; ForecastTest.g[20] = 90; f = at(8, null); eq("vjetar poslije kise", f.raincoat + " " + f.title("en"), "false YES");
        ForecastTest.reset(); rain(10, 12); ForecastTest.c[11] = ForecastTest.c[12] = 71; ForecastTest.g[11] = 70; eq("snijeg i vjetar", at(8, null).raincoat, false);
        ForecastTest.reset(); uv[13] = 7.4; eq("jako sunce", at(8, null).details("en").contains("UV index 7"), true); eq("sunce proslo", at(14, null).details("en").contains("UV"), false); rain(12, 14); eq("uz kisu bez kreme", at(8, null).details("en").contains("UV"), false); uv[13] = 0;
        TimeZone z = DailyTest.TZ; eq("praznici", Daily.festive(DailyTest.at("2026-12-14T23:59:00"), z) + " " + Daily.festive(DailyTest.at("2026-12-15T00:00:00"), z) + " " + Daily.festive(DailyTest.at("2027-01-14T23:59:00"), z) + " " + Daily.festive(DailyTest.at("2027-01-15T00:00:00"), z), "false true true false");
        eq("bez obrasca", Report.direct(), false); final String[] got = {""}; final int[] code = {200};
        HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        s.createContext("/", new HttpHandler() { public void handle(HttpExchange e) throws java.io.IOException { got[0] = new String(e.getRequestBody().readAllBytes(), "UTF-8"); e.sendResponseHeaders(code[0], -1); e.close(); } }); s.start();
        Report.form = "http://127.0.0.1:" + s.getAddress().getPort() + "/formResponse"; Report.entries = new String[]{"entry.1", "entry.2", "entry.3"};
        eq("prijava poslana", Report.send("bug", "kiša & snijeg=ne\n2", "x"), true); eq("sadrzaj", URLDecoder.decode(got[0].split("&")[1], "UTF-8") + got[0].split("&").length, "entry.2=kiša & snijeg=ne\n23");
        code[0] = 400; eq("odbijena", Report.send("a", "b", "c"), false); s.stop(0); eq("bez mreze", Report.send("a", "b", "c"), false);
    }
}
