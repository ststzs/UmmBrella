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
    private static final String CHANNEL = "kisobran";
    private static final int DEFAULT_MINUTES = 7 * 60, MAX_TRIES = 3;
    private static final long RETRY_MS = 15 * 60_000L;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("p", Context.MODE_PRIVATE);
    }

    /** Nova instalacija je na engleskom; ko je vec koristio aplikaciju ostaje na srpskom. */
    static String lang(Context c) {
        SharedPreferences p = prefs(c);
        String l = p.getString("lang", null);
        if (l == null) {
            l = p.getAll().isEmpty() ? Text.DEFAULT : "sr";
            p.edit().putString("lang", l).apply();
        }
        return l;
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

    /** catchUp: poslije paljenja telefona nadoknadi jutrosnju provjeru. */
    static void schedule(Context c, boolean catchUp) {
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        boolean missed = catchUp && Daily.missed(now, minutes(c), prefs(c).getString("lastDone", ""), tz);
        alarm(c, missed ? now + 60_000L : Daily.next(now, minutes(c), tz), 1);
        scheduleWatch(c);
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
        Target(JSONObject o) throws JSONException {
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
                Target t = new Target(o);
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

    static synchronized void seen(Context c, double lat, double lon, int answer) {
        String k = key(lat, lon);
        put(c, "known", k, Daily.remember((int) get(c, "known", k, -1), answer));
    }

    private static void alarm(Context c, long at, int attempt) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1,
                new Intent(c, Reminder.class).setAction(CHECK).putExtra("attempt", attempt),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!enabled(c)) return;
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
        if (!test && !watch && !CHECK.equals(intent.getAction())) { // paljenje, nova verzija, promjena sata
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) Updater.clean(c);
            schedule(c, true);
            return;
        }
        final int attempt = intent.getIntExtra("attempt", 1);
        if (!test) {
            if (!enabled(c)) return;
            if (watch) scheduleWatch(c);
            else schedule(c, false); // sutrasnji termin prvo, da se lanac ne prekine
        }
        final PendingResult result = goAsync();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    check(c, test, watch, attempt);
                    Widget.drawAll(c);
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
        boolean failed = false;
        for (Target t : targets) {
            String k = key(t.lat, t.lon);
            // U ponovljenom pokusaju preskoci mjesta koja su vec uspjela.
            if (!test && !watch && attempt > 1 && get(c, "checked", k, 0) == 1) continue;
            try {
                Forecast f = MainActivity.forecast(t.lat, t.lon);
                Widget.know(c, t.lat, t.lon, f);
                if (watch) {
                    watch(c, t, k, f);
                    continue;
                }
                if (!test) {
                    put(c, "checked", k, 1);
                    seen(c, t.lat, t.lon, f.answer);
                }
                if (test || Daily.worthTelling(f.answer, f.blizzard(), maybeToo(c))) {
                    String icon = f.blizzard() ? "🌨️ " : f.answer == Forecast.YES ? "☔ " : f.answer == Forecast.MAYBE ? "🌂 " : "😎 ";
                    notify(c, k, icon + label(c, t) + ": " + f.title(lang(c)),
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
        long now = System.currentTimeMillis();
        boolean alert = Daily.suddenRain((int) get(c, "known", k, -1), f.answer, now - get(c, "alert", k, 0));
        // Ako razmak jos nije prosao, ne pamti DA, da se javi pri sljedecoj provjeri.
        if (alert || f.answer != Forecast.YES) seen(c, t.lat, t.lon, f.answer);
        if (alert) {
            put(c, "alert", k, now);
            notify(c, k, "⚠️ " + tr(c, Text.K.WEATHER_CHANGED, label(c, t)),
                    f.subtitle(lang(c)) + "\n" + f.brief(lang(c)));
        }
    }

    private static void done(Context c, boolean test) {
        if (test) return;
        prefs(c).edit().putString("lastDone",
                Daily.day(System.currentTimeMillis(), TimeZone.getDefault())).commit();
        schedule(c, false);
    }

    private static void channel(Context c, NotificationManager nm) {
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
