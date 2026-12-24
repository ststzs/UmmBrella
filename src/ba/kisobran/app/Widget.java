package ba.kisobran.app;

import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Odgovor na pocetnom ekranu. Widget pamti svoje mjesto i zadnju prognozu, a crta se kao slika,
 * da bi imao iste pozadine, ikonice i slova kao aplikacija.
 */
public class Widget extends AppWidgetProvider {
    static final String HERE = "here", PLACE = "ba.kisobran.app.PLACE";
    private static final long FRESH_MS = 10 * 60_000L;
    private static final int JOB = 1;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) draw(c, m, id);
        refreshLater(c);
    }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        draw(c, m, id);
    }

    @Override public void onDeleted(Context c, int[] ids) {
        SharedPreferences.Editor e = store(c).edit();
        for (int id : ids) e.remove("place" + id).remove("second" + id);
        e.apply();
    }

    @Override public void onDisabled(Context c) {
        c.getSystemService(JobScheduler.class).cancel(JOB);
        store(c).edit().clear().apply();
    }

    // ---- Mjesta i prognoze ----

    private static SharedPreferences store(Context c) { return c.getSharedPreferences("w", Context.MODE_PRIVATE); }

    static int[] ids(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m == null ? new int[0] : m.getAppWidgetIds(new ComponentName(c, Widget.class));
    }

    static String key(double lat, double lon) { return String.format(Locale.ROOT, "%.2f/%.2f", lat, lon); }

    private static String key(JSONObject place) { return key(place.optDouble("lat"), place.optDouble("lon")); }

    /** Jedno ili dva mjesta: HERE ili zapis mjesta iz aplikacije. */
    static void put(Context c, int id, List<String> places) {
        SharedPreferences.Editor e = store(c).edit().putString("place" + id, places.get(0));
        if (places.size() > 1) e.putString("second" + id, places.get(1));
        else e.remove("second" + id);
        e.commit();
    }

    static List<String> places(Context c, int id) {
        List<String> all = new ArrayList<>();
        all.add(store(c).getString("place" + id, HERE));
        String second = store(c).getString("second" + id, null);
        if (second != null) all.add(second);
        return all;
    }

    /** Novi widget jos nema izabrano mjesto. */
    static boolean known(Context c, int id) { return store(c).contains("place" + id); }

    /** HERE ili kljuc mjesta, za oznaku u izboru i za otvaranje aplikacije. */
    static String name(String place) {
        JSONObject o = parse(place);
        return o == null ? HERE : key(o);
    }

    private static JSONObject parse(String json) {
        try {
            JSONObject o = new JSONObject(json);
            return o.has("lat") && o.has("lon") ? o : null;
        } catch (JSONException e) {
            return null;
        }
    }

    /** Za trenutnu lokaciju zadnja poznata, a null ako je jos nema. */
    private static JSONObject target(Context c, String place) {
        JSONObject o = parse(place);
        return o != null ? o : parse(Reminder.prefs(c).getString("lastLocation", ""));
    }

    /** Sva mjesta sa svih widgeta, bez onih koja jos nisu odredjena. */
    private static Map<String, JSONObject> targets(Context c) {
        Map<String, JSONObject> all = new LinkedHashMap<>();
        for (int id : ids(c)) {
            for (String place : places(c, id)) {
                JSONObject o = target(c, place);
                if (o != null) all.put(key(o), o);
            }
        }
        return all;
    }

    /** Prognoza koju je aplikacija ili obavjestenje ionako ucitalo vrijedi i za widget. */
    static void know(Context c, double lat, double lon, Forecast f) {
        String k = key(lat, lon);
        if (!targets(c).containsKey(k)) return;
        store(c).edit().putString("f" + k, f.save()).putLong("at" + k, System.currentTimeMillis()).commit();
    }

    /** Promijenjeni su sati kad je korisnik vani, pa stari odgovori vise ne vrijede. */
    static void forget(Context c) {
        SharedPreferences.Editor e = store(c).edit();
        for (String k : targets(c).keySet()) e.remove("at" + k);
        e.commit();
    }

    private static Forecast known(Context c, String k) {
        Forecast f = Forecast.load(store(c).getString("f" + k, ""));
        return f != null && f.current(store(c).getLong("at" + k, 0), System.currentTimeMillis()) ? f : null;
    }

    /** Ucitava cim bude interneta; sistem sam bira trenutak i po potrebi ponavlja. */
    static void refreshLater(Context c) {
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(JOB, new ComponentName(c, WidgetJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build());
    }

    /** Mrezni poziv, ne smije na glavnu nit. Vraca false ako nesto nije uspjelo. */
    static synchronized boolean refresh(Context c) {
        boolean ok = true;
        Map<String, JSONObject> all = targets(c);
        for (JSONObject o : all.values()) {
            long age = System.currentTimeMillis() - store(c).getLong("at" + key(o), 0);
            if (age >= 0 && age < FRESH_MS && known(c, key(o)) != null) continue;
            try {
                know(c, o.optDouble("lat"), o.optDouble("lon"), MainActivity.forecast(c, o.optDouble("lat"), o.optDouble("lon")));
            } catch (Exception e) {
                ok = false;
            }
        }
        SharedPreferences.Editor e = store(c).edit(); // mjesta koja vise nema nijedan widget
        for (String k : store(c).getAll().keySet()) {
            if (k.startsWith("at") && !all.containsKey(k.substring(2))) e.remove(k).remove("f" + k.substring(2));
        }
        e.apply();
        drawAll(c);
        return ok;
    }

    // ---- Prikaz ----

    static void drawAll(Context c) {
        for (int id : ids(c)) draw(c, AppWidgetManager.getInstance(c), id);
    }

    private static synchronized void draw(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        int w1 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), w2 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int h1 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), h2 = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (w1 <= 0) w1 = 150;
        if (h2 <= 0) h2 = 80;
        List<Look> looks = new ArrayList<>();
        for (String place : places(c, id)) looks.add(new Look(c, place));
        // Uspravno je uze i vise, a polozeno sire i nize.
        RemoteViews tall = views(c, id, looks, w1, h2);
        m.updateAppWidget(id, w2 <= 0 || h1 <= 0 || (w1 == w2 && h1 == h2) ? tall
                : new RemoteViews(views(c, id, looks, w2, h1), tall));
    }

    /** Dva mjesta stoje jedno pored drugog kad je widget sirok, inace jedno ispod drugog. */
    private static boolean side(int w, int h) { return w >= 230 && w > h * 1.2f; }

    private static RemoteViews views(Context c, int id, List<Look> looks, int w, int h) {
        boolean side = side(w, h);
        RemoteViews v = new RemoteViews(c.getPackageName(), looks.size() < 2 ? R.layout.widget
                : side ? R.layout.widget_side : R.layout.widget_stack);
        v.setImageViewBitmap(R.id.widget, picture(looks, w, h));
        if (looks.size() < 2) {
            looks.get(0).open(v, R.id.widget, id);
            return v;
        }
        boolean swap = side && looks.get(0).rtl;
        looks.get(swap ? 1 : 0).open(v, R.id.first, id);
        looks.get(swap ? 0 : 1).open(v, R.id.second, id);
        return v;
    }

    static Bitmap picture(List<Look> looks, int wDp, int hDp) {
        Look one = looks.get(0);
        float dp = one.dp;
        int w = Math.max(2, Math.round(wDp * dp)), h = Math.max(2, Math.round(hDp * dp));
        Bitmap flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(flat);
        if (looks.size() < 2) {
            one.paint(k, w, h, false);
        } else {
            boolean side = side(wDp, hDp);
            int x = side ? w / 2 : 0, y = side ? 0 : h / 2;
            for (int i = 0; i < 2; i++) {
                boolean far = i == 1 != (side && one.rtl);
                k.save();
                if (far) k.translate(x, y);
                int pw = side ? (far ? w - x : x) : w, ph = side ? h : far ? h - y : y;
                k.clipRect(0, 0, pw, ph);
                looks.get(i).paint(k, pw, ph, true);
                k.restore();
            }
            Paint p = new Paint();
            p.setColor(0x40FFFFFF);
            k.drawRect(x, y, side ? x + dp : w, side ? h : y + dp, p);
        }

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        k = new Canvas(out);
        float r = Math.min(Math.min(w, h) / 2f, Build.VERSION.SDK_INT >= 31 ? one.c.getResources()
                .getDimension(android.R.dimen.system_app_widget_background_radius) : 22 * dp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        k.drawRoundRect(new RectF(0, 0, w, h), r, r, p);
        flat.recycle();
        p.setShader(new LinearGradient(0, 0, 0, h, 0x80FFFFFF, 0x26FFFFFF, Shader.TileMode.CLAMP)); // staklena ivica
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(dp);
        k.drawRoundRect(new RectF(dp / 2, dp / 2, w - dp / 2, h - dp / 2), r - dp / 2, r - dp / 2, p);
        return out;
    }

    /** Sta pise i kako izgleda; sama slika zavisi jos samo od velicine. */
    static final class Look {
        final String name, title, line;
        /** Mjesto koje dodir otvara. */
        private final String key;
        private final Context c;
        private final Forecast f;
        private final int theme, scene, icon, mood, font;
        private final boolean rtl;
        private final float dp;

        Look(Context c, String stored) {
            this.c = c;
            SharedPreferences p = Reminder.prefs(c);
            String lang = Reminder.lang(c);
            JSONObject place = target(c, stored), style = null;
            key = name(stored);
            if (!key.equals(HERE)) { // tema stoji uz mjesto u aplikaciji
                style = place;
                JSONArray all = Reminder.places(c);
                for (int i = 0; i < all.length(); i++) if (Widget.key(all.optJSONObject(i)).equals(key)) style = all.optJSONObject(i);
            }
            theme = MainActivity.chosen(p, style, "theme");
            scene = MainActivity.chosen(p, style, "scene");
            f = place == null ? null : known(c, Widget.key(place));
            mood = f == null ? Forecast.MAYBE : f.answer;
            icon = f != null ? MainActivity.icon(f, MainActivity.chosen(p, style, "icons"))
                    : place == null ? R.drawable.ic_place : R.drawable.ic_loading;
            String n = place == null ? "" : place.optString("name");
            name = n.isEmpty() ? Text.get(lang, Text.K.YOUR_LOCATION) : n;
            title = f != null ? f.title(lang) : place == null ? "?" : "…";
            line = f == null ? Text.get(lang, place == null ? Text.K.OPEN_APP : Text.K.CHECKING)
                    : f.longTitle() ? f.subtitle(lang) : f.weather(lang);
            font = Font.valid(p.getInt("font", 0), lang);
            rtl = lang.equals("ar");
            dp = c.getResources().getDisplayMetrics().density;
        }

        /** Opis za citac ekrana i dodir koji otvara ovo mjesto. */
        void open(RemoteViews v, int view, int id) {
            v.setContentDescription(view, name + ": " + title + ", " + line);
            Intent open = new Intent(c, Screen.class).setAction(PLACE + id + "/" + key).putExtra(PLACE, key)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            v.setOnClickPendingIntent(view, PendingIntent.getActivity(c, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }

        /** Crta cijeli widget ili njegovu polovinu. */
        private void paint(Canvas k, int w, int h, boolean half) {
            float wide = w / dp, tall = h / dp;
            boolean row = half && tall < 62, one = !row && wide < 110, mini = !one && tall < 130;
            back(k, w, h, one || (row && wide < 110), mini);
            if (row) row(k, w, h);
            else if (one) one(k, w, h);
            else if (mini) mini(k, w, h);
            else big(k, w, h);
        }

        /** Niska polovina: ime iznad odgovora, a sati pored njega ako stanu. */
        private void row(Canvas k, int w, int h) {
            boolean tiny = w < 110 * dp;
            float pad = (tiny ? 8 : 12) * dp, size = Math.min(h * (tiny ? 0.62f : 0.76f), 44 * dp);
            float x = pad + size + (tiny ? 5 : 9) * dp, wide = w - x - pad;
            icon(k, side(w, pad, size), (h - size) / 2, size);
            if (tiny) {
                TextPaint t = fit(title, true, Math.min(18 * dp, h * 0.42f), wide);
                line(k, w, title, t, x, h / 2f + t.getTextSize() * 0.36f, wide);
                return;
            }
            float small = Math.min(13 * dp, h * 0.29f), most = Math.min(22 * dp, h * 0.46f);
            TextPaint big = fit(title, true, most, wide);
            float top = (h - small * 1.2f - most * 1.05f) / 2, base = top + small * 1.2f + most * 0.9f;
            line(k, w, name, fit(name, false, small, wide), x, top + small, wide);
            line(k, w, title, big, x, base, wide);
            float used = big.measureText(title) + 7 * dp, left = wide - used;
            String[] parts = line.split(" · ", 2);
            for (String s : new String[]{line, parts[parts.length - 1]}) { // sve, ili samo sati
                TextPaint t = paint(false, small);
                if (t.measureText(s) > left) t.setTextSize(small * left / t.measureText(s) * 0.97f);
                if (left <= 0 || t.getTextSize() < 9 * dp) continue;
                line(k, w, s, t, x + used, base, left);
                return;
            }
        }

        private void back(Canvas k, int w, int h, boolean one, boolean mini) {
            GradientDrawable g = MainActivity.gradient(theme, mood);
            g.setBounds(0, 0, w, h);
            g.draw(k);
            if (one || scene == Scene.NONE) return; // na najmanjem crtez samo smeta
            int[] colors = Palette.COLORS[theme][mood];
            Scene s = new Scene(scene, mini ? 0.62f : 0.5f);
            s.colors(colors[0], colors[1]);
            s.weather(f);
            s.walk(!mini ? 0.6f : w < 220 * dp ? -1 : 0.8f); // u uskom bi stajao preko teksta
            s.setBounds(0, 0, w, h);
            k.save();
            if (rtl) k.scale(-1, 1, w / 2f, 0);
            s.draw(k);
            if (mini) { // tekst je preko crteza
                int a = colors[0] & 0xFFFFFF;
                Paint p = new Paint();
                p.setShader(new LinearGradient(0, 0, w, 0, new int[]{0xF2000000 | a, 0xB0000000 | a, 0x10000000 | a},
                        new float[]{0.3f, 0.65f, 1}, Shader.TileMode.CLAMP));
                k.drawRect(0, 0, w, h, p);
            }
            k.restore();
        }

        private void one(Canvas k, int w, int h) {
            float size = Math.min(w * 0.7f, h * 0.6f), text = Math.min(22 * dp, h * 0.24f);
            TextPaint t = fit(title, true, text, w * 0.8f);
            float gap = size * 0.06f, top = (h - size - gap - text) / 2;
            icon(k, (w - size) / 2, top, size);
            t.setTextAlign(Paint.Align.CENTER);
            k.drawText(cut(title, t, w * 0.86f), w / 2f, top + size + gap + text * 0.84f, t);
        }

        private void mini(Canvas k, int w, int h) {
            float pad = 10 * dp, size = Math.min(Math.min(h * 0.72f, w * 0.33f), 84 * dp);
            float x = pad + size + 8 * dp, wide = w - x - pad, z = Math.min(1.5f, Math.max(0.8f, h / (72 * dp)));
            float small = 12 * dp * Math.min(z, 1.25f);
            String[] rows = rows(small, wide);
            TextPaint big = fit(title, true, 25 * dp * z, wide);
            // Kad nema visine, sati su vazniji od naziva pojave.
            if (rows.length > 1) { // presitna slova niko ne cita: ostaju sati, a recenica se izostavi
                float least = Math.min(fit(rows[0], false, small, wide).getTextSize(), fit(rows[1], false, small, wide).getTextSize());
                if (least < 9.5f * dp) rows = line.contains(" · ") ? new String[]{rows[1]} : new String[0];
            }
            float all = height(small, big, rows), room = h - 8 * dp;
            if (all > room && rows.length > 1 && line.contains(" · ")) {
                rows = new String[]{rows[1]};
                all = height(small, big, rows);
            }
            if (all > room) {
                small *= room / all;
                big.setTextSize(big.getTextSize() * room / all);
                all = room;
            }
            icon(k, side(w, pad, size), (h - size) / 2, size);
            column(k, w, x, wide, (h - all) / 2, small, big, rows);
        }

        private void big(Canvas k, int w, int h) {
            float pad = 14 * dp, size = Math.min(Math.min(w * 0.36f, h * 0.36f), 110 * dp);
            float beside = w - 2 * pad - size, small = Math.min(16 * dp, Math.max(12 * dp, h * 0.07f));
            icon(k, side(w, w - pad * 0.7f - size, size), pad * 0.7f, size);
            float most = Math.min(48 * dp, h * 0.2f), top = pad;
            TextPaint big = fit(title, true, most, beside);
            if (big.getTextSize() < most * 0.5f) { // duga rijec ide ispod ikonice, preko cijele sirine
                big = fit(title, true, most, w - 2 * pad);
                top = pad * 0.7f + size - small * 1.25f;
            }
            // Red ispod odgovora moze preko cijele sirine kad je ispod ikonice.
            float under = top + small * 1.25f + big.getTextSize() * 1.1f;
            float wide = under >= pad * 0.7f + size ? w - 2 * pad : beside;
            column(k, w, pad, wide, top, small, big, rows(small, wide));
        }

        private static float height(float small, TextPaint big, String[] rows) {
            return small * 1.25f * (1 + rows.length) + big.getTextSize() * 1.1f;
        }

        private void column(Canvas k, int w, float x, float wide, float top, float small, TextPaint big, String[] rows) {
            TextPaint t = fit(name, false, small, wide);
            t.setTextSize(Math.max(t.getTextSize(), small * 0.8f)); // dugo ime se radije skrati
            line(k, w, name, t, x, top + small, wide);
            top += small * 1.25f;
            line(k, w, title, big, x, top + big.getTextSize() * 0.9f, wide);
            top += big.getTextSize() * 1.1f;
            t = paint(false, small);
            for (String s : rows) t.setTextSize(Math.min(t.getTextSize(), fit(s, false, small, wide).getTextSize()));
            for (String s : rows) {
                line(k, w, s, t, x, top + small, wide);
                top += small * 1.25f;
            }
        }

        private void line(Canvas k, int w, String s, TextPaint t, float x, float y, float wide) {
            t.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            k.drawText(cut(s, t, wide), rtl ? w - x : x, y, t);
        }

        /** Pojava i sati u jednom redu ako stanu, inace jedno ispod drugog. */
        private String[] rows(float size, float wide) {
            if (paint(false, size).measureText(line) <= wide) return new String[]{line};
            String[] parts = line.split(" · ", 2);
            if (parts.length > 1) return parts;
            // Duza recenica se prelama otprilike na pola.
            int mid = line.indexOf(' ', line.length() / 2 - 3);
            return mid < 0 ? parts : new String[]{line.substring(0, mid), line.substring(mid + 1)};
        }

        /** Smanji slova dok tekst ne stane, a najvise na 30 %. */
        private TextPaint fit(String s, boolean bold, float size, float wide) {
            TextPaint t = paint(bold, size);
            float need = t.measureText(s);
            if (need > wide) t.setTextSize(size * Math.max(0.3f, wide / need * 0.97f));
            return t;
        }

        private TextPaint paint(boolean bold, float size) {
            TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            t.setTypeface(Font.get(c.getAssets(), font, bold));
            t.setTextSize(size);
            t.setColor(Color.WHITE);
            t.setShadowLayer(3 * dp, 0, dp, 0x80000000);
            return t;
        }

        private static String cut(String s, TextPaint t, float wide) {
            return TextUtils.ellipsize(s, t, wide, TextUtils.TruncateAt.END).toString();
        }

        private float side(int w, float x, float size) { return rtl ? w - x - size : x; }

        private void icon(Canvas k, float x, float y, float size) {
            Drawable d = c.getDrawable(icon).mutate();
            d.setBounds(Math.round(x), Math.round(y), Math.round(x + size), Math.round(y + size));
            d.draw(k);
        }
    }
}
