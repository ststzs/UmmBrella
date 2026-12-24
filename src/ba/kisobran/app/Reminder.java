package ba.kisobran.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Ujutro javi ako kisobran treba, a preko dana ako se prognoza naglo pogorsa. */
public class Reminder extends BroadcastReceiver {
    private static final String CHECK = "ba.kisobran.app.CHECK", TEST = "ba.kisobran.app.TEST",
            WATCH = "ba.kisobran.app.WATCH";
    static final String CHANNEL = "kisobran";
    private static final int DEFAULT_MINUTES = 7 * 60, MAX_TRIES = 3;
    private static final long RETRY_MS = 15 * 60_000L;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("p", Context.MODE_PRIVATE);
    }

    /** Nova instalacija prati jezik telefona; ko je vec koristio aplikaciju ostaje na srpskom. */
    static String lang(Context c) {
        SharedPreferences p = prefs(c);
        String l = p.getString("lang", null);
        if (l == null) {
            boolean first = p.getAll().isEmpty();
            l = first ? Text.AUTO : "sr";
            p.edit().putString("lang", l).putBoolean("pickLanguage", first).apply();
        }
        return l.equals(Text.AUTO) ? phoneLanguage() : l;
    }

    static String phoneLanguage() {
        return Text.match(android.content.res.Resources.getSystem().getConfiguration().getLocales().toLanguageTags().split(","));
    }

    private static String tr(Context c, Text.K key, Object... args) { return Text.get(lang(c), key, args); }

    private static String label(Context c, Target t) {
        return t.name.isEmpty() ? tr(c, Text.K.YOUR_LOCATION) : t.name;
    }

    static boolean enabled(Context c) { return prefs(c).getBoolean("notify", true); }

    static boolean watching(Context c) { return prefs(c).getBoolean("watch", true); }

    static void setWatching(Context c, boolean on) {
        prefs(c).edit().putBoolean("watch", on).apply();
        scheduleWatch(c);
    }

    static boolean maybeToo(Context c) { return prefs(c).getBoolean("notifyMaybe", true); }

    static void setMaybeToo(Context c, boolean on) { prefs(c).edit().putBoolean("notifyMaybe", on).apply(); }

    static int minutes(Context c) { return prefs(c).getInt("notifyAt", DEFAULT_MINUTES); }

    static boolean allowed(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        channel(c, nm);
        return nm.areNotificationsEnabled()
                && nm.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static void set(Context c, boolean on, int minutes) {
        prefs(c).edit().putBoolean("notify", on).putInt("notifyAt", minutes).apply();
        schedule(c, false);
    }

    static void test(Context c) { c.sendBroadcast(new Intent(c, Reminder.class).setAction(TEST)); }

    /** Primjer jedne od sest vrsta, da se vidi kako izgleda i kad vrijeme nije takvo. */
    static void sample(Context c, int which) {
        c.sendBroadcast(new Intent(c, Reminder.class).setAction(TEST).putExtra("sample", which));
    }

    static void setFancy(Context c, boolean on) { prefs(c).edit().putBoolean("fancy", on).apply(); }

    private static Notices.Item item(Context c, Target t, Forecast f) {
        SharedPreferences p = prefs(c);
        return new Notices.Item(t.here ? Widget.HERE : key(t.lat, t.lon), new Card.Spot(label(c, t), f,
                MainActivity.chosen(p, t.style, "theme"), MainActivity.chosen(p, t.style, "icons")));
    }

    /** Javlja za sva mjesta odjednom, ako bar na jednom ima sta da se kaze. */
    private static void announce(Context c, List<Notices.Item> items, boolean tomorrow, boolean always) {
        boolean worth = always;
        for (Notices.Item i : items) worth |= Daily.worthTelling(i.spot.f.answer, i.spot.f.blizzard(), maybeToo(c));
        if (worth && !items.isEmpty()) Notices.day(c, items, tomorrow);
    }

    /** "Podsjeti za 1 h": prognoza se ucita ponovo, a bez interneta vrijedi zadnja sacuvana. */
    private static void again(Context c, String what, String key) {
        List<Notices.Item> items = new ArrayList<>();
        for (Target t : targets(c)) {
            if (!key.isEmpty() && !key.equals(t.here ? Widget.HERE : key(t.lat, t.lon))) continue;
            Forecast f = null;
            if (!Notices.FORGET.equals(what)) {
                try {
                    f = MainActivity.forecast(c, t.lat, t.lon);
                    Widget.know(c, t.lat, t.lon, f);
                } catch (Exception e) {
                    f = Widget.known(c, key(t.lat, t.lon));
                }
                if (f == null) continue;
            }
            items.add(item(c, t, f));
        }
        if (items.isEmpty()) return; // mjesto je u medjuvremenu uklonjeno
        if (Notices.FORGET.equals(what)) Notices.forget(c, items.get(0));
        else announce(c, items, false, false);
    }

    private static void sample(Context c, int which, long now) {
        TimeZone tz = TimeZone.getDefault();
        long offset = tz.getOffset(now) / 1000, start = Math.floorDiv(now / 1000 + offset, 86400L) * 86400L - offset;
        int hour = Math.min(22, Daily.hour(now, tz)), wet = which == 1 ? hour + 1 : 9;
        long from = start + (which == 1 ? hour : 6) * 3600L;
        String name = (which + 1) + "/6";
        List<Notices.Item> items = new ArrayList<>();
        int[] chance = which == 4 ? new int[]{85, 40, 5} : new int[]{85};
        for (int i = 0; i < chance.length; i++) {
            int n = 72;
            long[] time = new long[n];
            int[] prob = new int[n], code = new int[n], agree = new int[n];
            double[] mm = new double[n], temp = new double[n], gust = new double[n];
            for (int h = 0; h < n; h++) {
                time[h] = start + (h + 1) * 3600L;
                boolean rain = h % 24 >= (h < 24 ? wet : 7) && h % 24 < (h < 24 ? wet : 7) + 4;
                prob[h] = rain ? chance[i] - h % 3 * 4 : 5;
                code[h] = rain && chance[i] > 20 ? 61 : 1;
                mm[h] = rain && chance[i] > 50 ? 1.2 : 0;
                temp[h] = 9 + 5 * Math.sin((h - 9) / 24.0 * Math.PI * 2);
                gust[h] = which == 5 ? 70 : 15;
            }
            Forecast f = Forecast.evaluate(new Forecast.Hours(time, prob, mm, code, agree, temp, gust, new double[n], offset), from, null);
            if (which == 2) f = f.next(null);
            items.add(new Notices.Item(Widget.HERE, new Card.Spot(chance.length > 1 ? name + (char) ('a' + i) : name, f,
                    MainActivity.chosen(prefs(c), null, "theme"), MainActivity.chosen(prefs(c), null, "icons"))));
        }
        if (which == 1) Notices.change(c, items.get(0));
        else if (which == 3) Notices.forget(c, items.get(0));
        else Notices.day(c, items, which == 2);
    }

    // ---- Vece prije i zaboravljen kisobran ----

    private static final String EVENING = "ba.kisobran.app.EVENING", FORGET = "ba.kisobran.app.FORGET";

    static boolean evening(Context c) { return prefs(c).getBoolean("evening", false); }

    static int eveningAt(Context c) { return prefs(c).getInt("eveningAt", 21 * 60); }

    static void setEvening(Context c, boolean on, int minutes) {
        prefs(c).edit().putBoolean("evening", on).putInt("eveningAt", minutes).apply();
        extras(c);
    }

    static boolean forget(Context c) { return prefs(c).getBoolean("forget", false); }

    static int forgetAt(Context c) { return prefs(c).getInt("forgetAt", 16 * 60); }

    static void setForget(Context c, boolean on, int minutes) {
        prefs(c).edit().putBoolean("forget", on).putInt("forgetAt", minutes).apply();
        extras(c);
    }

    private static void extras(Context c) {
        extra(c, EVENING, Daily.next(System.currentTimeMillis(), eveningAt(c), TimeZone.getDefault()), 1);
        extra(c, FORGET, Daily.next(System.currentTimeMillis(), forgetAt(c), TimeZone.getDefault()), 1);
    }

    private static void extra(Context c, String action, long at, int attempt) {
        boolean evening = action.equals(EVENING);
        exact(c, evening ? 4 : 5, new Intent(c, Reminder.class).setAction(action).putExtra("attempt", attempt), at,
                enabled(c) && (evening ? evening(c) : forget(c)));
    }

    private static void checkExtra(Context c, String action, int attempt) {
        boolean failed = false, fancy = Notices.fancy(c);
        List<Target> targets = targets(c);
        List<Notices.Item> items = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < targets.size(); i++) {
            Target t = targets.get(i);
            String k = key(t.lat, t.lon), once = action.equals(EVENING) ? "evening" : "forget";
            // Kisobran se nosi samo na jednom mjestu: tamo gdje je korisnik, a to je uvijek prvo.
            if (action.equals(FORGET) && (i > 0 || get(c, "had", k, 0) != 1)) break;
            if (get(c, once, k, 0) == 1) continue; // javljeno u ranijem pokusaju
            try {
                Forecast f = MainActivity.forecast(c, t.lat, t.lon);
                Widget.know(c, t.lat, t.lon, f);
                put(c, once, k, 1);
                if (action.equals(FORGET)) {
                    if (f.again(now / 1000, null).answer == Forecast.NO) {
                        if (fancy) Notices.forget(c, item(c, t, f));
                        else notify(c, "forget", "🌂 " + tr(c, Text.K.FORGET), tr(c, Text.K.FORGET_TEXT));
                    }
                    continue;
                }
                Forecast next = f.next(outing(c));
                if (next != null && fancy) items.add(item(c, t, next));
                else if (next != null && Daily.worthTelling(next.answer, next.blizzard(), maybeToo(c))) {
                    notify(c, "next" + k, emoji(next) + tr(c, Text.K.TOMORROW_AT, label(c, t)) + ": " + next.title(lang(c)),
                            next.subtitle(lang(c)) + "\n" + next.brief(lang(c)));
                }
            } catch (Exception e) {
                failed = true;
            }
        }
        announce(c, items, true, false);
        if (failed && attempt < MAX_TRIES) extra(c, action, System.currentTimeMillis() + RETRY_MS, attempt + 1);
    }

    private static String emoji(Forecast f) {
        return f.blizzard() ? "🌨️ " : f.raincoat ? "🧥 " : f.answer == Forecast.YES ? "☔ " : f.answer == Forecast.MAYBE ? "🌂 " : "😎 ";
    }

    // ---- Kad je korisnik vani ----

    static Outing outing(Context c) { return Outing.load(prefs(c).getString("outing", null)); }

    static void setOuting(Context c, Outing o) { prefs(c).edit().putString("outing", o.save()).apply(); }

    // ---- Da li je aplikacija pogodila ----

    static final int ASK_HOUR = 18, MORNING_END = 15;

    /** Sta je danas prvo receno za to mjesto; -1 ako nema sta da se pita. */
    static int toGuess(Context c, double lat, double lon) {
        String k = key(lat, lon);
        if (Daily.hour(System.currentTimeMillis(), TimeZone.getDefault()) < ASK_HOUR || get(c, "voted", k, 0) == 1) return -1;
        return (int) get(c, "first", k, -1);
    }

    static synchronized void vote(Context c, double lat, double lon, boolean right) {
        put(c, "voted", key(lat, lon), 1);
        SharedPreferences.Editor e = prefs(c).edit();
        for (String k : new String[]{"guess", "guess" + key(lat, lon)}) {
            int[] g = guesses(c, k);
            e.putString(k, (g[0] + (right ? 1 : 0)) + "/" + (g[1] + 1));
        }
        e.apply();
    }

    static int[] guesses(Context c) { return guesses(c, "guess"); }

    static int[] guesses(Context c, double lat, double lon) { return guesses(c, "guess" + key(lat, lon)); }

    private static int[] guesses(Context c, String k) {
        String[] p = prefs(c).getString(k, "0/0").split("/");
        return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])};
    }

    /** catchUp: poslije paljenja telefona nadoknadi jutrosnju provjeru. */
    static void schedule(Context c, boolean catchUp) {
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        boolean missed = catchUp && Daily.missed(now, minutes(c), prefs(c).getString("lastDone", ""), tz);
        alarm(c, missed ? now + 60_000L : Daily.next(now, minutes(c), tz), 1);
        scheduleWatch(c);
        extras(c);
    }

    private static void scheduleWatch(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 3,
                new Intent(c, Reminder.class).setAction(WATCH),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!enabled(c) || !watching(c)) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                Daily.nextWatch(System.currentTimeMillis(), minutes(c), TimeZone.getDefault()), pi);
    }

    // ---- Mjesta za koja se javlja ----

    private static final class Target {
        final String name;
        final double lat, lon;
        /** Trenutna lokacija; ostala mjesta uz sebe nose temu i ikonice. */
        final boolean here;
        final JSONObject style;
        Target(JSONObject o, boolean here) throws JSONException {
            this.here = here;
            style = here ? null : o;
            name = o.optString("name");
            lat = o.getDouble("lat");
            lon = o.getDouble("lon");
        }
    }

    static boolean here(Context c) { return prefs(c).getBoolean("notifyHere", true); }

    static JSONArray places(Context c) {
        try {
            return new JSONArray(prefs(c).getString("places", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static boolean anyChosen(Context c) {
        if (here(c)) return true;
        JSONArray a = places(c);
        for (int i = 0; i < a.length(); i++) if (a.optJSONObject(i).optBoolean("notify", true)) return true;
        return false;
    }

    private static List<Target> targets(Context c) {
        List<JSONObject> all = new ArrayList<>();
        try {
            if (here(c)) all.add(new JSONObject(prefs(c).getString("lastLocation", "{}")));
        } catch (JSONException ignored) { }
        JSONArray a = places(c);
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i).optBoolean("notify", true)) all.add(a.optJSONObject(i));
        }
        List<Target> out = new ArrayList<>();
        for (JSONObject o : all) {
            try {
                Target t = new Target(o, here(c) && o == all.get(0));
                boolean duplicate = false;
                for (Target u : out) duplicate |= Daily.near(t.lat, t.lon, u.lat, u.lon);
                if (!duplicate) out.add(t);
            } catch (JSONException ignored) { } // lokacija jos nije odredjena
        }
        return out;
    }

    // ---- Sta korisnik danas vec zna, po mjestu ----

    private static String key(double lat, double lon) {
        return String.format(Locale.ROOT, "%.2f/%.2f", lat, lon);
    }

    private static JSONObject state(Context c) {
        String day = Daily.day(System.currentTimeMillis(), TimeZone.getDefault());
        try {
            JSONObject o = new JSONObject(prefs(c).getString("state", "{}"));
            return day.equals(o.optString("day")) ? o : new JSONObject().put("day", day);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static synchronized long get(Context c, String what, String key, long fallback) {
        return state(c).optLong(what + key, fallback);
    }

    private static synchronized void put(Context c, String what, String key, long value) {
        try {
            prefs(c).edit().putString("state", state(c).put(what + key, value).toString()).commit();
        } catch (JSONException ignored) { }
    }

    static synchronized void seen(Context c, double lat, double lon, Forecast f) {
        int answer = f.answer;
        String k = key(lat, lon);
        if (get(c, "first", k, -1) < 0 && Daily.hour(System.currentTimeMillis(), TimeZone.getDefault()) < MORNING_END) {
            put(c, "first", k, answer);
        }
        if (answer == Forecast.YES && !f.longTitle() && get(c, "had", k, 0) != 1) put(c, "had", k, 1);
        // Poslije zadnjeg izlaska vazi cijeli dan, pa se to ne poredi sa ranijim odgovorom.
        if (!f.over) put(c, "known", k, Daily.remember((int) get(c, "known", k, -1), answer));
    }

    private static void alarm(Context c, long at, int attempt) {
        exact(c, 1, new Intent(c, Reminder.class).setAction(CHECK).putExtra("attempt", attempt), at, enabled(c));
    }

    private static void exact(Context c, int code, Intent intent, long at, boolean on) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!on) return;
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) { // bez dozvole za tacan alarm moze malo kasniti
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    @Override public void onReceive(final Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        final boolean test = TEST.equals(intent.getAction());
        final boolean watch = WATCH.equals(intent.getAction());
        final String extra = EVENING.equals(intent.getAction()) || FORGET.equals(intent.getAction()) ? intent.getAction() : null;
        if (!test && !watch && extra == null && !CHECK.equals(intent.getAction())) { // paljenje, nova verzija, promjena sata
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) Updater.clean(c);
            schedule(c, true);
            return;
        }
        if (Notices.mine(intent)) {
            if (Notices.handled(c, intent) || !enabled(c)) return;
            final String what = intent.getStringExtra("what"), key = intent.getStringExtra("key");
            work(new Runnable() {
                @Override public void run() { again(c, what, key); }
            });
            return;
        }
        final int sample = intent.getIntExtra("sample", -1);
        if (sample >= 0) {
            work(new Runnable() {
                @Override public void run() { sample(c, sample, System.currentTimeMillis()); }
            });
            return;
        }
        final int attempt = intent.getIntExtra("attempt", 1);
        if (!test) {
            if (!enabled(c)) return;
            prefs(c).edit().putLong("ranAt", System.currentTimeMillis()).apply(); // za panel za testiranje
            if (extra != null) extras(c);
            else if (watch) scheduleWatch(c);
            else schedule(c, false); // sutrasnji termin prvo, da se lanac ne prekine
        }
        work(new Runnable() {
            @Override public void run() {
                if (extra != null) checkExtra(c, extra, attempt);
                else check(c, test, watch, attempt);
                Widget.drawAll(c);
            }
        });
    }

    private void work(final Runnable r) {
        final PendingResult result = goAsync();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    r.run();
                } finally {
                    result.finish();
                }
            }
        }).start();
    }

    private static void check(Context c, boolean test, boolean watch, int attempt) {
        List<Target> targets = targets(c);
        if (targets.isEmpty()) {
            if (watch) return;
            done(c, test);
            if (here(c)) notify(c, "", "📍 " + tr(c, Text.K.WHERE), tr(c, Text.K.OPEN_APP));
            else if (test) notify(c, "", "🔕 " + tr(c, Text.K.NO_PLACES), tr(c, Text.K.CHOOSE_IN_MENU));
            return;
        }
        boolean failed = false, fancy = Notices.fancy(c);
        List<Notices.Item> items = new ArrayList<>();
        for (Target t : targets) {
            String k = key(t.lat, t.lon);
            // U ponovljenom pokusaju preskoci mjesta koja su vec uspjela.
            if (!test && !watch && attempt > 1 && get(c, "checked", k, 0) == 1) continue;
            try {
                Forecast f = MainActivity.forecast(c, t.lat, t.lon);
                Widget.know(c, t.lat, t.lon, f);
                if (watch) {
                    watch(c, t, k, f);
                    continue;
                }
                if (!test) {
                    put(c, "checked", k, 1);
                    seen(c, t.lat, t.lon, f);
                }
                if (fancy) items.add(item(c, t, f));
                else if (test || Daily.worthTelling(f.answer, f.blizzard(), maybeToo(c))) {
                    notify(c, k, emoji(f) + label(c, t) + ": " + f.title(lang(c)),
                            f.subtitle(lang(c)) + "\n" + f.brief(lang(c)));
                }
            } catch (Exception e) {
                if (!test && !watch) put(c, "checked", k, 0);
                failed = true;
                // Bez mreze ne vrijedi cekati i ostala mjesta.
                if (e instanceof IOException) {
                    if (!test && !watch && attempt == 1) forgetAfter(c, targets, t);
                    break;
                }
            }
        }
        announce(c, items, false, test);
        if (watch) return; // neuspjele provjere se ponavljaju za sat
        if (failed && !test && attempt < MAX_TRIES) {
            alarm(c, System.currentTimeMillis() + RETRY_MS, attempt + 1);
            return;
        }
        done(c, test);
        if (failed) notify(c, "", "📡 " + tr(c, Text.K.UNKNOWN), tr(c, Text.K.FAILED));
    }

    private static void forgetAfter(Context c, List<Target> targets, Target failed) {
        for (int i = targets.indexOf(failed); i < targets.size(); i++) {
            put(c, "checked", key(targets.get(i).lat, targets.get(i).lon), 0);
        }
    }

    private static void watch(Context c, Target t, String k, Forecast f) {
        if (f.over) return; // korisnik danas vise ne izlazi
        long now = System.currentTimeMillis();
        boolean alert = Daily.suddenRain((int) get(c, "known", k, -1), f.answer, now - get(c, "alert", k, 0));
        // Ako razmak jos nije prosao, ne pamti DA, da se javi pri sljedecoj provjeri.
        if (alert || f.answer != Forecast.YES) seen(c, t.lat, t.lon, f);
        if (alert) {
            put(c, "alert", k, now);
            if (Notices.fancy(c)) Notices.change(c, item(c, t, f));
            else notify(c, k, "⚠️ " + tr(c, Text.K.WEATHER_CHANGED, label(c, t)),
                    f.subtitle(lang(c)) + "\n" + f.brief(lang(c)));
        }
    }

    private static void done(Context c, boolean test) {
        if (test) return;
        prefs(c).edit().putString("lastDone",
                Daily.day(System.currentTimeMillis(), TimeZone.getDefault())).commit();
        schedule(c, false);
    }

    static void channel(Context c, NotificationManager nm) {
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, tr(c, Text.K.NOTIFICATION),
                NotificationManager.IMPORTANCE_HIGH));
    }

    private static void notify(Context c, String tag, String title, String text) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        channel(c, nm);
        PendingIntent open = PendingIntent.getActivity(c, 2,
                new Intent(c, Screen.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        nm.notify(tag, 1, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_notify)
                .setColor(0xFF1E5AA8).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(open).setAutoCancel(true).build());
    }

    /** Da li ce obavjestenja zaista stizati. */
    static boolean active(Context c) { return enabled(c) && allowed(c) && anyChosen(c); }

    static String label(Context c) {
        if (!enabled(c)) return tr(c, Text.K.BELL_OFF);
        if (!allowed(c)) return tr(c, Text.K.BELL_ALLOW);
        if (!anyChosen(c)) return tr(c, Text.K.NO_PLACES);
        return tr(c, Text.K.BELL_AT,
                String.format(Locale.ROOT, "%02d:%02d", minutes(c) / 60, minutes(c) % 60));
    }
}
