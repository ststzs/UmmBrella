package ba.kisobran.app;

import android.Manifest;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.TimePicker;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {
    /** Pozadina dok nema odgovora. */
    private static final int CALM = Forecast.MAYBE;
    private static final long FRESH_MS = 10 * 60 * 1000L;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private String lang;
    private ImageView bell, pullIcon;
    private ScrollView scroll;
    private GestureDetector swipes;
    private boolean onTabs;
    /** Povlacenje nadolje za osvjezavanje. */
    private boolean canPull, pulling;
    private float pullX, pullY, pulled;
    private LinearLayout root, tabs, content;
    private HorizontalScrollView tabScroll;
    private ImageView icon;
    private TextView title, subtitle, details, place, source;
    private JSONArray places = new JSONArray();
    /** Izabrani tab: -1 je trenutna lokacija, inace indeks u places. */
    private int selected = -1;
    private boolean askedPermission, busy;
    private long loadedAt;
    /** Raste sa svakim novim zahtjevom; odgovori starih zahtjeva se odbacuju. */
    private volatile int request;
    private LocationListener listener;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        askedPermission = state != null && state.getBoolean("asked");
        lang = Reminder.lang(this); // prije svega sto pise u postavke
        theme = Palette.valid(prefs.getInt("theme", 0));
        icons = prefs.getInt("icons", 0);
        if (icons < 0 || icons >= ICONS.length) icons = 0;
        loadPlaces();
        buildUi();
        drawTabs();
        Reminder.schedule(this, false);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("asked", askedPermission);
    }

    @Override protected void onResume() {
        super.onResume();
        updateBell();
        if (!busy && System.currentTimeMillis() - loadedAt > FRESH_MS) start();
    }

    @Override protected void onDestroy() {
        request++;
        stopLocation();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void start() { start(false); }

    private void start(boolean force) {
        final int id = ++request;
        stopLocation();
        Loaded known = loaded.get(cacheKey(selected));
        if (!force && known != null && known.fresh()) {
            busy = false;
            render(known);
            return;
        }
        busy = true;
        // Boja ostaje ista dok ne stigne odgovor, da ekran ne treperi.
        show(shownMood, R.drawable.ic_loading, "…", tr(Text.K.CHECKING), "", "");
        if (selected >= 0) {
            JSONObject o = places.optJSONObject(selected);
            load(id, o.optDouble("lat"), o.optDouble("lon"), o.optString("name"));
        } else if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            locate(id);
        } else if (!askedPermission) {
            askedPermission = true;
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        } else {
            needCity();
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == 2) {
            updateBell();
            return;
        }
        if (selected < 0) start();
    }

    private void needCity() {
        busy = false;
        show(CALM, R.drawable.ic_place, tr(Text.K.WHERE), tr(Text.K.NO_LOCATION), "", "");
        prefetch(request);
    }

    // ---- Lokacija ----

    private void locate(final int id) {
        final LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        String provider = null;
        try {
            for (String p : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) { }
        if (best != null && System.currentTimeMillis() - best.getTime() < 60 * 60 * 1000L) {
            load(id, best.getLatitude(), best.getLongitude(), null);
            return;
        }
        List<String> on = lm.getProviders(true);
        if (Build.VERSION.SDK_INT >= 31 && on.contains("fused")) provider = "fused";
        else if (on.contains(LocationManager.NETWORK_PROVIDER)) provider = LocationManager.NETWORK_PROVIDER;
        if (provider == null) { needCity(); return; }
        listener = new LocationListener() {
            @Override public void onLocationChanged(Location l) {
                stopLocation();
                if (id == request) load(id, l.getLatitude(), l.getLongitude(), null);
            }
            @Override public void onStatusChanged(String p, int s, Bundle b) { }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
        };
        try {
            lm.requestLocationUpdates(provider, 0, 0, listener, Looper.getMainLooper());
        } catch (RuntimeException e) {
            listener = null;
            needCity();
            return;
        }
        ui.postDelayed(new Runnable() {
            @Override public void run() {
                if (id != request || listener == null) return;
                stopLocation();
                needCity();
            }
        }, 15000);
    }

    private void stopLocation() {
        if (listener == null) return;
        ((LocationManager) getSystemService(Context.LOCATION_SERVICE)).removeUpdates(listener);
        listener = null;
    }

    // ---- Prognoza ----

    private void load(final int id, final double lat, final double lon, final String name) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Forecast f = forecast(lat, lon);
                    final String where = name != null ? name : placeName(lat, lon);
                    if (name == null) { // za obavjestenje, koje u pozadini ne trazi lokaciju
                        prefs.edit().putString("lastLocation", new JSONObject().put("name", where)
                                .put("lat", lat).put("lon", lon).toString()).apply();
                    }
                    final Loaded l = new Loaded(f, where, lat, lon);
                    post(id, new Runnable() {
                        @Override public void run() {
                            busy = false;
                            loaded.put(name == null ? HERE : key(lat, lon), l);
                            render(l);
                            askNotifications();
                            prefetch(id);
                        }
                    });
                } catch (final Exception e) {
                    post(id, new Runnable() {
                        @Override public void run() {
                            busy = false;
                            loadedAt = 0;
                            show(CALM, R.drawable.ic_offline, tr(Text.K.UNKNOWN), errorText(e), "", "");
                        }
                    });
                }
            }
        }).start();
    }

    // ---- Vec ucitane prognoze, da prebacivanje izmedju mjesta bude trenutno ----

    private static final String HERE = "here";
    /** Koristi se samo na glavnoj niti. */
    private final Map<String, Loaded> loaded = new HashMap<>();

    private static final class Loaded {
        final Forecast forecast;
        final String where;
        final double lat, lon;
        final long at = System.currentTimeMillis();

        Loaded(Forecast forecast, String where, double lat, double lon) {
            this.forecast = forecast;
            this.where = where;
            this.lat = lat;
            this.lon = lon;
        }

        boolean fresh() { return System.currentTimeMillis() - at <= FRESH_MS; }
    }

    private static String key(double lat, double lon) { return lat + "/" + lon; }

    private String cacheKey(int index) {
        if (index < 0) return HERE;
        JSONObject o = places.optJSONObject(index);
        return key(o.optDouble("lat"), o.optDouble("lon"));
    }

    private void render(Loaded l) {
        Forecast f = l.forecast;
        loadedAt = l.at;
        Reminder.seen(this, l.lat, l.lon, f.answer);
        show(f.answer, icon(f), f.title(lang), f.subtitle(lang), f.details(lang),
                l.where.isEmpty() ? tr(Text.K.YOUR_LOCATION) : l.where);
        if (f.blizzard()) title.setTextSize(36); // duza rijec od DA i NE
        source.setText(tr(Text.K.SOURCE, f.source));
    }

    /** U pozadini ucita ostala mjesta; greske se zanemaruju, ucitace se kad se otvore. */
    private void prefetch(final int id) {
        final List<JSONObject> missing = new ArrayList<>();
        for (int i = 0; i < places.length(); i++) {
            Loaded l = loaded.get(cacheKey(i));
            if (l == null || !l.fresh()) missing.add(places.optJSONObject(i));
        }
        if (missing.isEmpty()) return;
        new Thread(new Runnable() {
            @Override public void run() {
                for (JSONObject o : missing) {
                    if (id != request) return; // korisnik je vec presao na drugo mjesto
                    final double lat = o.optDouble("lat"), lon = o.optDouble("lon");
                    try {
                        final Loaded l = new Loaded(forecast(lat, lon), o.optString("name"), lat, lon);
                        ui.post(new Runnable() {
                            @Override public void run() { loaded.put(key(lat, lon), l); }
                        });
                    } catch (Exception e) {
                        return;
                    }
                }
            }
        }).start();
    }

    private void post(final int id, final Runnable r) {
        ui.post(new Runnable() {
            @Override public void run() { if (id == request) r.run(); }
        });
    }

    /** Mrezni poziv, ne smije na glavnu nit. */
    static Forecast forecast(double lat, double lon) throws Exception {
        // Dvije decimale (oko 1 km) su dovoljne za prognozu.
        return fetch(String.format(Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                + "&hourly=precipitation_probability,precipitation,weather_code,"
                + "temperature_2m,wind_gusts_10m&timezone=auto&timeformat=unixtime"
                + "&forecast_days=2", lat, lon));
    }

    /** Poredi vise modela; ako to ne uspije, koristi samo osnovnu prognozu. */
    private static Forecast fetch(String url) throws Exception {
        try {
            return parse(get(url + "&models=best_match,icon_seamless,ecmwf_ifs025,"
                    + "gfs_seamless,meteofrance_seamless"), System.currentTimeMillis() / 1000);
        } catch (IOException e) { // nema mreze, ne vrijedi odmah ponavljati
            throw e;
        } catch (Exception e) {
            return parse(get(url), System.currentTimeMillis() / 1000);
        }
    }

    /** Uz vise modela kljucevi imaju nastavak, npr. precipitation_icon_seamless. */
    static Forecast parse(String json, long now) throws Exception {
        JSONObject o = new JSONObject(json), h = o.getJSONObject("hourly");
        JSONArray t = h.getJSONArray("time");
        int n = t.length();
        long[] time = new long[n];
        int[] prob = new int[n], code = new int[n], wet = new int[n], models = new int[n];
        double[] mm = new double[n], temp = new double[n], gust = new double[n];
        boolean[] hasTemp = new boolean[n], bestWet = new boolean[n];
        int[][] codes = new int[n][6];
        int[] votes = new int[n];
        StringBuilder used = new StringBuilder();
        String[] labels = {"", "", "ICON", "ECMWF", "GFS", "Météo-France"};
        String[] names = {"", "_best_match", "_icon_seamless", "_ecmwf_ifs025",
                "_gfs_seamless", "_meteofrance_seamless"};
        for (int i = 0; i < n; i++) time[i] = t.getLong(i);
        for (int q = 0; q < names.length; q++) {
            String m = names[q];
            boolean any = false;
            JSONArray r = h.optJSONArray("precipitation" + m);
            if (r == null) continue;
            JSONArray p = h.optJSONArray("precipitation_probability" + m),
                    c = h.optJSONArray("weather_code" + m),
                    d = h.optJSONArray("temperature_2m" + m),
                    g = h.optJSONArray("wind_gusts_10m" + m);
            for (int i = 0; i < n; i++) {
                if (r.isNull(i)) continue;
                double amount = r.getDouble(i);
                int k = c == null ? 0 : c.optInt(i, 0);
                models[i]++;
                any = true;
                mm[i] += amount;
                if (Forecast.isWet(amount, k)) {
                    // best_match je kopija nekog od modela, pa se ne broji dvaput.
                    if (!m.equals("_best_match")) wet[i]++;
                    else bestWet[i] = true;
                    if (k >= 51) codes[i][votes[i]++] = k;
                } else if (q < 2) {
                    code[i] = k; // vedro, oblacno ili magla, po osnovnoj prognozi
                }
                if (p != null) prob[i] = Math.max(prob[i], p.optInt(i, 0));
                if (g != null) gust[i] = Math.max(gust[i], g.optDouble(i, 0));
                if (!hasTemp[i] && d != null && !d.isNull(i)) {
                    temp[i] = d.getDouble(i);
                    hasTemp[i] = true;
                }
            }
            if (any && !labels[q].isEmpty()) {
                used.append(used.length() == 0 ? "" : ", ").append(labels[q]);
            }
        }
        int kept = 0;
        for (int i = 0; i < n; i++) {
            if (models[i] == 0 || !hasTemp[i]) continue;
            if (bestWet[i] && wet[i] == 0) wet[i] = 1;
            if (votes[i] > 0) code[i] = Forecast.agree(codes[i], votes[i]);
            time[kept] = time[i]; prob[kept] = prob[i]; code[kept] = code[i]; wet[kept] = wet[i];
            mm[kept] = mm[i] / models[i]; temp[kept] = temp[i]; gust[kept] = gust[i];
            kept++;
        }
        Forecast f = Forecast.evaluate(Arrays.copyOf(time, kept), prob, mm, code, wet, temp, gust,
                now, o.getLong("utc_offset_seconds"));
        if (used.length() > 0) f.source = "Open-Meteo (" + used + ")";
        return f;
    }

    private String placeName(double lat, double lon) {
        try {
            List<Address> a = new Geocoder(this, Locale.forLanguageTag(lang.equals("sr") ? "sr-Latn" : lang)).getFromLocation(lat, lon, 1);
            if (a != null && !a.isEmpty() && a.get(0).getLocality() != null) return a.get(0).getLocality();
        } catch (Exception ignored) { }
        return "";
    }

    private String errorText(Exception e) {
        return e instanceof IOException ? tr(Text.K.NO_INTERNET)
                : tr(Text.K.SERVICE_DOWN);
    }

    private static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        try {
            if (c.getResponseCode() != 200) throw new IllegalStateException("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    // ---- Obavjestenje ----

    /** Pita jednom, tek kad je prva prognoza vec na ekranu. */
    private void askNotifications() {
        if (Build.VERSION.SDK_INT < 33 || prefs.getBoolean("askedNotify", false)
                || !Reminder.enabled(this) || Reminder.allowed(this)) return;
        prefs.edit().putBoolean("askedNotify", true).apply();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
    }

    /** Ikonica nema natpis, pa se novo stanje kratko ispise. */
    private void sayBell() {
        Toast.makeText(this, Reminder.label(this), Toast.LENGTH_SHORT).show();
    }

    private void notificationMenu() {
        if (!Reminder.enabled(this)) {
            Reminder.set(this, true, Reminder.minutes(this));
            updateBell();
            if (Reminder.allowed(this)) {
                sayBell();
                return;
            }
        }
        if (!Reminder.allowed(this)) {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            return;
        }
        final boolean watching = Reminder.watching(this);
        final boolean restricted = !getSystemService(PowerManager.class)
                .isIgnoringBatteryOptimizations(getPackageName());
        String[] items = {tr(Text.K.CHANGE_TIME), tr(Text.K.SUDDEN, tr(watching ? Text.K.YES : Text.K.NO)),
                tr(Text.K.TRY_NOW), tr(Text.K.TURN_OFF), tr(Text.K.CHOOSE_PLACES), tr(Text.K.BACKGROUND)};
        new AlertDialog.Builder(this).setTitle(Reminder.label(this))
                .setItems(restricted ? items : Arrays.copyOf(items, 5), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (w == 0) pickTime();
                        else if (w == 1) {
                            Reminder.setWatching(MainActivity.this, !watching);
                            notificationMenu();
                        } else if (w == 2) Reminder.test(MainActivity.this);
                        else if (w == 3) {
                            Reminder.set(MainActivity.this, false, Reminder.minutes(MainActivity.this));
                            updateBell();
                            sayBell();
                        } else if (w == 4) choosePlaces();
                        else allowBackground();
                    }
                }).show();
    }

    private void choosePlaces() {
        String[] names = new String[places.length() + 1];
        boolean[] on = new boolean[names.length];
        names[0] = tr(Text.K.MY_LOCATION);
        on[0] = Reminder.here(this);
        for (int i = 1; i < names.length; i++) {
            names[i] = places.optJSONObject(i - 1).optString("name");
            on[i] = places.optJSONObject(i - 1).optBoolean("notify", true);
        }
        new AlertDialog.Builder(this).setTitle(tr(Text.K.NOTIFY_FOR))
                .setMultiChoiceItems(names, on, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int w, boolean checked) {
                        if (w == 0) {
                            prefs.edit().putBoolean("notifyHere", checked).apply();
                        } else {
                            try {
                                places.optJSONObject(w - 1).put("notify", checked);
                            } catch (JSONException ignored) { }
                            savePlaces();
                        }
                        updateBell();
                    }
                })
                .setPositiveButton(tr(Text.K.DONE), null).show();
    }

    private void allowBackground() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void pickTime() {
        int m = Reminder.minutes(this);
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                Reminder.set(MainActivity.this, true, hour * 60 + minute);
                updateBell();
            }
        }, m / 60, m % 60, true).show();
    }

    // ---- Mjesta i tabovi ----

    private void loadPlaces() {
        try {
            places = new JSONArray(prefs.getString("places", "[]"));
            if (prefs.contains("lat")) { // grad sacuvan u verziji 1.1 ili starijoj
                places.put(new JSONObject().put("name", prefs.getString("name", ""))
                        .put("lat", prefs.getFloat("lat", 0)).put("lon", prefs.getFloat("lon", 0)));
                selected = places.length() - 1;
                prefs.edit().remove("lat").remove("lon").remove("name").apply();
                savePlaces();
            }
        } catch (JSONException e) {
            places = new JSONArray();
        }
        selected = prefs.getInt("selected", -1);
        if (selected >= places.length()) selected = -1;
    }

    private void savePlaces() {
        prefs.edit().putString("places", places.toString()).putInt("selected", selected).apply();
    }

    private void select(int index) {
        selected = index;
        askedPermission = false;
        savePlaces();
        drawTabs();
        start();
    }

    /** Ulijevo je sljedeci tab (+1), udesno prethodni (-1). */
    private void swipe(int step) {
        int next = selected + step;
        if (next < -1 || next >= places.length()) return;
        select(next);
        content.setTranslationX(step * content.getWidth() / 3f);
        content.setAlpha(0);
        content.animate().translationX(0).alpha(1).setDuration(180);
    }

    private void refresh() {
        if (!busy) start(true);
    }

    /** Vraca true dok prst povlaci sadrzaj nadolje; tada ostatak ekrana ne dobija dodir. */
    private boolean pull(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            int[] at = new int[2];
            scroll.getLocationInWindow(at);
            pulling = false;
            pullX = e.getX();
            pullY = e.getY();
            canPull = !busy && scroll.getScrollY() == 0
                    && pullY >= at[1] && pullY < at[1] + scroll.getHeight();
            return false;
        }
        if (!canPull) return false;
        float dx = e.getX() - pullX, dy = e.getY() - pullY;
        if (action == MotionEvent.ACTION_MOVE) {
            if (!pulling) {
                int slop = ViewConfiguration.get(this).getScaledTouchSlop();
                if (Math.abs(dx) > slop && Math.abs(dx) >= Math.abs(dy) || dy < -slop) canPull = false;
                if (!canPull || dy <= slop) return false;
                pulling = true;
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                swipes.onTouchEvent(cancel);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            pulled = Math.max(0, Math.min(1.3f, dy / dp(150))); // 1 je dovoljno za osvjezavanje
            content.setTranslationY(pulled * dp(60));
            pullIcon.setAlpha(Math.min(1, pulled) * (pulled >= 1 ? 1 : 0.6f));
            pullIcon.setRotation(pulled * 270);
            return true;
        }
        if (!pulling) return false;
        // Podignut prst; drugi prst ili prekid samo vracaju sadrzaj.
        canPull = pulling = false;
        content.animate().translationY(0).setDuration(200);
        pullIcon.animate().alpha(0).setDuration(200);
        if (action == MotionEvent.ACTION_UP && pulled >= 1) refresh();
        return true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            int[] at = new int[2];
            tabScroll.getLocationInWindow(at);
            // Red s tabovima ima svoje povlacenje.
            onTabs = e.getY() >= at[1] && e.getY() < at[1] + tabScroll.getHeight();
        }
        if (pull(e)) return true;
        // Poslije povlacenja ponisti dodir, da se dugme ispod prsta ne klikne.
        if (swipes.onTouchEvent(e)) e.setAction(MotionEvent.ACTION_CANCEL);
        return super.dispatchTouchEvent(e);
    }

    private void addPlace(JSONObject city) {
        double lat = city.optDouble("latitude"), lon = city.optDouble("longitude");
        for (int i = 0; i < places.length(); i++) {
            JSONObject o = places.optJSONObject(i);
            if (Math.abs(o.optDouble("lat") - lat) < 0.01 && Math.abs(o.optDouble("lon") - lon) < 0.01) {
                select(i);
                return;
            }
        }
        try {
            places.put(new JSONObject().put("name", city.optString("name")).put("lat", lat).put("lon", lon));
        } catch (JSONException e) {
            start();
            return;
        }
        select(places.length() - 1);
    }

    private void askRemove(final int index) {
        new AlertDialog.Builder(this)
                .setTitle(tr(Text.K.REMOVE_Q, places.optJSONObject(index).optString("name")))
                .setPositiveButton(tr(Text.K.REMOVE), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        places.remove(index);
                        if (index == selected) {
                            select(-1);
                        } else {
                            if (index < selected) selected--;
                            savePlaces();
                            drawTabs();
                        }
                    }
                })
                .setNegativeButton(tr(Text.K.CANCEL), null).show();
    }

    private void drawTabs() {
        updateBell();
        tabs.removeAllViews();
        for (int i = -1; i < places.length(); i++) {
            final int index = i;
            final TextView t = tab(i < 0 ? tr(Text.K.MY_LOCATION)
                    : places.optJSONObject(i).optString("name"),
                    i == selected);
            if (i < 0) t.setText(withIcon(R.drawable.ic_place, tr(Text.K.MY_LOCATION), t));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { select(index); }
            });
            if (i >= 0) {
                t.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) { askRemove(index); return true; }
                });
            }
            if (i == selected) {
                tabScroll.post(new Runnable() {
                    @Override public void run() { tabScroll.smoothScrollTo(t.getLeft() - dp(24), 0); }
                });
            }
        }
        TextView add = tab("+", false);
        add.setContentDescription(tr(Text.K.ADD_PLACE));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseCity(); }
        });
    }

    private TextView tab(String label, boolean active) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(16);
        t.setSingleLine(true);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setMinWidth(dp(48));
        t.setPadding(dp(16), 0, dp(16), 0);
        if (active) t.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(active ? 0x4D000000 : 0x26FFFFFF);
        bg.setCornerRadius(dp(24));
        t.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(48));
        lp.rightMargin = dp(8);
        tabs.addView(t, lp);
        return t;
    }

    // ---- Dodavanje grada ----

    private void chooseCity() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(tr(Text.K.EXAMPLE));
        new AlertDialog.Builder(this).setTitle(tr(Text.K.ADD_PLACE)).setView(input)
                .setMessage(tr(Text.K.REMOVE_HINT))
                .setPositiveButton(tr(Text.K.SEARCH), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String q = input.getText().toString().trim();
                        if (q.length() > 1) searchCity(q);
                    }
                })
                .setNegativeButton(tr(Text.K.CANCEL), null).show();
    }

    private void searchCity(final String q) {
        final int id = ++request;
        stopLocation();
        busy = true;
        show(CALM, R.drawable.ic_search, "…", tr(Text.K.SEARCHING, q), "", "");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final JSONArray r = new JSONObject(get(
                            "https://geocoding-api.open-meteo.com/v1/search?count=8&language="
                            + ("sr ro zh-TW ar kk".contains(lang) ? "en" : lang) + "&name="
                            + URLEncoder.encode(q, "UTF-8"))).optJSONArray("results");
                    post(id, new Runnable() {
                        @Override public void run() { pickCity(r); }
                    });
                } catch (final Exception e) {
                    post(id, new Runnable() {
                        @Override public void run() {
                            busy = false;
                            loadedAt = 0;
                            show(CALM, R.drawable.ic_offline, tr(Text.K.UNKNOWN), errorText(e), "", "");
                        }
                    });
                }
            }
        }).start();
    }

    private void pickCity(final JSONArray r) {
        busy = false;
        loadedAt = 0;
        if (r == null || r.length() == 0) {
            show(CALM, R.drawable.ic_not_found, tr(Text.K.NOT_FOUND), tr(Text.K.NOT_FOUND_LONG), "", "");
            return;
        }
        show(CALM, R.drawable.ic_place, tr(Text.K.WHERE), tr(Text.K.PICK_TO_SEE), "", "");
        String[] names = new String[r.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject o = r.optJSONObject(i);
            String region = o.optString("admin1"), country = o.optString("country");
            names[i] = o.optString("name") + (region.isEmpty() ? "" : ", " + region)
                    + (country.isEmpty() ? "" : ", " + country);
        }
        new AlertDialog.Builder(this).setTitle(tr(Text.K.PICK_CITY))
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        JSONObject o = r.optJSONObject(w);
                        addPlace(o);
                    }
                }).setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) { start(); }
                }).show();
    }

    // ---- Jezik ----

    private String tr(Text.K key, Object... args) { return Text.get(lang, key, args); }

    private void chooseLanguage() {
        new AlertDialog.Builder(this).setTitle(tr(Text.K.LANGUAGE)).setIcon(R.drawable.ic_language)
                .setSingleChoiceItems(Text.choices(), Text.index(lang), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        d.dismiss();
                        if (Text.CODES[w].equals(lang)) return;
                        prefs.edit().putString("lang", Text.CODES[w]).apply();
                        recreate();
                    }
                }).show();
    }

    // ---- Izgled ----

    private void buildUi() {
        LinearLayout box = new LinearLayout(this);
        content = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(24), dp(32), dp(24), dp(32));
        icon = new ImageView(this);
        box.addView(icon, new LinearLayout.LayoutParams(dp(136), dp(136)));
        title = text(box, 64, true, 8);
        subtitle = text(box, 24, false, 4);
        details = text(box, 17, false, 28);
        details.setLineSpacing(dp(5), 1);
        place = text(box, 16, false, 20);
        // Povlacenje nije dostupno uz citac ekrana, pa se osvjezava i dodirom na ikonicu.
        icon.setContentDescription(tr(Text.K.REFRESH));
        icon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refresh(); }
        });
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(box, new ViewGroup.LayoutParams(-1, -2));

        tabs = new LinearLayout(this);
        tabs.setPadding(dp(16), dp(12), dp(8), dp(8));
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.addView(tabs);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(tabScroll, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout middle = new FrameLayout(this);
        middle.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        pullIcon = new ImageView(this);
        pullIcon.setImageResource(R.drawable.ic_refresh);
        pullIcon.setAlpha(0f);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        at.topMargin = dp(16);
        middle.addView(pullIcon, at);
        root.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.BOTTOM);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // ikonice su uvijek lijevo
        LinearLayout icons = new LinearLayout(this);
        icons.setOrientation(LinearLayout.VERTICAL);
        bell = cornerIcon(icons, R.drawable.ic_bell, Text.K.NOTIFICATION);
        bell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { notificationMenu(); }
        });
        cornerIcon(icons, R.drawable.ic_theme, Text.K.THEME).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseTheme(); }
        });
        cornerIcon(icons, R.drawable.ic_language, Text.K.LANGUAGE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseLanguage(); }
        });
        bottom.addView(icons);
        source = text(bottom, 11, false, 0);
        source.setTextColor(0xFFE6E6E6);
        source.setGravity(Gravity.RIGHT);
        source.setPadding(dp(4), 0, dp(16), dp(16));
        source.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        background = gradient(theme, shownMood);
        painted = Palette.COLORS[theme][shownMood].clone();
        root.setBackground(background);
        edgeToEdge();
        swipes = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null || onTabs) return false;
                float dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
                if (Math.abs(dx) < dp(64) || Math.abs(dx) < 1.5f * Math.abs(dy)) return false;
                swipe(dx < 0 ? 1 : -1);
                return true;
            }
        });
    }

    private void updateBell() {
        bell.setImageResource(Reminder.active(this) ? R.drawable.ic_bell : R.drawable.ic_bell_off);
        bell.setContentDescription(Reminder.label(this));
        bell.setTooltipText(Reminder.label(this));
    }

    /** Ikonica visine reda ispred teksta. */
    private CharSequence withIcon(int image, String label, TextView target) {
        if (label.isEmpty()) return label;
        Drawable d = getDrawable(image);
        Paint.FontMetricsInt m = target.getPaint().getFontMetricsInt();
        int size = m.descent - m.ascent;
        d.setBounds(0, 0, size, size);
        SpannableString s = new SpannableString("\u00A0 " + label);
        s.setSpan(new ImageSpan(d, ImageSpan.ALIGN_BOTTOM), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private ImageView cornerIcon(LinearLayout box, int image, Text.K label) {
        ImageView v = new ImageView(this);
        v.setImageResource(image);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(tr(label));
        box.addView(v, new LinearLayout.LayoutParams(dp(52), dp(48)));
        return v;
    }

    private TextView text(LinearLayout box, int sp, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        box.addView(t, lp);
        return t;
    }

    /** Stilovi ikonica, za svaki odgovor (NO, MAYBE, YES). Prvi je pocetni. */
    private static final int[][] ICONS = {
            {R.drawable.ic_char_no, R.drawable.ic_char_maybe, R.drawable.ic_char_yes},
            {R.drawable.ic_flat_no, R.drawable.ic_flat_maybe, R.drawable.ic_flat_yes},
            {R.drawable.ic_line_no, R.drawable.ic_line_maybe, R.drawable.ic_line_yes}};
    /** Oblacno, snijeg, grmljavina i mecava, u istim stilovima. */
    private static final int[][] WEATHER = {
            {R.drawable.ic_char_cloud, R.drawable.ic_char_snow, R.drawable.ic_char_thunder, R.drawable.ic_char_blizzard},
            {R.drawable.ic_flat_cloud, R.drawable.ic_flat_snow, R.drawable.ic_flat_thunder, R.drawable.ic_flat_blizzard},
            {R.drawable.ic_line_cloud, R.drawable.ic_line_snow, R.drawable.ic_line_thunder, R.drawable.ic_line_blizzard}};

    private int icon(Forecast f) {
        int[] w = WEATHER[icons];
        switch (f.state) {
            case CLOUDY: case FOG: return w[0];
            case BLIZZARD: return w[3];
            default: break;
        }
        if (f.answer == Forecast.YES) {
            if (f.state == Forecast.State.SNOW || f.state == Forecast.State.HEAVY_SNOW) return w[1];
            if (f.state == Forecast.State.THUNDER || f.state == Forecast.State.HAIL) return w[2];
        }
        return ICONS[icons][f.answer];
    }

    private static final Text.K[] ICON_NAMES = {Text.K.CHARACTERS, Text.K.FLAT, Text.K.LINES};

    private int theme, icons, shownMood = CALM;
    /** Boje koje su trenutno na ekranu, i usred prelaza. */
    private int[] painted;
    private GradientDrawable background;
    private ValueAnimator fade;

    private static GradientDrawable gradient(int theme, int mood) {
        GradientDrawable.Orientation[] o = {GradientDrawable.Orientation.TOP_BOTTOM,
                GradientDrawable.Orientation.TL_BR, GradientDrawable.Orientation.TOP_BOTTOM,
                GradientDrawable.Orientation.TR_BL};
        return new GradientDrawable(o[theme], Palette.COLORS[theme][mood]);
    }

    private void fadeTo(int mood) {
        if (mood == shownMood) return;
        shownMood = mood;
        fadeColors();
    }

    private void fadeColors() {
        if (fade != null) fade.cancel();
        final int[] from = painted.clone(), to = Palette.COLORS[theme][shownMood];
        final ArgbEvaluator mix = new ArgbEvaluator();
        fade = ValueAnimator.ofFloat(0, 1).setDuration(220);
        fade.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                float t = a.getAnimatedFraction();
                painted = new int[]{(Integer) mix.evaluate(t, from[0], to[0]),
                        (Integer) mix.evaluate(t, from[1], to[1])};
                background.setColors(painted);
            }
        });
        fade.start();
    }

    /** Pozadina ide i ispod statusne i navigacione trake, a sadrzaj izmedju njih. */
    private void edgeToEdge() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in;
            }
        });
    }

    // ---- Teme ----

    /** Prozor ostaje otvoren, pa se izbor odmah vidi i iza njega. */
    private void chooseTheme() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(8), dp(16), dp(4));
        fillThemes(list);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        new AlertDialog.Builder(this).setTitle(tr(Text.K.THEME)).setIcon(R.drawable.ic_theme)
                .setView(scroll).setPositiveButton(tr(Text.K.DONE), null).show();
    }

    private void fillThemes(final LinearLayout list) {
        list.removeAllViews();
        heading(list, Text.K.ICONS);
        LinearLayout styles = new LinearLayout(this);
        for (int i = 0; i < ICONS.length; i++) {
            final int index = i;
            LinearLayout card = option(i == icons);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            for (int mood : new int[]{Forecast.YES, Forecast.MAYBE, Forecast.NO}) {
                ImageView v = new ImageView(this);
                v.setImageResource(ICONS[i][mood]);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
                lp.bottomMargin = dp(4);
                card.addView(v, lp);
            }
            TextView name = text(card, 13, i == icons, 2);
            name.setText(tr(ICON_NAMES[i]));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    icons = index;
                    prefs.edit().putInt("icons", icons).apply();
                    Loaded l = loaded.get(cacheKey(selected));
                    if (!busy && loadedAt != 0 && l != null) render(l);
                    fillThemes(list);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(6);
            styles.addView(card, lp);
        }
        list.addView(styles, new LinearLayout.LayoutParams(-1, -2));

        heading(list, Text.K.COLORS);
        for (int i = 0; i < Palette.COLORS.length; i++) {
            final int index = i;
            LinearLayout item = option(i == theme);
            TextView name = text(item, 16, i == theme, 0);
            name.setText(tr(Palette.NAMES[i]));
            name.setGravity(Gravity.START);
            LinearLayout row = new LinearLayout(this);
            row.addView(preview(i, Forecast.YES, Text.K.YES), previewSize(0));
            row.addView(preview(i, Forecast.MAYBE, Text.K.MAYBE), previewSize(8));
            row.addView(preview(i, Forecast.NO, Text.K.NO), previewSize(8));
            LinearLayout.LayoutParams rowSize = new LinearLayout.LayoutParams(-1, -2);
            rowSize.topMargin = dp(6);
            item.addView(row, rowSize);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (index == theme) return;
                    theme = index;
                    prefs.edit().putInt("theme", theme).apply();
                    background.setOrientation(gradient(theme, shownMood).getOrientation());
                    fadeColors();
                    fillThemes(list);
                }
            });
            LinearLayout.LayoutParams itemSize = new LinearLayout.LayoutParams(-1, -2);
            itemSize.bottomMargin = dp(6);
            list.addView(item, itemSize);
        }
    }

    private void heading(LinearLayout list, Text.K key) {
        TextView t = text(list, 14, true, 8);
        t.setText(tr(key));
        t.setTextColor(0xFFBDBDBD);
        t.setGravity(Gravity.START);
        t.setPadding(0, 0, 0, dp(6));
    }

    private LinearLayout option(boolean chosen) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(8), dp(8), dp(8), dp(10));
        item.setSelected(chosen);
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(chosen ? 0x33FFFFFF : 0x12FFFFFF);
        if (chosen) frame.setStroke(dp(2), Color.WHITE);
        frame.setCornerRadius(dp(16));
        item.setBackground(frame);
        return item;
    }

    private LinearLayout.LayoutParams previewSize(int left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(92), 1);
        lp.leftMargin = dp(left);
        return lp;
    }

    /** Umanjen izgled ekrana za jedan odgovor. */
    private View preview(int theme, int mood, Text.K answer) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        GradientDrawable g = gradient(theme, mood);
        g.setCornerRadius(dp(12));
        card.setBackground(g);
        ImageView v = new ImageView(this);
        v.setImageResource(ICONS[icons][mood]);
        card.addView(v, new LinearLayout.LayoutParams(dp(50), dp(50)));
        TextView t = text(card, 12, true, 4);
        t.setText(tr(answer));
        t.setSingleLine(true);
        return card;
    }

    private void show(int mood, int i, String t, String s, String d, String p) {
        fadeTo(mood);
        source.setText("");
        icon.setImageResource(i);
        title.setTextSize(64);
        title.setText(t);
        subtitle.setText(s);
        details.setText(d);
        details.setVisibility(d.isEmpty() ? View.GONE : View.VISIBLE);
        place.setText(withIcon(R.drawable.ic_place, p, place));
        place.setVisibility(p.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
