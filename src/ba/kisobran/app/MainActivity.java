package ba.kisobran.app;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ArgbEvaluator;
import android.animation.TimeAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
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
import android.os.SystemClock;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.text.Layout;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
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
import java.util.TimeZone;

public class MainActivity extends Activity {
    /** Pozadina dok nema odgovora. */
    private static final int CALM = Forecast.MAYBE;
    private static final long FRESH_MS = 10 * 60 * 1000L;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private String lang;
    private ImageView bell, newVersion, pullIcon;
    private Updater updater;
    private ScrollView scroll;
    /** Povlacenje nadolje za osvjezavanje. */
    private boolean canPull, pulling;
    private float pullX, pullY, pulled;
    private LinearLayout root, content, dots, menuRows;
    /** Izabrano mjesto na vrhu; dodir otvara spisak svih mjesta. */
    private TextView current;
    private PopupWindow menu;
    /** Zahtjev uz koji je vec pokrenuto ucitavanje ostalih mjesta. */
    private int prefetched = -1;
    private ImageView icon;
    private TextView title, subtitle, details, source;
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
        loadPlaces();
        if (state == null) {
            selected = asked(getIntent());
            todo = getIntent().getStringExtra(TODO);
        }
        look(selected);
        font = Font.valid(prefs.getInt("font", 0), lang);
        scene = new Scene(sceneStyle, 0.3f);
        scene.lights = festive();
        buildUi();
        updater = new Updater(this);
        drawHeader();
        updateIcon();
        updater.opened();
        Reminder.schedule(this, false);
    }

    /** Dodir na widget otvara njegovo mjesto; -1 je trenutna lokacija. */
    private int asked(Intent intent) {
        String k = intent == null ? null : intent.getStringExtra(Widget.PLACE);
        if (k == null) return selected;
        if (k.equals(Widget.HERE)) return -1;
        for (int i = 0; i < places.length(); i++) {
            JSONObject o = places.optJSONObject(i);
            if (k.equals(Widget.key(o.optDouble("lat"), o.optDouble("lon")))) return i;
        }
        return selected; // mjesto je u medjuvremenu uklonjeno
    }

    static final String TODO = "todo";
    /** Prozor koji je trazen dugmetom u obavjestenju; otvara se cim ima prognoze. */
    private String todo;

    private void todo() {
        if (todo == null || shown() == null || panel != null || !opened()) return;
        String what = todo;
        todo = null;
        if (what.equals("share")) share();
        else openHours(what.equals("tomorrow"));
    }

    /** Dok se bira jezik ili dok aplikacija nije na ekranu ne otvara se nista. */
    private boolean opened() { return !prefs.getBoolean("pickLanguage", false) && resumed; }

    private boolean resumed;

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        todo = intent.getStringExtra(TODO);
        if (todo != null) {
            if (menu != null) menu.dismiss();
            if (panel != null) panel.dismiss();
        }
        int index = asked(intent);
        if (index == selected) return;
        if (menu != null) menu.dismiss();
        if (panel != null) panel.dismiss();
        select(index);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("asked", askedPermission);
    }

    @Override protected void onResume() {
        super.onResume();
        updateBell();
        if (!prefs.getBoolean("pickLanguage", false)) begin();
        else if (panel == null) chooseLanguage(true);
    }

    private void begin() {
        Loaded shown = loaded.get(cacheKey(selected));
        if (!busy && System.currentTimeMillis() - loadedAt > FRESH_MS) start();
        else if (opened && !busy && shown != null) play(shown.forecast);
        opened = false;
        updater.resumed();
        checkUpdate();
        if (panelFill != null) panelFill.run();
        resumed = true;
        if (todo != null) ui.post(new Runnable() { // tek kad se zatvori prozor koji je bio otvoren
            @Override public void run() { todo(); }
        });
        news();
    }

    @Override protected void onDestroy() {
        stopMotion();
        updater.close();
        if (menu != null) menu.dismiss();
        if (panel != null) {
            panel.setOnDismissListener(null);
            panel.dismiss();
        }
        request++;
        stopLocation();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---- Nova verzija na GitHubu ----

    /** Broj repozitorija se ne mijenja ni kad se promijeni ime naloga; ime je rezerva. */
    private static final String[] RELEASES = {
            "https://api.github.com/repositories/1509073427/releases/latest",
            "https://api.github.com/repos/ststzs/UmmBrella/releases/latest"};
    private boolean checkingUpdate;

    /** Dok je aplikacija na ekranu, provjera se ponavlja. */
    private final Runnable checkAgain = new Runnable() {
        @Override public void run() { checkUpdate(); }
    };

    /** Prozor ili spisak je otvoren, pa ga ponuda ne smije prekriti. */
    boolean occupied() { return menu != null || panel != null; }

    /** Pri otvaranju i svakih 15 minuta, u pozadini; greske se zanemaruju do sljedece provjere. */
    private void checkUpdate() {
        ui.removeCallbacks(checkAgain);
        ui.postDelayed(checkAgain, Update.CHECK_MS + 1000);
        if (checkingUpdate || (!asked && !Update.due(prefs.getLong("updateChecked", 0), System.currentTimeMillis(),
                Update.CHECK_MS))) return;
        checkingUpdate = true;
        new Thread(new Runnable() {
            @Override public void run() {
                String json = null;
                try {
                    try {
                        json = get(RELEASES[0]);
                    } catch (IllegalStateException e) {
                        json = get(RELEASES[1]);
                    }
                } catch (Exception ignored) { }
                final String found = json;
                ui.post(new Runnable() {
                    @Override public void run() {
                        checkingUpdate = false;
                        answerCheck(found != null && offerUpdate(found));
                    }
                });
            }
        }).start();
    }

    /** Korisnik je sam trazio provjeru, pa mu se kaze i kad nema nista novo. */
    private boolean asked;

    private void answerCheck(boolean ok) {
        if (!asked) return;
        asked = false;
        if (checkResult == null || isFinishing()) return; // prozor je zatvoren
        checkResult.setText(!ok ? tr(Text.K.CHECK_FAILED) : updater.available() ? updater.title() : tr(Text.K.LATEST));
        if (ok && updater.available()) updater.open();
    }

    private boolean offerUpdate(String json) {
        prefs.edit().putLong("updateChecked", System.currentTimeMillis()).apply();
        return !isFinishing() && updater.found(json);
    }

    /** Ikonica iznad zvonca dok god postoji novija verzija; tackica znaci da je vec preuzeta. */
    void updateIcon() {
        boolean on = updater.available();
        newVersion.setVisibility(on ? View.VISIBLE : View.GONE);
        if (!on) return;
        newVersion.setImageResource(updater.downloaded() ? R.drawable.ic_update_ready : R.drawable.ic_update);
        newVersion.setContentDescription(updater.title());
    }

    // ---- Animacija ikonice ----

    private static final int NONE = 0, QUICK = 1, FULL = 2;
    /** Kako ce se pojaviti sljedeca prognoza. */
    private int move = FULL;
    private int moveFrom = 1;
    private boolean opened;
    private ValueAnimator motion;

    private boolean festive() {
        return party || prefs.getBoolean("festive", true) && Daily.festive(System.currentTimeMillis(), TimeZone.getDefault());
    }

    private Face hatted(Face f) {
        f.hat = festive();
        return f;
    }

    /** Mirna ikonica; uz kapu je crta Face, jer je crtezi iz res nemaju. */
    private void still(ImageView v, Forecast f, int style) {
        if (style == 0 && festive()) v.setImageDrawable(hatted(new Face(kind(f), true)).rest());
        else v.setImageResource(icon(f, style));
    }

    /** Dodir na ikonicu. Citac ekrana ne moze povuci nadolje, pa za njega dodir osvjezava. */
    private void poke() {
        final Loaded l = loaded.get(cacheKey(selected));
        AccessibilityManager reader = getSystemService(AccessibilityManager.class);
        if (talking != null || speech.on()) {
            icon.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            answer();
            return;
        }
        if (busy || loadedAt == 0 || l == null || (reader != null && reader.isTouchExplorationEnabled())) {
            refresh();
            return;
        }
        if (sliding != null) return;
        icon.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        long now = SystemClock.uptimeMillis();
        taps = now - tappedAt <= Facts.TAP_MS ? taps + 1 : 1;
        tappedAt = now;
        if (taps == Facts.TAPS) {
            taps = 0;
            tell(l.forecast);
            return;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        stopMotion();
        final Face.Kind kind = kind(l.forecast);
        final Face face = icons == 0 ? hatted(new Face(kind, true)) : null;
        if (face != null) icon.setImageDrawable(face);
        final float unit = dp(136) / 212f;
        final ValueAnimator a = ValueAnimator.ofFloat(0, Face.POKE).setDuration((long) (Face.POKE * 1000));
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float t = (Float) v.getAnimatedValue();
                Face.poke(icon, kind, face != null, t, unit);
                if (face != null) face.poke(t);
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (motion != a) return;
                stopMotion();
                still(icon, l.forecast, icons);
            }
        });
        motion = a;
        a.start();
    }

    // ---- Zanimljivosti: treci dodir, pa lik progovori ----

    private Speech speech;
    private TimeAnimator talking;
    private Face talkFace;
    private int taps;
    private long tappedAt;
    /** Poslije ove recenice odmah ide sljedeca. */
    private boolean another;
    private String[] facts;
    private float mouth, mouthSpeed, sway, talked, hop;
    /** Koliko se lik sklonio tekstu, od 0 do 1. */
    private float lift;
    /** Koliko se uz to spusti cijeli sadrzaj na malom ekranu, u pikselima. */
    private float shift, shiftNow;
    private final Runnable hushLater = new Runnable() {
        @Override public void run() { quiet(); }
    };

    private void tell(Forecast f) {
        stopMotion();
        scroll.scrollTo(0, 0);
        mouth = mouthSpeed = sway = talked = lift = shiftNow = hop = 0;
        another = false;
        talkFace = icons == 0 ? hatted(new Face(kind(f), true)) : null;
        if (talkFace != null) icon.setImageDrawable(talkFace.rest());
        if (!say()) return;
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        talking = new TimeAnimator();
        talking.setTimeListener(new TimeAnimator.TimeListener() {
            @Override public void onTimeUpdate(TimeAnimator a, long total, long delta) {
                if (talking == a) talk(Math.min(0.1f, delta / 1000f));
            }
        });
        talking.start();
    }

    /** Dodir dok govori: prvo dovrsi recenicu, pa tek onda sljedeca. */
    private void answer() {
        hop = 0;
        if (talking == null) say();
        else if (speech.writing()) speech.finish();
        else if (speech.on()) {
            another = true;
            speech.leave();
        }
    }

    /** Sljedeca zanimljivost, smjestena izmedju vrha i lika. */
    private boolean say() {
        String fact = nextFact();
        if (fact == null) return false;
        int top = content.getTop() + icon.getTop() + dp(26); // lik se spusti i smanji
        int height = speech.say(fact, font(false), sceneStyle != Scene.NONE,
                Math.min(scroll.getWidth() - dp(40), dp(340)), top + dp(32));
        shift = Math.max(0, height + dp(4) - top);
        speech.bottom = top + shift;
        if (ValueAnimator.areAnimatorsEnabled()) return true;
        speech.finish();
        speech.step(1);
        lift = 1;
        shiftNow = shift;
        makeRoom();
        ui.removeCallbacks(hushLater);
        ui.postDelayed(hushLater, (long) (speech.reading() * 1000));
        return true;
    }

    /** Svih sto dodje na red prije nego sto se neka ponovi, i poslije ponovnog otvaranja. */
    private String nextFact() {
        if (facts == null) {
            List<String> all = new ArrayList<>();
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(
                    getAssets().open("facts/" + lang + ".txt"), "UTF-8"))) {
                for (String s; (s = in.readLine()) != null; ) if (!s.isEmpty()) all.add(s);
            } catch (IOException ignored) { }
            facts = all.toArray(new String[0]);
        }
        if (facts.length != Facts.COUNT) return null;
        long seed = prefs.getLong("factSeed", 0);
        int at = prefs.getInt("factAt", 0);
        if (seed == 0) seed = System.currentTimeMillis();
        if (at >= Facts.COUNT) {
            seed = Facts.reseed(seed);
            at = 0;
        }
        prefs.edit().putLong("factSeed", seed).putInt("factAt", at + 1).apply();
        return facts[Facts.order(seed)[at]];
    }

    private void talk(float seconds) {
        if (occupied()) speech.leave();
        if (speech.on() && !speech.step(seconds)) {
            speech.clear();
            if (another) say();
            another = false;
        }
        float want = speech.open();
        for (float left = seconds; left > 0; left -= 0.004f) { // opruga, malim koracima da ostane mirna
            float dt = Math.min(left, 0.004f);
            mouthSpeed += (1500 * (want - mouth) - 62 * mouthSpeed) * dt;
            mouth = Face.clamp(mouth + mouthSpeed * dt);
        }
        boolean here = speech.on() && (another || speech.faded() < 0.75f);
        lift += ((here ? 1 : 0) - lift) * Math.min(1, seconds * 7);
        sway += ((speech.writing() ? 1 : 0) - sway) * Math.min(1, seconds * 6);
        shiftNow += (shift - shiftNow) * Math.min(1, seconds * 7);
        talked += seconds;
        hop += seconds;
        if (!speech.on() && lift < 0.01f) {
            quiet();
            return;
        }
        if (talkFace != null) talkFace.speak(mouth, talked);
        makeRoom();
    }

    private void makeRoom() {
        float jump = 0.13f * (float) (Math.exp(-7 * hop) * Math.sin(22 * hop)), size = 1 - 0.14f * lift;
        icon.setScaleX(size * (1 + jump));
        icon.setScaleY(size * (1 - jump + (talkFace != null ? 0.018f : 0.07f) * mouth)); // bez lica govori cijela ikonica
        icon.setTranslationY(dp(19) * lift);
        icon.setRotation(2 * sway * (float) Math.sin(5.2f * talked));
        content.setTranslationY(shiftNow * lift);
    }

    /** Prekid u bilo kom trenutku; ikonica ostaje sa zatvorenim ustima. */
    private void stopTalk() {
        if (talking == null && !speech.on()) return;
        TimeAnimator a = talking;
        talking = null;
        if (a != null) a.cancel();
        ui.removeCallbacks(hushLater);
        if (talkFace != null) talkFace.speak(0, 0);
        speech.hush();
        content.setTranslationY(0);
    }

    private void quiet() {
        if (talking == null && !speech.on()) return;
        stopMotion();
        Loaded l = shown();
        if (l != null) still(icon, l.forecast, icons);
    }

    /** Lik ili ikonica za tu prognozu, i van aplikacije. */
    static Drawable character(Context c, Forecast f, int style) {
        return style == 0 ? new Face(kind(f), true) : c.getDrawable(icon(f, style)).mutate();
    }

    static int icon(int answer, int style) { return ICONS[style][answer]; }

    private static Face.Kind kind(Forecast f) {
        if (f.raincoat) return Face.Kind.GALE;
        if (f.blizzard()) return Face.Kind.BLIZZARD;
        if (f.state == Forecast.State.CLOUDY || f.state == Forecast.State.FOG) return Face.Kind.CLOUD;
        if (f.answer == Forecast.NO) return Face.Kind.SUN;
        if (f.answer == Forecast.MAYBE) return Face.Kind.MAYBE;
        switch (f.state) {
            case SNOW: case HEAVY_SNOW: return Face.Kind.SNOW;
            case THUNDER: case HAIL: return Face.Kind.THUNDER;
            default: return Face.Kind.RAIN;
        }
    }

    private void play(final Forecast f) {
        stopMotion();
        final boolean quick = move == QUICK, faces = icons == 0; // samo likovi imaju lice
        boolean skip = move == NONE;
        move = FULL;
        if (sliding != null) { // prognoza je stigla usred povlacenja, koje samo nosi ikonicu
            mainKind(f);
            slide(0);
            return;
        }
        if (skip || !ValueAnimator.areAnimatorsEnabled()) return; // animacije iskljucene u telefonu
        final Face.Kind kind = kind(f);
        final int dir = moveFrom;
        final Face face = faces ? hatted(new Face(kind, quick)) : null;
        if (faces) icon.setImageDrawable(face);
        final float length = Face.length(faces, quick), unit = dp(136) / 212f;
        final ValueAnimator a = ValueAnimator.ofFloat(0, length).setDuration((long) (length * 1000));
        a.setInterpolator(new LinearInterpolator());
        ValueAnimator.AnimatorUpdateListener step = new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                float t = (Float) v.getAnimatedValue();
                Face.place(icon, kind, faces, quick, dir, t, unit);
                if (faces) face.at(t);
                if (!quick) {
                    appear(title, t - 0.1f);
                    appear(subtitle, t - 0.2f);
                    appear(details, t - 0.3f);
                }
            }
        };
        a.addUpdateListener(step);
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (motion != a) return; // prekinuta, vec je na redu druga
                stopMotion();
                still(icon, f, icons);
            }
        });
        motion = a;
        step.onAnimationUpdate(a); // prvi kadar odmah, da se mirna ikonica ne vidi na tren
        a.start();
    }

    private void appear(View v, float t) {
        float k = Face.out(t / 0.4f);
        v.setAlpha(k);
        v.setTranslationY(dp(16) * (1 - k));
    }

    private void stopMotion() {
        stopTalk();
        ValueAnimator a = motion;
        motion = null;
        if (a != null) a.cancel();
        Face.still(icon);
        for (View v : new View[]{title, subtitle, details}) {
            v.setAlpha(1);
            v.setTranslationX(0);
            v.setTranslationY(0);
        }
        for (View v : new View[]{hoursPill, sharePill}) {
            v.setAlpha(1);
            v.setTranslationX(0);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        opened = true;
        scene.run(true);
    }

    // ---- Povlacenje na susjedno mjesto ----

    /** Susjedno mjesto, rasporedjeno isto kao izabrano; vidi se samo dok traje povlacenje. */
    private ScrollView besideScroll;
    private ImageView besideIcon;
    private TextView besideTitle, besideSubtitle, besideDetails;
    /** Koje mjesto je upravo upisano u susjedno. */
    private int beside = Integer.MIN_VALUE;
    private int[] besideColors;
    private Face mainFace, besideFace;
    private Face.Kind mainKind, besideKind;
    private boolean besideFaces;
    private Drift drift = new Drift();
    private TimeAnimator sliding;
    /** Boje prate prst; kad se prelazak potvrdi, zavrsava ih obican prelaz boja. */
    private boolean tinting;
    private float downX, downY, slideX;
    /** 0 jos nije jasno, 1 povlaci se u stranu, -1 nije to. */
    private int sideways = -1;
    private VelocityTracker tracker;
    private long movedAt;

    /** Ima li mjesta za korak ulijevo (-1) ili udesno (+1) u spisku. */
    private boolean neighbor(int step) { return selected + step >= -1 && selected + step < places.length(); }

    /** Vraca true dok prst vuce mjesto u stranu; ostatak ekrana tada ne dobija dodir. */
    private boolean slideTouch(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            sideways = 0;
            downX = e.getX();
            downY = e.getY();
            if (tracker == null) tracker = VelocityTracker.obtain();
            tracker.clear();
        }
        if (sideways < 0) return false;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            tracker.addMovement(e);
            movedAt = action == MotionEvent.ACTION_MOVE ? e.getEventTime() : 0;
        }
        float dx = e.getX() - downX, dy = e.getY() - downY;
        boolean animate = ValueAnimator.areAnimatorsEnabled();
        if (action == MotionEvent.ACTION_MOVE) {
            if (sideways == 0) {
                int slop = ViewConfiguration.get(this).getScaledTouchSlop();
                if (Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
                if (Math.abs(dx) < 1.2f * Math.abs(dy)) {
                    sideways = -1;
                    return false;
                }
                sideways = 1;
                slideX = downX + Math.signum(dx) * slop; // da sadrzaj ne skoci
                MotionEvent cancel = MotionEvent.obtain(e); // dugme ispod prsta se ne klikne
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                if (animate) startSlide();
            }
            if (animate) drift.drag((e.getX() - slideX) / Math.max(1, root.getWidth()));
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) return false;
        boolean mine = sideways == 1;
        sideways = -1; // podignut prst, drugi prst ili prekid
        if (!mine) return false;
        if (sliding == null) { // animacije su iskljucene u telefonu
            int step = dx < 0 ? 1 : -1;
            if (action == MotionEvent.ACTION_UP && Math.abs(dx) >= dp(64) && neighbor(step)) select(selected + step);
            return true;
        }
        if (action != MotionEvent.ACTION_UP) {
            drift.drop();
            return true;
        }
        // Podizanje se ne mjeri: prst koji je tek stao inace izgleda kao da ide nazad.
        tracker.computeCurrentVelocity(1000);
        boolean stopped = e.getEventTime() - movedAt > 60;
        int step = drift.release(stopped ? 0 : tracker.getXVelocity() / Math.max(1, root.getWidth()));
        if (step != 0) turn(step);
        return true;
    }

    private void startSlide() {
        if (fade != null) fade.cancel();
        tinting = true;
        if (sliding != null) {
            drift.grab(neighbor(-1), neighbor(1));
        } else {
            if (talking == null) lift = 0; // inace se vrati na svoju velicinu usput
            stopMotion();
            drift = new Drift();
            drift.grab(neighbor(-1), neighbor(1)); // prije start(), koji odmah salje prvi kadar
            Loaded l = loaded.get(cacheKey(selected));
            mainKind(!busy && loadedAt != 0 && l != null ? l.forecast : null);
            sliding = new TimeAnimator();
            sliding.setTimeListener(new TimeAnimator.TimeListener() {
                @Override public void onTimeUpdate(TimeAnimator a, long total, long delta) {
                    slide(delta / 1000f);
                }
            });
            sliding.start();
        }
    }

    /** Ikonica izabranog mjesta za vrijeme povlacenja; null dok nema prognoze. */
    private void mainKind(Forecast f) {
        mainKind = f == null ? null : kind(f);
        mainFace = f == null || icons != 0 ? null : hatted(new Face(mainKind, true));
        if (mainFace != null) icon.setImageDrawable(mainFace);
    }

    private void fillBeside(int index) {
        beside = index;
        boolean any = index >= -1 && index < places.length();
        besideScroll.setVisibility(any ? View.VISIBLE : View.INVISIBLE);
        besideColors = null;
        if (!any) return;
        Loaded l = loaded.get(cacheKey(index));
        Forecast f = l != null && l.fresh() ? l.forecast : null;
        int style = chosen(index, "icons");
        besideKind = f == null ? null : kind(f);
        besideFaces = style == 0;
        besideFace = f == null || !besideFaces ? null : hatted(new Face(besideKind, true));
        if (besideFace != null) besideIcon.setImageDrawable(besideFace);
        else besideIcon.setImageResource(f == null ? R.drawable.ic_loading : icon(f, style));
        besideTitle.setTextSize(f != null && f.longTitle() ? 36 : 64);
        besideMore.setVisibility(f == null ? View.GONE : View.INVISIBLE);
        besideTitle.setText(f == null ? "…" : f.title(lang));
        besideSubtitle.setText(f == null ? tr(Text.K.CHECKING) : f.subtitle(lang));
        besideDetails.setText(f == null ? "" : words(f, besideDetails));
        besideDetails.setVisibility(f == null ? View.GONE : View.VISIBLE);
        if (f != null) besideColors = Palette.COLORS[chosen(index, "theme")][f.answer];
    }

    /** Susjed postaje izabran bez skoka, a dosadasnje mjesto odlazi kao njegov susjed. */
    private void turn(int step) {
        tinting = false;
        select(selected + step);
        fadeColors(); // boje su ostale na pola puta
        if (sliding == null) return;
        drift.turn(step);
        beside = Integer.MIN_VALUE;
        slide(0);
    }

    private void slide(float seconds) {
        drift.step(seconds);
        if (drift.calm()) {
            stopSlide();
            return;
        }
        int next = drift.at == 0 ? beside : selected + (drift.at < 0 ? 1 : -1);
        if (next != beside) fillBeside(next);
        float now = SystemClock.uptimeMillis() % 100000 / 1000f;
        carry(icon, mainFace, mainKind, icons == 0, drift.main, drift.at, now, title, subtitle, details, hoursPill, sharePill);
        if (lift > 0.01f) {
            lift -= lift * Math.min(1, seconds * 9);
            icon.setScaleX(icon.getScaleX() * (1 - 0.14f * lift));
            icon.setScaleY(icon.getScaleY() * (1 - 0.14f * lift));
            icon.setTranslationY(icon.getTranslationY() + dp(19) * lift);
        }
        if (besideScroll.getVisibility() == View.VISIBLE) {
            carry(besideIcon, besideFace, besideKind, besideFaces, drift.other, drift.beside(), now,
                    besideTitle, besideSubtitle, besideDetails);
        }
        scene.gust(drift.main.bend);
        if (!tinting) return;
        int[] home = Palette.COLORS[theme][shownMood];
        float k = besideColors == null ? 0 : Math.min(1, Math.abs(drift.at));
        int[] c = new int[2];
        for (int i = 0; i < 2; i++) { // postepeno, i kad je mjesto uhvaceno usred ranijeg prelaza
            int to = besideColors == null ? home[i] : Scene.mix(home[i], besideColors[i], k);
            c[i] = Scene.mix(painted[i], to, 0.5f);
        }
        paint(c);
    }

    private void carry(ImageView v, Face face, Face.Kind kind, boolean faces, Drift.Lean lean, float at, float now,
                       View... texts) {
        Face.drift(v, kind, faces, lean, at, root.getWidth(), dp(1));
        if (face != null) face.blow(lean, at, now);
        for (View t : texts) {
            t.setTranslationX(at * root.getWidth() * 0.6f);
            t.setAlpha(Face.clamp(1 - 1.5f * Math.abs(at)));
        }
    }

    /** Sve na svoje mjesto, i kad se prekine usred kretanja. */
    private void stopSlide() {
        if (sliding == null) return;
        sliding.cancel();
        sliding = null;
        drift.drop();
        sideways = -1;
        beside = Integer.MIN_VALUE;
        besideScroll.setVisibility(View.INVISIBLE);
        scene.gust(0);
        stopMotion();
        Loaded l = loaded.get(cacheKey(selected));
        if (mainFace != null && l != null) still(icon, l.forecast, icons);
        mainFace = besideFace = null;
        if (tinting) paint(Palette.COLORS[theme][shownMood].clone());
        tinting = false;
    }

    private void paint(int[] colors) {
        painted = colors;
        background.setColors(painted);
        scene.colors(painted[0], painted[1]);
    }

    @Override protected void onStop() {
        stopSlide();
        quiet();
        scene.run(false);
        behind.stop();
        // Tek kad aplikacija nije na ekranu, jer neki telefoni tada osvjeze pocetni ekran.
        if (!isChangingConfigurations() && !updater.loading()) AppIcon.apply(this, appIcon());
        ui.removeCallbacks(checkAgain);
        final Context app = getApplicationContext();
        if (Widget.ids(app).length > 0) { // tema, jezik, font ili prognoza su se mozda promijenili
            new Thread(new Runnable() {
                @Override public void run() { Widget.drawAll(app); }
            }).start();
        }
        super.onStop();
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
        if (known != null && known.test) loaded.remove(cacheKey(selected));
        // Boja ostaje ista dok ne stigne odgovor, da ekran ne treperi.
        show(shownMood, R.drawable.ic_loading, "…", tr(Text.K.CHECKING), "");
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
        notice(R.drawable.ic_place, tr(Text.K.WHERE), tr(Text.K.NO_LOCATION), "");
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
                    final Forecast f = forecast(MainActivity.this, lat, lon);
                    final String where = name != null ? name : placeName(lat, lon);
                    if (name == null) { // za obavjestenje, koje u pozadini ne trazi lokaciju
                        prefs.edit().putString("lastLocation", new JSONObject().put("name", where)
                                .put("lat", lat).put("lon", lon).toString()).apply();
                    }
                    Widget.know(MainActivity.this, lat, lon, f);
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
                            notice(R.drawable.ic_offline, tr(Text.K.UNKNOWN), errorText(e), "");
                        }
                    });
                }
            }
        }).start();
    }

    // ---- Vec ucitane prognoze, da prebacivanje izmedju mjesta bude trenutno ----

    private static final String HERE = "here", LAST = "last";
    /** Koristi se samo na glavnoj niti. */
    private final Map<String, Loaded> loaded = new HashMap<>();

    private static final class Loaded {
        final Forecast forecast;
        final String where;
        final double lat, lon;
        final long at;
        /** Izmisljena prognoza iz panela za testiranje; ne smije u widget, obavjestenja ni pogodjene odgovore. */
        boolean test;

        Loaded(Forecast forecast, String where, double lat, double lon) {
            this(forecast, where, lat, lon, System.currentTimeMillis());
        }

        Loaded(Forecast forecast, String where, double lat, double lon, long at) {
            this.at = at;
            this.forecast = forecast;
            this.where = where;
            this.lat = lat;
            this.lon = lon;
        }

        boolean fresh() { return System.currentTimeMillis() - at <= FRESH_MS; }
    }

    /** Zadnja lokacija telefona, ista koju koriste obavjestenja; null ako je nema. */
    private JSONObject lastLocation() {
        try {
            return new JSONObject(prefs.getString("lastLocation", ""));
        } catch (JSONException e) {
            return null;
        }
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
        if (!l.test) Reminder.seen(this, l.lat, l.lon, f);
        scene.weather(f);
        show(f.answer, icon(f, icons), f.title(lang), f.subtitle(lang), words(f, details));
        still(icon, f, icons);
        more.setVisibility(View.VISIBLE);
        if (l.test) guess.setVisibility(View.GONE);
        else ask(l);
        drawHeader();
        if (f.longTitle()) title.setTextSize(36);
        source.setText(l.test ? "TEST" : tr(Text.K.SOURCE, f.source));
        source.setOnClickListener(!l.test ? null : new View.OnClickListener() {
            @Override public void onClick(View v) { tester(); }
        });
        source.setClickable(l.test);
        source.setVisibility(View.VISIBLE);
        play(f);
        ui.post(new Runnable() {
            @Override public void run() { todo(); }
        });
    }

    /** U pozadini ucita ostala mjesta; greske se zanemaruju, ucitace se kad se otvore. */
    private void prefetch(final int id) {
        prefetched = id;
        final List<JSONObject> missing = new ArrayList<>();
        for (int i = 0; i < places.length(); i++) {
            Loaded l = loaded.get(cacheKey(i));
            if (l == null || !l.fresh()) missing.add(places.optJSONObject(i));
        }
        final JSONObject last = loaded.get(HERE) == null ? lastLocation() : null;
        if (last != null) missing.add(last);
        if (missing.isEmpty()) return;
        new Thread(new Runnable() {
            @Override public void run() {
                for (final JSONObject o : missing) {
                    if (id != request) return; // korisnik je vec presao na drugo mjesto
                    final double lat = o.optDouble("lat"), lon = o.optDouble("lon");
                    try {
                        final Loaded l = new Loaded(forecast(MainActivity.this, lat, lon), o.optString("name"), lat, lon);
                        Widget.know(MainActivity.this, lat, lon, l.forecast);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                loaded.put(o == last ? LAST : key(lat, lon), l);
                                if (menu != null) drawHeader();
                            }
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
    static Forecast forecast(Context c, double lat, double lon) throws Exception {
        // Dvije decimale (oko 1 km) su dovoljne za prognozu.
        return fetch(String.format(Locale.ROOT,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                + "&hourly=precipitation_probability,precipitation,weather_code,"
                + "temperature_2m,wind_gusts_10m,uv_index&timezone=auto&timeformat=unixtime"
                + "&forecast_days=3", lat, lon), Reminder.outing(c));
    }

    /** Poredi vise modela; ako to ne uspije, koristi samo osnovnu prognozu. */
    private static Forecast fetch(String url, Outing out) throws Exception {
        try {
            return parse(get(url + "&models=best_match,icon_seamless,ecmwf_ifs025,"
                    + "gfs_seamless,meteofrance_seamless"), System.currentTimeMillis() / 1000, out);
        } catch (IOException e) { // nema mreze, ne vrijedi odmah ponavljati
            throw e;
        } catch (Exception e) {
            return parse(get(url.replace(",uv_index", "")), System.currentTimeMillis() / 1000, out);
        }
    }

    /** Uz vise modela kljucevi imaju nastavak, npr. precipitation_icon_seamless. */
    static Forecast parse(String json, long now) throws Exception { return parse(json, now, null); }

    static Forecast parse(String json, long now, Outing out) throws Exception {
        JSONObject o = new JSONObject(json), h = o.getJSONObject("hourly");
        JSONArray t = h.getJSONArray("time");
        int n = t.length();
        long[] time = new long[n];
        int[] prob = new int[n], code = new int[n], wet = new int[n], models = new int[n];
        double[] mm = new double[n], temp = new double[n], gust = new double[n], uv = new double[n];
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
                    g = h.optJSONArray("wind_gusts_10m" + m), u = h.optJSONArray("uv_index" + m);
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
                if (u != null) uv[i] = Math.max(uv[i], u.optDouble(i, 0));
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
            mm[kept] = mm[i] / models[i]; temp[kept] = temp[i]; gust[kept] = gust[i]; uv[kept] = uv[i];
            kept++;
        }
        Forecast f = Forecast.evaluate(new Forecast.Hours(Arrays.copyOf(time, kept), prob, mm, code, wet, temp, gust,
                uv, o.getLong("utc_offset_seconds")), now, out);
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

    private void notificationMenu() {
        if (!Reminder.allowed(this)) {
            if (!Reminder.enabled(this)) Reminder.set(this, true, Reminder.minutes(this));
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            return;
        }
        final LinearLayout body = openPanel(R.drawable.ic_bell, Text.K.NOTIFICATION, true, null);
        panelStatus.setVisibility(View.VISIBLE);
        panelBell = true;
        panelFill = new Runnable() {
            @Override public void run() { fillNotifications(body); }
        };
        panelFill.run();
        updateBell();
    }

    private void fillNotifications(LinearLayout body) {
        body.removeAllViews();
        final List<View> rest = new ArrayList<>(); // nema smisla dok su obavjestenja iskljucena
        toggle(body, R.drawable.ic_bell, tr(Text.K.NOTIFICATION), tr(Text.K.NOTIFY_INFO), Reminder.enabled(this),
                new Toggled() {
                    @Override public void set(boolean on) {
                        Reminder.set(MainActivity.this, on, Reminder.minutes(MainActivity.this));
                        updateBell();
                        for (View v : rest) usable(v, on);
                    }
                });
        int m = Reminder.minutes(this);
        rest.add(choice(body, R.drawable.ic_clock, Text.K.CHANGE_TIME, Text.K.TIME_INFO,
                String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60), new View.OnClickListener() {
                    @Override public void onClick(View v) { pickTime(); }
                }));
        rest.add(toggle(body, R.drawable.ic_help, tr(Text.K.MAYBE_TOO), tr(Text.K.MAYBE_INFO), Reminder.maybeToo(this),
                new Toggled() {
                    @Override public void set(boolean on) { Reminder.setMaybeToo(MainActivity.this, on); }
                }));
        rest.add(toggle(body, R.drawable.ic_bolt, tr(Text.K.SUDDEN), tr(Text.K.SUDDEN_INFO), Reminder.watching(this),
                new Toggled() {
                    @Override public void set(boolean on) { Reminder.setWatching(MainActivity.this, on); }
                }));
        rest.add(timed(body, R.drawable.ic_evening, Text.K.EVENING, Text.K.EVENING_INFO, Reminder.evening(this),
                Reminder.eveningAt(this), new Timed() {
                    @Override public void set(boolean on, int minutes) { Reminder.setEvening(MainActivity.this, on, minutes); }
                }));
        rest.add(timed(body, R.drawable.ic_char_yes, Text.K.FORGET, Text.K.FORGET_INFO, Reminder.forget(this),
                Reminder.forgetAt(this), new Timed() {
                    @Override public void set(boolean on, int minutes) { Reminder.setForget(MainActivity.this, on, minutes); }
                }));
        rest.add(toggle(body, ICONS[icons][Forecast.YES], tr(Text.K.FANCY), tr(Text.K.FANCY_INFO), Notices.fancy(this),
                new Toggled() {
                    @Override public void set(boolean on) { Reminder.setFancy(MainActivity.this, on); }
                }));
        int chosen = Reminder.here(this) ? 1 : 0;
        for (int i = 0; i < places.length(); i++) if (places.optJSONObject(i).optBoolean("notify", true)) chosen++;
        rest.add(choice(body, R.drawable.ic_place, Text.K.CHOOSE_PLACES, Text.K.PLACES_INFO,
                chosen + "/" + (places.length() + 1), new View.OnClickListener() {
                    @Override public void onClick(View v) { choosePlaces(); }
                }));
        View attempt = choice(body, R.drawable.ic_send, Text.K.TRY_NOW, Text.K.TRY_INFO, "", new View.OnClickListener() {
            @Override public void onClick(View v) { Reminder.test(MainActivity.this); }
        });
        attempt.setOnLongClickListener(new View.OnLongClickListener() { // redom svih sest vrsta, sa izmisljenim vremenom
            @Override public boolean onLongClick(View v) {
                Reminder.sample(MainActivity.this, sample);
                sample = (sample + 1) % 6;
                return true;
            }
        });
        rest.add(attempt);
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            rest.add(choice(body, R.drawable.ic_battery, Text.K.BACKGROUND, Text.K.BACKGROUND_INFO, "",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { allowBackground(); }
                    }));
        }
        for (View v : rest) usable(v, Reminder.enabled(this));
    }

    private int sample;

    private interface Timed { void set(boolean on, int minutes); }

    /** Prekidac sa svojim vremenom; dodir na vrijeme ga mijenja i ukljucuje. */
    private View timed(LinearLayout body, int image, Text.K name, Text.K info, final boolean on, final int minutes,
                       final Timed change) {
        final int[] now = {minutes};
        LinearLayout row = (LinearLayout) toggle(body, image, tr(name), tr(info), on, new Toggled() {
            @Override public void set(boolean checked) { change.set(checked, now[0]); }
        });
        TextView t = new TextView(this);
        t.setText(String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60));
        t.setTextSize(15);
        t.setTextColor(Color.WHITE);
        t.setTypeface(font(true));
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(40));
        t.setPadding(dp(10), 0, dp(10), 0);
        t.setBackground(touch(0x33FFFFFF, 14));
        t.setContentDescription(tr(Text.K.CHANGE_TIME) + " " + t.getText());
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                TimePickerDialog d = new TimePickerDialog(MainActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override public void onTimeSet(TimePicker p, int hour, int minute) {
                        change.set(true, hour * 60 + minute);
                        if (panelFill != null) panelFill.run();
                    }
                }, minutes / 60, minutes % 60, true);
                d.show();
                dress(d);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(dp(6));
        row.addView(t, 2, lp);
        return row;
    }

    private void choosePlaces() {
        LinearLayout body = openPanel(R.drawable.ic_place, Text.K.NOTIFY_FOR, true, new Runnable() {
            @Override public void run() { notificationMenu(); }
        });
        for (int i = -1; i < places.length(); i++) {
            final int index = i;
            boolean on = i < 0 ? Reminder.here(this) : places.optJSONObject(i).optBoolean("notify", true);
            Loaded l = known(i);
            toggle(body, l == null ? R.drawable.ic_place : icon(l.forecast, chosen(i, "icons")), placeName(i),
                    i < 0 && !placeName(i).equals(tr(Text.K.MY_LOCATION)) ? tr(Text.K.MY_LOCATION) : "", on, new Toggled() {
                        @Override public void set(boolean checked) {
                            if (index < 0) {
                                prefs.edit().putBoolean("notifyHere", checked).apply();
                            } else {
                                try {
                                    places.optJSONObject(index).put("notify", checked);
                                } catch (JSONException ignored) { }
                                savePlaces();
                            }
                            updateBell();
                        }
                    });
        }
    }

    // ---- Ispod prognoze: po satima i podijeli ----

    private LinearLayout more, besideMore;
    private TextView hoursPill;
    private ImageView sharePill;

    private LinearLayout pills(LinearLayout box) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        TextView t = new TextView(this);
        t.setText(tr(Text.K.HOURS));
        t.setTextSize(15);
        t.setTextColor(Color.WHITE);
        t.setTypeface(font(true));
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(44));
        t.setPadding(dp(16), 0, dp(12), 0);
        t.setCompoundDrawablePadding(dp(4));
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_arrow_up, 0);
        t.setBackground(touch(0x26FFFFFF, 22));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openHours(); }
        });
        row.addView(t);
        ImageView s = new ImageView(this);
        s.setImageResource(R.drawable.ic_share);
        s.setScaleType(ImageView.ScaleType.CENTER);
        s.setContentDescription(tr(Text.K.SHARE));
        s.setBackground(touch(0x26FFFFFF, 22));
        s.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { share(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMarginStart(dp(8));
        row.addView(s, lp);
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-1, -2);
        at.topMargin = dp(16);
        box.addView(row, at);
        row.setVisibility(View.GONE);
        return row;
    }

    private Loaded shown() {
        Loaded l = loaded.get(cacheKey(selected));
        return busy || loadedAt == 0 || l == null || l.forecast.hours == null ? null : l;
    }

    private boolean canRise, rising;
    private float riseX, riseY;

    /** Povlacenje nagore otvara dan po satima, kad se sadrzaj nema kuda pomjeriti. */
    private boolean rise(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            int[] at = new int[2];
            scroll.getLocationInWindow(at);
            riseX = e.getX();
            riseY = e.getY();
            rising = false;
            canRise = shown() != null && !scroll.canScrollVertically(1)
                    && riseY >= at[1] && riseY < at[1] + scroll.getHeight();
            return false;
        }
        if (!canRise) return false;
        float dx = Math.abs(e.getX() - riseX), up = riseY - e.getY();
        if (action == MotionEvent.ACTION_MOVE) {
            int slop = ViewConfiguration.get(this).getScaledTouchSlop();
            if (!rising && Math.max(dx, Math.abs(up)) > slop) {
                if (up < 1.2f * dx) {
                    canRise = false;
                    return false;
                }
                rising = true;
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            return rising;
        }
        canRise = false;
        if (!rising) return false;
        rising = false;
        if (action == MotionEvent.ACTION_UP && up > dp(56)) openHours();
        return true;
    }

    private void openHours() { openHours(false); }

    private void openHours(boolean next) {
        final Loaded l = shown();
        if (l == null) return;
        LinearLayout body = openPanel(R.drawable.ic_clock, Text.K.HOURS, true, null);
        panelStatus.setText(placeName(selected));
        panelStatus.setVisibility(View.VISIBLE);
        final LinearLayout tabs = new LinearLayout(this), day = new LinearLayout(this);
        day.setOrientation(LinearLayout.VERTICAL);
        final Forecast tomorrow = l.forecast.next(Reminder.outing(this));
        for (int i = 0; i < 2; i++) {
            final boolean second = i == 1;
            TextView t = new TextView(this);
            t.setText(tr(second ? Text.K.TOMORROW : Text.K.TODAY));
            t.setTextSize(16);
            t.setTextColor(Color.WHITE);
            t.setTypeface(font(true));
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(44));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (second) lp.setMarginStart(dp(8));
            tabs.addView(t, lp);
            usable(t, !second || tomorrow != null);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { fillDay(tabs, day, second ? tomorrow : l.forecast); }
            });
        }
        body.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
        body.addView(day, new LinearLayout.LayoutParams(-1, -2));
        fillDay(tabs, day, next && tomorrow != null ? tomorrow : l.forecast);
    }

    private void fillDay(LinearLayout tabs, LinearLayout day, Forecast f) {
        for (int i = 0; i < 2; i++) {
            boolean on = f.tomorrow == (i == 1);
            tabs.getChildAt(i).setBackground(touch(on ? 0x59FFFFFF : 0x1FFFFFFF, 16));
            tabs.getChildAt(i).setSelected(on);
        }
        day.removeAllViews();
        long now = System.currentTimeMillis() / 1000;
        int[] dry = f.dry(now);
        TextView best = text(day, 17, true, 16);
        best.setText(dry == null ? tr(Text.K.NEVER_DRY) : dry.length == 0 ? tr(Text.K.ALL_DRY)
                : tr(Text.K.BEST_TIME, String.format(Locale.ROOT, "%02d:00–%02d:00", dry[0], dry[1])));
        HourBars bars = new HourBars(this, f, now, font(false));
        bars.setContentDescription(best.getText() + ". " + f.brief(lang));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(160));
        lp.topMargin = dp(14);
        day.addView(bars, lp);
        TextView legend = text(day, 13, false, 6);
        SpannableStringBuilder s = new SpannableStringBuilder();
        dot(s, HourBars.SURE, tr(Text.K.YES));
        dot(s, HourBars.PERHAPS, tr(Text.K.MAYBE));
        if (f.out != null) dot(s, HourBars.OUT, tr(Text.K.OUT));
        legend.setText(s);
        legend.setTextColor(SOFT);
        LinearLayout row = panelRow(day, icon(f, icons), f.title(lang) + (f.longTitle() ? "" : " · " + f.weather(lang).split(" · ")[0]),
                f.subtitle(lang) + "\n" + f.details(lang));
        ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(14);
        if (dressing()) ((TextView) ((LinearLayout) row.getChildAt(1)).getChildAt(1)).append("\n" + tr(Text.K.DRESS) + ": " + Outfit.line(lang, f));
        ImageView more = new ImageView(this);
        more.setImageResource(R.drawable.ic_info);
        row.addView(more, new LinearLayout.LayoutParams(dp(20), dp(20)));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                explain(f, new Runnable() {
                    @Override public void run() { openHours(f.tomorrow); }
                });
            }
        });
        choice(day, R.drawable.ic_walk, Text.K.OUT, Text.K.OUT_INFO, "", new View.OnClickListener() {
            @Override public void onClick(View v) {
                chooseOuting(new Runnable() {
                    @Override public void run() { openHours(); }
                });
            }
        });
        if (font != 0) letters(day);
    }

    private static void dot(SpannableStringBuilder s, int color, String name) {
        if (s.length() > 0) s.append("    ");
        int at = s.length();
        s.append("● ").append(name);
        s.setSpan(new ForegroundColorSpan(color), at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    // ---- Koliko je jako i sta obuci: dodir na vrijeme ispod odgovora ----

    /** Vrijeme sa znakom da se moze dodirnuti i, ako je ukljuceno, preporukom sta obuci. */
    private CharSequence words(Forecast f, TextView target) {
        String s = f.details(lang);
        int first = s.indexOf('\n');
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(s.substring(0, first));
        b.append(" ").append(mark(R.drawable.ic_info, target)).append(s.substring(first));
        if (dressing()) b.append("\n").append(mark(R.drawable.ic_shirt, target)).append("  ").append(Outfit.line(lang, f));
        return b;
    }

    /** Ikonica u visini slova, na istoj liniji. */
    private CharSequence mark(int image, TextView target) {
        final Drawable d = getDrawable(image).mutate();
        final int size = Math.round(target.getTextSize());
        d.setBounds(0, 0, size, size);
        SpannableString s = new SpannableString("\u00A0");
        s.setSpan(new ImageSpan(d, ImageSpan.ALIGN_BASELINE) {
            @Override public void draw(Canvas c, CharSequence t, int start, int end, float x, int top, int y, int bottom, Paint p) {
                c.save();
                c.translate(x, y - size * 0.88f); // razmak izmedju redova je inace spusti
                d.draw(c);
                c.restore();
            }
        }, 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    private boolean dressing() { return prefs.getBoolean("dress", false); }

    private void explain(final Forecast f, Runnable closed) {
        final LinearLayout body = openPanel(icon(f, icons), Text.K.valueOf(f.state.name()), true, closed);
        String[] when = f.weather(lang).split(" · ");
        panelStatus.setText(tr(f.tomorrow ? Text.K.TOMORROW : Text.K.TODAY) + (when.length > 1 ? " · " + when[1] : ""));
        panelStatus.setVisibility(View.VISIBLE);
        if (f.peak() >= 0.05 && !f.snow) {
            panelRow(body, R.drawable.ic_drop, tr(Text.K.PEAK, Text.decimal(lang, Math.max(0.1, f.peak()))), tr(Text.K.LITRE));
        }
        if (f.answer != Forecast.NO && f.gust() >= 50) {
            panelRow(body, R.drawable.ic_wind, Math.round(f.gust()) + " " + tr(Text.K.GUSTS), tr(f.longTitle() ? Text.K.TOO_WINDY : Text.K.WIND));
        }
        scale(body, f, f.state);
        List<Forecast.State> same = java.util.Arrays.asList(Outfit.family(f.state));
        if (f.also != null && !same.contains(f.also)) scale(body, f, f.also);
        final LinearLayout clothes = new LinearLayout(this);
        clothes.setOrientation(LinearLayout.VERTICAL);
        View t = toggle(body, R.drawable.ic_shirt, tr(Text.K.DRESS), tr(Text.K.DRESS_INFO), dressing(), new Toggled() {
            @Override public void set(boolean on) {
                prefs.edit().putBoolean("dress", on).apply();
                fillClothes(clothes, f);
                redraw();
            }
        });
        ((LinearLayout.LayoutParams) t.getLayoutParams()).topMargin = dp(10);
        body.addView(clothes, new LinearLayout.LayoutParams(-1, -2));
        fillClothes(clothes, f);
        if (font != 0) letters(body);
    }

    /** Srodne pojave od najslabije do najjace; danasnja je istaknuta. */
    private void scale(LinearLayout body, Forecast f, Forecast.State now) {
        for (Forecast.State s : Outfit.family(now)) {
            boolean here = s == f.state || s == f.also;
            int power = Outfit.strength(s);
            LinearLayout row = panelRow(body, here ? R.drawable.ic_check : R.drawable.ic_dot, tr(Text.K.valueOf(s.name())), tr(Outfit.meaning(s)));
            if (here) row.setBackground(touch(0x52FFFFFF, 18));
            else row.setAlpha(0.72f);
            row.setSelected(here);
            if (power == 0) continue;
            LinearLayout bars = new LinearLayout(this);
            bars.setContentDescription(tr(Text.K.STRENGTH, power));
            for (int i = 0; i < 5; i++) {
                View b = new View(this);
                b.setBackground(rounded(i < power ? Color.WHITE : 0x33FFFFFF, 3));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(5), 1);
                if (i > 0) lp.setMarginStart(dp(4));
                bars.addView(b, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(8);
            lp.bottomMargin = dp(4);
            ((LinearLayout) row.getChildAt(1)).addView(bars, lp);
        }
    }

    private void fillClothes(LinearLayout list, Forecast f) {
        list.removeAllViews();
        if (!dressing()) return;
        for (Text.K k : Outfit.of(f)) panelRow(list, clothing(k), tr(k), k == Text.K.LAYERS ? tr(Text.K.TEMP, f.temperature(lang)) : "");
        if (font != 0) letters(list);
    }

    private static int clothing(Text.K k) {
        switch (k) {
            case SHIRT: return R.drawable.ic_shirt;
            case HOODIE: return R.drawable.ic_hoodie;
            case WINTER_JACKET: return R.drawable.ic_coat;
            case WARM_SET: return R.drawable.ic_hat;
            case LAYERS: return R.drawable.ic_layers;
            case RAINCOAT: case WATERPROOF: return R.drawable.ic_raincoat;
            case DRY_SHOES: case BOOTS: return R.drawable.ic_boot;
            case SUN_CARE: return R.drawable.ic_glasses;
            default: return R.drawable.ic_jacket;
        }
    }

    // ---- Kad sam vani ----

    private void chooseOuting(Runnable closed) {
        final Outing o = Reminder.outing(this);
        LinearLayout body = openPanel(R.drawable.ic_walk, Text.K.OUT, true, closed);
        final LinearLayout rest = new LinearLayout(this);
        rest.setOrientation(LinearLayout.VERTICAL);
        final List<TextView> all = new ArrayList<>();
        final View[] weekend = new View[1];
        final Runnable usable = new Runnable() {
            @Override public void run() {
                rest.setAlpha(o.on ? 1 : 0.45f);
                for (View v : all) v.setEnabled(o.on);
                weekend[0].setEnabled(o.on);
            }
        };
        toggle(body, R.drawable.ic_walk, tr(Text.K.OUT), tr(Text.K.OUT_INFO), o.on, new Toggled() {
            @Override public void set(boolean on) {
                o.on = on;
                usable.run();
                apply(o);
            }
        });
        body.addView(rest, new LinearLayout.LayoutParams(-1, -2));
        TextView pick = text(rest, 14, false, 8);
        pick.setText(tr(Text.K.OUT_PICK));
        pick.setTextColor(SOFT);
        for (int r = 0; r < 4; r++) {
            LinearLayout line = new LinearLayout(this);
            line.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44));
            lp.topMargin = dp(r == 0 ? 10 : 6);
            rest.addView(line, lp);
            for (int i = 0; i < 6; i++) {
                final int hour = r * 6 + i;
                final TextView t = new TextView(this);
                t.setText(String.format(Locale.ROOT, "%02d", hour));
                t.setContentDescription(String.format(Locale.ROOT, "%02d:00–%02d:00", hour, hour + 1));
                t.setTextSize(16);
                t.setTypeface(font(true));
                t.setGravity(Gravity.CENTER);
                chip(t, o.hours[hour]);
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, -1, 1);
                if (i > 0) cell.leftMargin = dp(6);
                line.addView(t, cell);
                all.add(t);
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        o.hours[hour] = !o.hours[hour];
                        chip(t, o.hours[hour]);
                        apply(o);
                    }
                });
            }
        }
        weekend[0] = toggle(rest, R.drawable.ic_star, tr(Text.K.WEEKENDS), tr(Text.K.WEEKENDS_INFO), o.weekends, new Toggled() {
            @Override public void set(boolean on) {
                o.weekends = on;
                apply(o);
            }
        });
        ((LinearLayout.LayoutParams) weekend[0].getLayoutParams()).topMargin = dp(12);
        usable.run();
        if (font != 0) letters(rest);
    }

    private void chip(TextView t, boolean on) {
        t.setBackground(touch(on ? HourBars.OUT : 0x1FFFFFFF, 14));
        t.setTextColor(on ? 0xFF1F2937 : Color.WHITE);
        t.setSelected(on);
    }

    /** Novi odgovori iz vec ucitanih podataka, bez interneta. */
    private void apply(Outing o) {
        Reminder.setOuting(this, o);
        Widget.forget(this);
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Loaded> e : loaded.entrySet()) {
            Loaded l = e.getValue();
            if (l.forecast.hours == null || !l.fresh()) continue;
            Loaded fresh = new Loaded(l.forecast.again(now / 1000, o), l.where, l.lat, l.lon, l.at);
            fresh.test = l.test;
            e.setValue(fresh);
            if (!l.test) Widget.know(this, l.lat, l.lon, fresh.forecast);
        }
        if (Widget.ids(this).length > 0) {
            Widget.drawAll(this);
            Widget.refreshLater(this);
        }
        redraw();
    }

    // ---- Jesam li pogodio ----

    private LinearLayout guess;
    private TextView guessText, guessReport;
    private ImageView guessYes, guessNo;

    private View buildGuess() {
        guess = new LinearLayout(this);
        guess.setGravity(Gravity.CENTER_VERTICAL);
        guess.setPadding(dp(16), dp(6), dp(8), dp(6));
        guess.setMinimumHeight(dp(56));
        guessText = text(guess, 14, false, 0);
        guessText.setGravity(edge());
        ((LinearLayout.LayoutParams) guessText.getLayoutParams()).width = 0;
        ((LinearLayout.LayoutParams) guessText.getLayoutParams()).weight = 1;
        guessYes = guessButton(R.drawable.ic_yes, Text.K.RIGHT, true);
        guessNo = guessButton(R.drawable.ic_no, Text.K.WRONG, false);
        guessReport = new TextView(this);
        guessReport.setText(tr(Text.K.REPORT));
        guessReport.setTextSize(14);
        guessReport.setTextColor(Color.WHITE);
        guessReport.setTypeface(font(true));
        guessReport.setGravity(Gravity.CENTER);
        guessReport.setPadding(dp(12), 0, dp(12), 0);
        guessReport.setMaxWidth(dp(150));
        guessReport.setBackground(touch(0x33FFFFFF, 20));
        guessReport.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { report("guess", ""); }
        });
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(-2, dp(44));
        r.setMarginStart(dp(8));
        guess.addView(guessReport, r);
        guess.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.leftMargin = dp(64); // pored dugmeta s tri crte i otvorenih postavki
        lp.rightMargin = dp(8);
        guess.setLayoutParams(lp);
        return guess;
    }

    private ImageView guessButton(int image, Text.K name, final boolean right) {
        ImageView v = new ImageView(this);
        v.setImageResource(image);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(tr(name));
        v.setBackground(touch(0x33FFFFFF, 22));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMarginStart(dp(6));
        guess.addView(v, lp);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View b) {
                Loaded l = loaded.get(cacheKey(selected));
                if (l == null) return;
                Reminder.vote(MainActivity.this, l.lat, l.lon, right);
                int[] g = Reminder.guesses(MainActivity.this, l.lat, l.lon);
                guessText.setText(tr(Text.K.ACCURACY, g[0], g[1]));
                guessYes.setVisibility(View.GONE);
                guessNo.setVisibility(View.GONE);
                guessReport.setVisibility(right ? View.GONE : View.VISIBLE);
            }
        });
        return v;
    }

    /** Uvece pita da li je jutrosnji odgovor bio tacan. */
    private void ask(Loaded l) {
        int said = Reminder.toGuess(this, l.lat, l.lon);
        guess.setVisibility(said < 0 ? View.GONE : View.VISIBLE);
        if (said < 0) return;
        guessText.setText(tr(Text.K.GUESS, tr(said == Forecast.YES ? Text.K.YES : said == Forecast.MAYBE ? Text.K.MAYBE : Text.K.NO)));
        guessYes.setVisibility(View.VISIBLE);
        guessNo.setVisibility(View.VISIBLE);
        guessReport.setVisibility(View.GONE);
    }

    // ---- Prijava problema ----

    private void report(final String kind, String written) {
        LinearLayout body = openPanel(R.drawable.ic_report, Text.K.REPORT, false, null);
        panel.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        final EditText e = new EditText(this);
        e.setHint(tr(Text.K.REPORT_HINT));
        e.setText(written);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0xB3FFFFFF);
        e.setTextSize(16);
        e.setTypeface(font(false));
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setMinLines(4);
        e.setMaxLines(8);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(touch(0x1FFFFFFF, 18));
        body.addView(e, new LinearLayout.LayoutParams(-1, -2));
        final Loaded l = shown();
        final boolean[] place = {false};
        final TextView with = new TextView(this);
        with.setTextSize(13);
        with.setTextColor(SOFT);
        with.setTypeface(font(false));
        with.setGravity(edge());
        with.setPadding(dp(8), dp(10), dp(8), dp(10));
        with.setText(tr(Text.K.SENT_WITH, reportData(null)));
        if (l != null) {
            View row = toggle(body, R.drawable.ic_place, tr(Text.K.WITH_PLACE), "", false, new Toggled() {
                @Override public void set(boolean on) {
                    place[0] = on;
                    with.setText(tr(Text.K.SENT_WITH, reportData(on ? l : null)));
                }
            });
            ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(10);
        }
        body.addView(with);
        final TextView send = text(body, 16, true, 4);
        send.setText(tr(Text.K.SEND));
        send.setMinHeight(dp(48));
        send.setBackground(touch(0x33FFFFFF, 24));
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String message = e.getText().toString().trim(), data = reportData(place[0] ? l : null);
                if (message.isEmpty()) {
                    e.requestFocus();
                    return;
                }
                if (!Report.direct()) {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "UmmBrella: " + tr(Text.K.REPORT))
                            .putExtra(Intent.EXTRA_TEXT, message + "\n\n" + data), tr(Text.K.SEND)));
                    return;
                }
                send.setText(tr(Text.K.SENDING));
                send.setEnabled(false);
                new Thread(new Runnable() {
                    @Override public void run() {
                        final boolean ok = Report.send(kind, message, data);
                        ui.post(new Runnable() {
                            @Override public void run() {
                                if (isFinishing()) return;
                                send.setText(tr(ok ? Text.K.SENT : Text.K.SEND_FAILED));
                                send.setEnabled(!ok); // neuspjelo se moze ponoviti, a tekst ostaje
                                if (ok) e.setText("");
                            }
                        });
                    }
                }).start();
            }
        });
        if (font != 0) letters(body);
    }

    /** Tacno ovo ide uz poruku, i korisnik to vidi prije slanja. */
    private String reportData(Loaded l) {
        String s = "UmmBrella " + Updater.installed(this) + ", Android " + Build.VERSION.RELEASE + ", "
                + Build.MANUFACTURER + " " + Build.MODEL + ", " + lang;
        if (l == null) return s;
        return s + ", " + placeName(selected) + String.format(Locale.ROOT, " (%.2f, %.2f), ", l.lat, l.lon)
                + l.forecast.title("en") + " " + l.forecast.save() + (l.test ? " TEST" : "");
    }

    // ---- Podijeli ----

    private void share() {
        if (shown() == null) return;
        if (lang.equals(Text.DEFAULT)) {
            share(lang);
            return;
        }
        LinearLayout body = openPanel(R.drawable.ic_share, Text.K.SHARE, false, null);
        for (final String code : new String[]{lang, Text.DEFAULT}) {
            int i = Text.index(code);
            flagRow(body, i, Text.NAMES[i], "", false).setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (panel != null) panel.dismiss();
                    share(code);
                }
            });
        }
        if (font != 0) letters(body);
    }

    private void share(String lang) {
        Loaded l = shown();
        if (l == null) return;
        try {
            java.io.File f = Shared.file(this);
            f.getParentFile().mkdirs();
            try (java.io.OutputStream out = new java.io.FileOutputStream(f)) {
                picture(l, lang).compress(Bitmap.CompressFormat.PNG, 100, out);
            }
        } catch (IOException e) {
            return; // nema mjesta na telefonu
        }
        Intent send = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, Shared.PICTURE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("", Shared.PICTURE)); // uz ovo dozvola prolazi i kroz izbor aplikacije
        startActivity(Intent.createChooser(send, tr(Text.K.SHARE)));
    }

    private Bitmap picture(Loaded l, String lang) {
        int w = 1080, h = 1350;
        Forecast f = l.forecast;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        GradientDrawable g = gradient(theme, f.answer);
        g.setBounds(0, 0, w, h);
        g.draw(c);
        Scene s = new Scene(sceneStyle, 0.3f);
        s.lights = scene.lights;
        int[] colors = Palette.COLORS[theme][f.answer];
        s.colors(colors[0], colors[1]);
        s.weather(f);
        s.setBounds(0, 0, w, h);
        s.draw(c);
        ImageView holder = new ImageView(this);
        still(holder, f, icons);
        Drawable d = holder.getDrawable();
        d.setBounds(w / 2 - 190, 190, w / 2 + 190, 570);
        d.draw(c);
        float y = 80;
        y = write(c, selected < 0 && l.where.isEmpty() ? Text.get(lang, Text.K.MY_LOCATION) : placeName(selected), 50, true, y, 1);
        y = write(c, f.title(lang), f.longTitle() ? 100 : 150, true, 590, 1);
        y = write(c, f.subtitle(lang), 52, false, y + 4, 2);
        write(c, f.weather(lang), 40, false, y + 14, 1);
        write(c, "UmmBrella", 34, true, h - 80, 1);
        return b;
    }

    private float write(Canvas c, String s, float size, boolean bold, float y, int lines) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(font(bold));
        p.setColor(Color.WHITE);
        p.setShadowLayer(12, 0, 2, 0x99000000);
        p.setTextSize(size);
        int wide = 960;
        if (lines == 1) while (p.measureText(s) > wide && p.getTextSize() > 20) p.setTextSize(p.getTextSize() * 0.94f);
        StaticLayout t = StaticLayout.Builder.obtain(s, 0, s.length(), p, wide).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build();
        c.save();
        c.translate(60, y);
        t.draw(c);
        c.restore();
        return y + t.getHeight();
    }

    // ---- Sta je novo ----

    /** Raste kad verzija donese nesto sto vrijedi pokazati. */
    private static final int NEWS = 35;

    /** Jednom poslije azuriranja; nova instalacija nema sta da poredi. */
    private void news() {
        if (prefs.getInt("news", 0) >= NEWS || occupied() || todo != null) return;
        int seen = prefs.getInt("news", 0);
        boolean updated = false;
        try {
            PackageInfo p = getPackageManager().getPackageInfo(getPackageName(), 0);
            updated = p.lastUpdateTime > p.firstInstallTime;
        } catch (PackageManager.NameNotFoundException ignored) { }
        if (updated) showNews(seen);
        else prefs.edit().putInt("news", NEWS).apply();
    }

    /** seen je zadnja verzija ciji je spisak korisnik vidio. */
    private void showNews(int seen) {
        LinearLayout body = openPanel(R.drawable.ic_star, Text.K.WHATS_NEW, true, null);
        prefs.edit().putInt("news", NEWS).apply();
        panelStatus.setText(tr(Text.K.VERSION, Updater.installed(this)));
        panelStatus.setVisibility(View.VISIBLE);
        Runnable explain = new Runnable() {
            @Override public void run() {
                Loaded l = shown();
                if (l != null) explain(l.forecast, null);
            }
        };
        final Runnable[] open = {explain, explain,
                new Runnable() { @Override public void run() { notificationMenu(); } },
                null,
                new Runnable() { @Override public void run() { chooseTheme(); } },
                new Runnable() { @Override public void run() { chooseTheme(2); } },
                new Runnable() { @Override public void run() { chooseLanguage(); } },
                new Runnable() { @Override public void run() { chooseOuting(null); } },
                new Runnable() { @Override public void run() { openHours(); } },
                null,
                new Runnable() { @Override public void run() { notificationMenu(); } },
                new Runnable() { @Override public void run() { notificationMenu(); } },
                new Runnable() { @Override public void run() { chooseTheme(2); } },
                new Runnable() { @Override public void run() { report("bug", ""); } }};
        int[] images = {R.drawable.ic_info, R.drawable.ic_shirt, R.drawable.ic_bell, ICONS[icons][Forecast.YES], R.drawable.ic_theme, R.drawable.ic_settings, R.drawable.ic_language, R.drawable.ic_walk, R.drawable.ic_clock, GALE[icons], R.drawable.ic_evening,
                R.drawable.ic_char_yes, R.drawable.ic_star, R.drawable.ic_report};
        String dot = " · ";
        String[][] words = {{tr(Text.K.HOW_STRONG), tr(Text.K.HOW_STRONG_INFO)}, {tr(Text.K.DRESS), tr(Text.K.DRESS_INFO)},
                {tr(Text.K.FANCY), tr(Text.K.FANCY_INFO)},
                {tr(Text.K.FACTS), tr(Text.K.FACTS_INFO)},
                {tr(Text.K.THEME), tr(Text.K.SCENES) + dot + tr(Text.K.ICONS) + dot + tr(Text.K.FINE_TUNE)},
                {tr(Text.K.GLASS), tr(Text.K.PLACE_NAME) + dot + tr(Text.K.SETTINGS) + dot + tr(Text.K.SOURCE_NAME)},
                {tr(Text.K.LANGUAGE), tr(Text.K.PHONE_LANGUAGE)},
                {tr(Text.K.OUT), tr(Text.K.OUT_INFO)},
                {tr(Text.K.HOURS), tr(Text.K.TODAY) + " · " + tr(Text.K.TOMORROW)},
                {tr(Text.K.RAINCOAT), tr(Text.K.TOO_WINDY)},
                {tr(Text.K.EVENING), tr(Text.K.EVENING_INFO)}, {tr(Text.K.FORGET), tr(Text.K.FORGET_INFO)},
                {tr(Text.K.FESTIVE), tr(Text.K.FESTIVE_INFO)}, {tr(Text.K.REPORT), tr(Text.K.REPORT_INFO)}};
        for (int i = 0; i < (seen < 30 ? words.length : seen < 32 ? 7 : seen < 33 ? 3 : 2); i++) { // iz 3.5, 3.3, pa cetiri novija od 3.0
            final Runnable r = open[i];
            LinearLayout row = panelRow(body, images[i], words[i][0], words[i][1]);
            if (r == null || ((i < 2 || i == 8) && shown() == null)) continue;
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (panel != null) panel.dismiss();
                    r.run();
                }
            });
        }
        if (font != 0) letters(body);
    }

    // ---- Prozori u bojama teme ----

    private Dialog panel;
    private TextView panelStatus;
    /** Ispod naslova pise stanje obavjestenja. */
    private boolean panelBell;
    /** Ponovo ispuni otvoreni prozor, npr. poslije promjene vremena ili povratka iz postavki. */
    private Runnable panelFill;

    private interface Toggled { void set(boolean on); }

    /** Zajednicko staklo za sve sto stoji iznad pozadine. */
    private Glass.Source behind;

    /** Mala povrsina: okvir mjesta, postavke i izvor. */
    private Drawable glass(int radius) { return new Glass(behind, dp(radius), dp(100) / 100f, 0x33FFFFFF, 0x14FFFFFF); }

    /** Svaki od tri dijela moze i bez okvira; mjesto i velicina ostaju isti. */
    private void frames() {
        boolean place = prefs.getBoolean("glassPlace", true), tools = prefs.getBoolean("glassTools", true),
                from = prefs.getBoolean("glassSource", true);
        current.setBackground(place ? glass(24) : null);
        corner.setBackground(tools ? glass(24) : null);
        source.setBackground(from ? glass(14) : null);
        corner.bare(!tools);
        current.setShadowLayer(place ? 0 : dp(5), 0, place ? 0 : dp(1), 0x99000000);
        source.setShadowLayer(from ? 0 : dp(3), 0, 0, 0xE6000000);
    }

    private void frameSwitch(LinearLayout body, int image, Text.K name, final String pref) {
        toggle(body, image, tr(name), "", prefs.getBoolean(pref, true), new Toggled() {
            @Override public void set(boolean on) {
                prefs.edit().putBoolean(pref, on).apply();
                frames();
            }
        });
    }

    /** Prozor: isto staklo, obojeno tamnijom bojom teme da se tekst dobro cita. */
    private Drawable card() {
        int[] c = Palette.COLORS[theme][shownMood];
        return new Glass(behind, dp(28), dp(100) / 100f, deep(c[0]), deep(c[1]));
    }

    private static int deep(int color) { return Scene.mix(color, Color.BLACK, 0.22f) & 0xFFFFFF | 0xB8000000; }

    /** Pritisnuto staklo se blago ugne i odskoci. */
    private void springy(View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1).scaleY(1).setDuration(320).setInterpolator(new OvershootInterpolator(3)).start();
                }
                return false; // klik ide dalje
            }
        });
    }

    void dress(Dialog d) {
        d.getWindow().setBackgroundDrawable(new InsetDrawable(card(), dp(16)));
        if (font != 0) letters(d.getWindow().getDecorView());
        if (!(d instanceof AlertDialog)) return;
        if (font != 0 && ((AlertDialog) d).getListView() != null) { // redovi spiska nastaju kasnije
            ((AlertDialog) d).getListView().setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override public void onChildViewAdded(View list, View row) { letters(row); }
                @Override public void onChildViewRemoved(View list, View row) { }
            });
        }
        for (int which : new int[]{DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE}) {
            Button b = ((AlertDialog) d).getButton(which);
            if (b == null) continue;
            b.setTextColor(Color.WHITE);
            if (font != 0) b.setTypeface(font(true));
        }
    }

    /** Vraca prazan spisak u koji se dodaju redovi. */
    private LinearLayout openPanel(int image, Text.K name, boolean done, final Runnable closed) {
        if (panel != null) panel.dismiss();
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        all.setPadding(dp(14), dp(18), dp(14), dp(14));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), 0, dp(8), dp(14));
        ImageView v = new ImageView(this);
        v.setImageResource(image);
        head.addView(v, new LinearLayout.LayoutParams(dp(28), dp(28)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = lp.rightMargin = dp(14);
        head.addView(words, lp);
        TextView t = text(words, 22, true, 0);
        t.setText(tr(name));
        t.setGravity(edge());
        panelStatus = text(words, 14, false, 2);
        panelStatus.setTextColor(SOFT);
        panelStatus.setGravity(edge());
        panelStatus.setVisibility(View.GONE);
        all.addView(head);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.setVerticalScrollBarEnabled(false);
        s.addView(body);
        all.addView(s, new LinearLayout.LayoutParams(-1, -2, 1)); // skrati se ako nema mjesta
        if (done) {
            TextView b = text(all, 16, true, 6);
            b.setText(tr(Text.K.DONE));
            b.setMinHeight(dp(48));
            b.setBackground(touch(0x33FFFFFF, 24));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); }
            });
        }
        d.setContentView(all);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface i) {
                if (panel == d) {
                    panel = null;
                    panelFill = null;
                    panelStatus = null;
                }
                if (closed != null) closed.run();
            }
        });
        panel = d;
        panelFill = null;
        panelBell = false;
        d.show();
        dress(d);
        d.getWindow().setLayout(Math.min(getResources().getDisplayMetrics().widthPixels, dp(460)), -2);
        return body;
    }

    private static final int SOFT = 0xFFE2E8F0;

    private RippleDrawable touch(int color, int radius) {
        GradientDrawable shape = rounded(color, radius);
        shape.setStroke(dp(1), 0x24FFFFFF); // isti svijetli rub kao na staklu
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), shape, rounded(Color.WHITE, radius));
    }

    /** Red u prozoru: ikonica, naziv i kratak opis. */
    private LinearLayout panelRow(LinearLayout body, int image, String name, String info) {
        boolean weather = isWeather(image);
        LinearLayout row = row(body, image, weather ? 36 : 22, name, info, false);
        if (!weather) row.getChildAt(0).setBackground(rounded(0x26FFFFFF, 20));
        row.setMinimumHeight(dp(64));
        row.setBackground(touch(0x1FFFFFFF, 18));
        ((LinearLayout.LayoutParams) row.getLayoutParams()).bottomMargin = dp(8);
        return row;
    }

    private static boolean isWeather(int image) {
        for (int i : GALE) if (i == image) return true;
        for (int[] style : WEATHER) for (int i : style) if (i == image) return true;
        for (int[] style : ICONS) for (int i : style) if (i == image) return true;
        return false;
    }

    private View choice(LinearLayout body, int image, Text.K name, Text.K info, String value, View.OnClickListener click) {
        LinearLayout row = panelRow(body, image, tr(name), tr(info));
        if (!value.isEmpty()) {
            TextView t = new TextView(this);
            t.setText(value);
            t.setTextSize(16);
            t.setTextColor(Color.WHITE);
            t.setTypeface(font(true));
            t.setPadding(dp(12), dp(6), dp(12), dp(6));
            t.setBackground(rounded(0x33FFFFFF, 14));
            row.addView(t);
        }
        row.setOnClickListener(click);
        return row;
    }

    private View toggle(LinearLayout body, int image, String name, String info, boolean on, final Toggled change) {
        LinearLayout row = panelRow(body, image, name, info);
        final Switch s = new Switch(this);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{Color.WHITE, 0xFFCBD5E1}));
        s.setTrackTintList(new ColorStateList(states, new int[]{0xFF38BDF8, 0x80FFFFFF}));
        s.setTrackTintMode(PorterDuff.Mode.SRC_IN);
        s.setChecked(on);
        s.setClickable(false); // dodir hvata cijeli red
        s.setFocusable(false);
        row.addView(s);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                s.toggle();
                change.set(s.isChecked());
            }
        });
        return row;
    }

    private static void usable(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1 : 0.45f);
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
        TimePickerDialog d = new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(TimePicker v, int hour, int minute) {
                Reminder.set(MainActivity.this, true, hour * 60 + minute);
                updateBell();
                if (panelFill != null) panelFill.run();
            }
        }, m / 60, m % 60, true);
        d.show();
        dress(d);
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
        move = QUICK;
        moveFrom = index < selected ? -1 : 1;
        selected = index;
        applyLook();
        askedPermission = false;
        savePlaces();
        drawHeader();
        start();
    }

    private void refresh() {
        if (busy) return;
        move = FULL;
        start(true);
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
                if (sliding == null) { // dolazak ne smije vuci na svoju stranu
                    stopMotion();
                    Loaded l = shown();
                    if (l != null) still(icon, l.forecast, icons); // da izraz ne ostane na pola
                }
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
            }
            pulled = Math.max(0, Math.min(1.3f, dy / dp(150))); // 1 je dovoljno za osvjezavanje
            content.setTranslationY(pulled * dp(60));
            pullIcon.setAlpha(Math.min(1, pulled) * (pulled >= 1 ? 1 : 0.6f));
            pullIcon.setRotation(pulled * 270);
            if (sliding == null && ValueAnimator.areAnimatorsEnabled()) icon.setRotation(pulled * 360); // krug = osvjezi
            return true;
        }
        if (!pulling) return false;
        // Podignut prst; drugi prst ili prekid samo vracaju sadrzaj.
        canPull = pulling = false;
        content.animate().translationY(0).setDuration(200);
        pullIcon.animate().alpha(0).setDuration(200);
        if (action == MotionEvent.ACTION_UP && pulled >= 1) {
            Loaded l = shown();
            float from = icon.getRotation();
            refresh();
            if (busy && l != null && sliding == null && ValueAnimator.areAnimatorsEnabled()) {
                still(icon, l.forecast, icons); // lik ostaje umjesto znaka za ucitavanje
                spin(from, from + 360, 800, true);
            }
        } else if (sliding == null) {
            spin(icon.getRotation(), 0, 300, false);
        }
        return true;
    }

    /** Okrece lika; prekida se cim stigne prognoza ili krene druga animacija. */
    private void spin(float from, float to, long ms, boolean endless) {
        stopMotion();
        final ValueAnimator a = ValueAnimator.ofFloat(from, to).setDuration(ms);
        if (endless) {
            a.setInterpolator(new LinearInterpolator());
            a.setRepeatCount(ValueAnimator.INFINITE);
        }
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { icon.setRotation((Float) v.getAnimatedValue()); }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator v) {
                if (motion == a) stopMotion();
            }
        });
        motion = a;
        a.start();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (pull(e)) return true;
        if (slideTouch(e) || rise(e)) return true;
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
        dress(new AlertDialog.Builder(this)
                .setTitle(tr(Text.K.REMOVE_Q, places.optJSONObject(index).optString("name")))
                .setPositiveButton(tr(Text.K.REMOVE), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        places.remove(index);
                        if (index == selected) {
                            select(-1);
                        } else {
                            if (index < selected) selected--;
                            savePlaces();
                            drawHeader();
                        }
                    }
                })
                .setNegativeButton(tr(Text.K.CANCEL), null).show());
    }

    /** Ime izabranog mjesta i tackice za povlacenje; ako je spisak otvoren, osvjezi i njega. */
    private void drawHeader() {
        updateBell();
        String name = placeName(selected);
        current.setText(selected < 0 ? withIcon(R.drawable.ic_place, name, current) : name);
        arrow(menu != null);
        dots.removeAllViews();
        int n = places.length();
        dots.setVisibility(n == 0 || n > 14 ? View.INVISIBLE : View.VISIBLE);
        for (int i = -1; i < n; i++) {
            View dot = new View(this);
            dot.setBackground(rounded(i == selected ? Color.WHITE : 0x66FFFFFF, 3));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(i == selected ? 16 : 6), dp(6));
            lp.leftMargin = lp.rightMargin = dp(3);
            dots.addView(dot, lp);
        }
        if (menu != null && !dragging) fillMenu();
    }

    private void arrow(boolean open) {
        current.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0,
                open ? R.drawable.ic_arrow_up : R.drawable.ic_arrow_down, 0);
    }

    private String placeName(int index) {
        if (index >= 0) return places.optJSONObject(index).optString("name");
        Loaded l = known(index);
        return l == null || l.where.isEmpty() ? tr(Text.K.MY_LOCATION) : l.where;
    }

    /** Za trenutnu lokaciju, dok se ne odredi, vazi zadnja poznata. */
    private Loaded known(int index) {
        Loaded l = loaded.get(cacheKey(index));
        return l == null && index < 0 ? loaded.get(LAST) : l;
    }

    // ---- Spisak mjesta ----

    private void openMenu() {
        if (menu != null) return;
        menuRows = new LinearLayout(this);
        menuRows.setOrientation(LinearLayout.VERTICAL);
        menuRows.setPadding(dp(8), dp(8), dp(8), dp(8));
        fillMenu();
        ScrollView list = new ScrollView(this);
        list.addView(menuRows);
        list.setBackground(card());
        list.setClipToOutline(true);
        int width = Math.min(root.getWidth() - dp(32), dp(420));
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        menu = new PopupWindow(list, width, -2, true);
        menu.setHeight(Math.min(list.getMeasuredHeight(), menu.getMaxAvailableHeight(current) - dp(24)));
        menu.setElevation(dp(12));
        menu.setOutsideTouchable(true);
        menu.setOnDismissListener(new PopupWindow.OnDismissListener() {
            @Override public void onDismiss() {
                menu = null;
                menuRows = null;
                dragging = false;
                root.setForeground(null);
                arrow(false);
            }
        });
        root.setForeground(new ColorDrawable(0x73000000)); // ostatak ekrana potamni
        arrow(true);
        menu.showAsDropDown(current, (current.getWidth() - width) / 2, dp(8), Gravity.LEFT);
        if (!busy && prefetched != request) prefetch(request);
    }

    private void fillMenu() {
        menuRows.removeAllViews();
        for (int i = -1; i < places.length(); i++) {
            final int index = i;
            Loaded l = known(i);
            Forecast f = l == null ? null : l.forecast;
            LinearLayout row = row(menuRows, f == null ? R.drawable.ic_place : icon(f, chosen(i, "icons")), f == null ? 24 : 40, placeName(i),
                    i < 0 ? (placeName(i).equals(tr(Text.K.MY_LOCATION)) ? "" : tr(Text.K.MY_LOCATION))
                            : f == null ? "" : f.weather(lang), i < 0);
            if (i == selected) row.setBackground(rounded(0x33FFFFFF, 16));
            row.setSelected(i == selected);
            if (f != null && !f.blizzard()) {
                TextView answer = new TextView(this);
                answer.setText(f.answerText(lang));
                answer.setTextSize(13);
                answer.setTextColor(Color.WHITE);
                answer.setTypeface(font(true));
                answer.setPadding(dp(11), dp(5), dp(11), dp(5));
                GradientDrawable badge = rounded(Palette.COLORS[theme][f.answer][1], 13);
                badge.setStroke(dp(1), 0x66FFFFFF);
                answer.setBackground(badge);
                row.addView(answer);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    menu.dismiss();
                    if (index != selected) select(index);
                }
            });
            if (i >= 0) {
                row.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        menu.dismiss();
                        askRemove(index);
                        return true;
                    }
                });
                if (places.length() > 1) {
                    ImageView handle = new ImageView(this);
                    handle.setImageResource(R.drawable.ic_drag);
                    handle.setImageAlpha(170);
                    handle.setPadding(dp(8), dp(8), dp(8), dp(8));
                    handle.setContentDescription(tr(Text.K.DRAG));
                    handle.setOnTouchListener(new RowDrag(row, index));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(40));
                    lp.setMarginStart(dp(4));
                    lp.setMarginEnd(-dp(8));
                    row.addView(handle, lp);
                }
            }
        }
        View line = new View(this);
        line.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        lp.topMargin = lp.bottomMargin = dp(6);
        menuRows.addView(line, lp);
        row(menuRows, R.drawable.ic_add, 24, tr(Text.K.ADD_PLACE), "", false)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        menu.dismiss();
                        chooseCity();
                    }
                });
    }

    // ---- Redoslijed mjesta ----

    private boolean dragging;

    /** Red ide za prstom, ostali mu prave mjesto; redoslijed se pamti kad se pusti. */
    private final class RowDrag implements View.OnTouchListener {
        private final View row;
        private final int from;
        private int to, startScroll;
        private float startY, y;
        private boolean active;
        private LinearLayout rows;
        private ScrollView list;

        RowDrag(View row, int from) {
            this.row = row;
            this.from = from;
        }

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (dragging || menuRows == null) return false;
                    dragging = active = true;
                    rows = menuRows;
                    list = (ScrollView) rows.getParent();
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    startY = y = e.getRawY();
                    startScroll = list.getScrollY();
                    to = from;
                    GradientDrawable lifted = rounded(Palette.COLORS[theme][shownMood][1], 16);
                    lifted.setStroke(dp(1), 0x99FFFFFF);
                    row.setBackground(lifted);
                    row.setElevation(dp(8));
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    row.postOnAnimation(scroller);
                    break;
                case MotionEvent.ACTION_MOVE:
                    y = e.getRawY();
                    follow();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!active) break;
                    active = false;
                    if (!dragging) break; // spisak je u medjuvremenu zatvoren
                    dragging = false;
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && to != from) movePlace(from, to);
                    drawHeader();
                    break;
                default:
            }
            return true;
        }

        /** Dug spisak klizi kad se red dovuce do ivice. */
        private final Runnable scroller = new Runnable() {
            @Override public void run() {
                if (!active || !dragging) return;
                int[] at = new int[2];
                list.getLocationOnScreen(at);
                int edge = dp(48), step = y < at[1] + edge ? -dp(5) : y > at[1] + list.getHeight() - edge ? dp(5) : 0;
                if (step != 0) {
                    int before = list.getScrollY();
                    list.scrollBy(0, step);
                    if (list.getScrollY() != before) follow();
                }
                row.postOnAnimation(this);
            }
        };

        private void follow() {
            if (!active || !dragging) return;
            // Prvi red je trenutna lokacija i ona ostaje na vrhu.
            View first = rows.getChildAt(1), last = rows.getChildAt(places.length());
            float dy = y - startY + list.getScrollY() - startScroll;
            dy = Math.max(first.getTop() - row.getTop(), Math.min(last.getBottom() - row.getBottom(), dy));
            row.setTranslationY(dy);
            int target = from;
            for (int i = 0; i < places.length(); i++) {
                View other = rows.getChildAt(i + 1);
                float middle = (other.getTop() + other.getBottom()) / 2f;
                if (i < from && i < target && row.getTop() + dy < middle) target = i;
                if (i > from && row.getBottom() + dy > middle) target = i;
            }
            if (target == to) return;
            to = target;
            for (int i = 0; i < places.length(); i++) {
                if (i == from) continue;
                int shift = i >= to && i < from ? row.getHeight() : i <= to && i > from ? -row.getHeight() : 0;
                rows.getChildAt(i + 1).animate().translationY(shift).setDuration(140);
            }
        }
    }

    private void movePlace(int from, int to) {
        List<Object> all = new ArrayList<>();
        for (int i = 0; i < places.length(); i++) all.add(places.opt(i));
        all.add(to, all.remove(from));
        places = new JSONArray(all);
        // Izabrano mjesto ostaje izabrano i na novom polozaju.
        if (selected == from) selected = to;
        else if (from < selected && selected <= to) selected--;
        else if (to <= selected && selected < from) selected++;
        savePlaces();
    }

    private LinearLayout row(LinearLayout list, int image, int size, String name, String under, boolean pin) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(12), dp(8), dp(12), dp(8));
        ImageView v = new ImageView(this);
        v.setImageResource(image);
        int side = dp(40 - size) / 2;
        v.setPadding(side, side, side, side);
        row.addView(v, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = lp.rightMargin = dp(12);
        row.addView(words, lp);
        TextView t = text(words, 17, true, 0);
        t.setText(name);
        t.setGravity(edge());
        if (!under.isEmpty()) {
            TextView u = text(words, 13, false, 2);
            u.setText(pin ? withIcon(R.drawable.ic_place, under, u) : under);
            u.setTextColor(SOFT);
            u.setGravity(edge());
        }
        list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    /** Ivica od koje pocinje red; START bi arapski i latinicu poravnao razlicito. */
    private int edge() {
        return root.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? Gravity.RIGHT : Gravity.LEFT;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    // ---- Dodavanje grada ----

    private void chooseCity() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setHint(tr(Text.K.EXAMPLE));
        FrameLayout field = new FrameLayout(this);
        field.setPadding(dp(20), dp(8), dp(20), 0);
        field.addView(input);
        dress(new AlertDialog.Builder(this).setTitle(tr(Text.K.ADD_PLACE)).setView(field)
                .setMessage(tr(Text.K.REMOVE_HINT))
                .setPositiveButton(tr(Text.K.SEARCH), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String q = input.getText().toString().trim();
                        if (q.length() > 1) searchCity(q);
                    }
                })
                .setNegativeButton(tr(Text.K.CANCEL), null).show());
    }

    private void searchCity(final String q) {
        final int id = ++request;
        stopLocation();
        busy = true;
        notice(R.drawable.ic_search, "…", tr(Text.K.SEARCHING, q), "");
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
                            notice(R.drawable.ic_offline, tr(Text.K.UNKNOWN), errorText(e), "");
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
            notice(R.drawable.ic_not_found, tr(Text.K.NOT_FOUND), tr(Text.K.NOT_FOUND_LONG), "");
            return;
        }
        notice(R.drawable.ic_place, tr(Text.K.WHERE), tr(Text.K.PICK_TO_SEE), "");
        String[] names = new String[r.length()];
        for (int i = 0; i < names.length; i++) {
            JSONObject o = r.optJSONObject(i);
            String region = o.optString("admin1"), country = o.optString("country");
            names[i] = o.optString("name") + (region.isEmpty() ? "" : ", " + region)
                    + (country.isEmpty() ? "" : ", " + country);
        }
        dress(new AlertDialog.Builder(this).setTitle(tr(Text.K.PICK_CITY))
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        JSONObject o = r.optJSONObject(w);
                        addPlace(o);
                    }
                }).setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) { start(); }
                }).show());
    }

    // ---- Jezik ----

    String tr(Text.K key, Object... args) { return Text.get(lang, key, args); }

    private void chooseLanguage() { chooseLanguage(false); }

    /** Prvi put je vec izabran jezik telefona, pa je dovoljno "Gotovo"; prognoza i dozvole cekaju da se zatvori. */
    private void chooseLanguage(boolean first) {
        LinearLayout body = openPanel(R.drawable.ic_language, Text.K.LANGUAGE, first, !first ? null : new Runnable() {
            @Override public void run() {
                if (isFinishing() || !prefs.contains("pickLanguage")) return;
                prefs.edit().remove("pickLanguage").apply();
                begin();
            }
        });
        String now = prefs.getString("lang", lang), phone = Reminder.phoneLanguage();
        View chosen = languageRow(body, Text.index(phone), Text.AUTO, now.equals(Text.AUTO));
        for (int i = 0; i < Text.CODES.length; i++) {
            boolean on = Text.CODES[i].equals(now);
            View row = languageRow(body, i, Text.CODES[i], on);
            if (on) chosen = row;
        }
        final View show = chosen;
        body.post(new Runnable() { // izabrani jezik moze biti pri dnu spiska
            @Override public void run() {
                ((ScrollView) show.getParent().getParent()).scrollTo(0, Math.max(0, show.getTop() - dp(120)));
            }
        });
    }

    private View languageRow(LinearLayout body, int i, final String code, boolean on) {
        boolean auto = code.equals(Text.AUTO);
        View row = flagRow(body, i, auto ? tr(Text.K.PHONE_LANGUAGE) : Text.NAMES[i], auto ? Text.NAMES[i] : "", on);
        final String real = Text.CODES[i];
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                SharedPreferences.Editor e = prefs.edit().putString("lang", code);
                boolean same = real.equals(lang);
                if (!same) e.remove("pickLanguage"); // ostalo nastavlja ekran na novom jeziku
                e.apply();
                panel.dismiss();
                if (!same) recreate();
            }
        });
        return row;
    }

    private LinearLayout flagRow(LinearLayout body, int i, String title, String info, boolean on) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(52));
        row.setPadding(dp(14), dp(6), dp(14), dp(6));
        TextView flag = new TextView(this);
        flag.setText(Text.flag(i));
        flag.setTextSize(24);
        flag.setTextColor(Color.WHITE);
        row.addView(flag);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = lp.rightMargin = dp(14);
        row.addView(words, lp);
        TextView name = text(words, 17, on, 0);
        name.setText(title);
        name.setGravity(edge());
        if (!info.isEmpty()) {
            TextView more = text(words, 13, false, 1);
            more.setText(info);
            more.setTextColor(SOFT);
            more.setGravity(edge());
        }
        if (on) {
            ImageView check = new ImageView(this);
            check.setImageResource(R.drawable.ic_check);
            row.addView(check, new LinearLayout.LayoutParams(dp(24), dp(24)));
        }
        row.setSelected(on);
        row.setBackground(touch(on ? 0x40FFFFFF : 0x14FFFFFF, 16));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.bottomMargin = dp(6);
        body.addView(row, size);
        return row;
    }

    // ---- Izgled ----

    private LinearLayout page() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(24), dp(24), dp(24), dp(72)); // sadrzaj iznad crteza u dnu
        box.setClipChildren(false); // ikonica pri ulasku izlazi iz svog okvira
        box.setClipToPadding(false); // a pri povlacenju sve ide do ivice ekrana
        return box;
    }

    private void buildUi() {
        LinearLayout box = page();
        besideIcon = new ImageView(this);
        box.addView(besideIcon, new LinearLayout.LayoutParams(dp(136), dp(136)));
        besideTitle = text(box, 64, true, 8);
        besideSubtitle = text(box, 24, false, 4);
        besideDetails = text(box, 17, false, 28);
        besideDetails.setLineSpacing(dp(5), 1);
        besideMore = pills(box); // ista visina kao kod izabranog, pa nista ne skoci
        besideScroll = new ScrollView(this);
        besideScroll.setFillViewport(true);
        besideScroll.addView(box, new ViewGroup.LayoutParams(-1, -2));
        besideScroll.setVisibility(View.INVISIBLE);
        besideScroll.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        box = page();
        content = box;
        icon = new ImageView(this);
        box.addView(icon, new LinearLayout.LayoutParams(dp(136), dp(136)));
        title = text(box, 64, true, 8);
        subtitle = text(box, 24, false, 4);
        details = text(box, 17, false, 28);
        details.setLineSpacing(dp(5), 1);
        details.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Loaded l = shown();
                if (l != null) explain(l.forecast, null);
            }
        });
        // Povlacenje nije dostupno uz citac ekrana, pa se osvjezava i dodirom na ikonicu.
        icon.setContentDescription(tr(Text.K.REFRESH));
        icon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { poke(); }
        });
        more = pills(box);
        hoursPill = (TextView) more.getChildAt(0);
        sharePill = (ImageView) more.getChildAt(1);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(box, new ViewGroup.LayoutParams(-1, -2));
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int oldX, int oldY) {
                if (y > dp(4)) quiet(); // tekst ne ide za likom
            }
        });
        speech = new Speech(this);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(4));
        header.setClipToPadding(false); // sjenka stakla
        current = new TextView(this);
        current.setTextSize(18);
        current.setTextColor(Color.WHITE);
        current.setTypeface(font(true));
        current.setSingleLine(true);
        current.setEllipsize(TextUtils.TruncateAt.END);
        current.setGravity(Gravity.CENTER);
        current.setMinHeight(dp(48));
        current.setPadding(dp(20), 0, dp(16), 0);
        current.setCompoundDrawablePadding(dp(6));
        springy(current);
        current.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openMenu(); }
        });
        header.addView(current, new LinearLayout.LayoutParams(-2, -2));
        dots = new LinearLayout(this);
        dots.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // isti redoslijed kao povlacenje
        LinearLayout.LayoutParams dotsSize = new LinearLayout.LayoutParams(-2, dp(6));
        dotsSize.topMargin = dp(10);
        header.addView(dots, dotsSize);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(header, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout middle = new FrameLayout(this);
        middle.addView(besideScroll, new FrameLayout.LayoutParams(-1, -1));
        middle.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        pullIcon = new ImageView(this);
        pullIcon.setImageResource(R.drawable.ic_refresh);
        pullIcon.setAlpha(0f);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(28), dp(28), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        at.topMargin = dp(16);
        middle.addView(pullIcon, at);
        middle.addView(speech, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout under = new LinearLayout(this);
        under.setOrientation(LinearLayout.VERTICAL);
        under.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));
        under.addView(buildGuess());

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.BOTTOM);
        bottom.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // ikonice su uvijek lijevo
        source = text(bottom, 11, false, 0);
        source.setTextSize(10.5f);
        source.setTypeface(Typeface.DEFAULT); // siri font bi ga prelomio u dva reda
        source.setTag(SAMPLE);
        source.setGravity(Gravity.CENTER);
        source.setPadding(dp(10), dp(5), dp(10), dp(6));
        bottom.removeView(source);
        FrameLayout right = new FrameLayout(this);
        FrameLayout.LayoutParams sourceAt = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        sourceAt.setMargins(dp(8), 0, dp(8), dp(20)); // u visini dugmeta
        right.addView(source, sourceAt);
        bottom.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        bottom.setMinimumHeight(dp(68));
        bottom.setClipToPadding(false);
        bottom.setPadding(dp(56), 0, 0, 0); // mjesto za dugme s tri crte
        under.addView(bottom, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout rest = new FrameLayout(this);
        rest.addView(under, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams cornerAt = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.LEFT);
        cornerAt.leftMargin = dp(8);
        cornerAt.bottomMargin = dp(12); // kao razmak okvira mjesta od vrha
        rest.addView(buildCorner(), cornerAt); // iznad sadrzaja, pa ga otvaranje ne pomjera
        root.addView(rest, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        background = gradient(theme, shownMood);
        painted = Palette.COLORS[theme][shownMood].clone();
        scene.colors(painted[0], painted[1]);
        LayerDrawable picture = new LayerDrawable(new Drawable[]{background, scene});
        root.setBackground(picture);
        behind = new Glass.Source(root, picture);
        scene.glass(behind);
        frames();
        guess.setBackground(glass(22));
        for (View v : new View[]{current, corner, source, guess}) v.setElevation(dp(3));
        readable();
        edgeToEdge();
    }

    // ---- Postavke dolje lijevo ----

    /** Ikonica za novu verziju je uvijek vidljiva, ostale otkriva dugme s tri crte. */
    private View buildCorner() {
        corner = new Tools(this);
        corner.setOrientation(LinearLayout.VERTICAL);
        corner.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        newVersion = cornerIcon(corner, R.drawable.ic_update, Text.K.DOWNLOAD);
        newVersion.setVisibility(View.GONE);
        newVersion.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { updater.open(); }
        });
        tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setGravity(Gravity.BOTTOM);
        cornerIcon(tools, R.drawable.ic_info, Text.K.ABOUT).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { about(); }
        });
        bell = cornerIcon(tools, R.drawable.ic_bell, Text.K.NOTIFICATION);
        bell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { notificationMenu(); }
        });
        cornerIcon(tools, R.drawable.ic_walk, Text.K.OUT).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseOuting(null); }
        });
        cornerIcon(tools, R.drawable.ic_theme, Text.K.THEME).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseTheme(); }
        });
        cornerIcon(tools, R.drawable.ic_language, Text.K.LANGUAGE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { chooseLanguage(); }
        });
        corner.addView(tools, new LinearLayout.LayoutParams(-2, 0));
        lines = new MenuIcon(dp(24));
        ImageView button = cornerIcon(corner, R.drawable.ic_info, Text.K.SETTINGS);
        button.setImageDrawable(lines);
        springy(button);
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openTools(!toolsOpen); }
        });
        toolsOpen = prefs.getBoolean("toolsOpen", false);
        unfold(toolsOpen ? 1 : 0);
        return corner;
    }

    private LinearLayout tools;
    private MenuIcon lines;
    private boolean toolsOpen;
    /** Dokle su postavke otvorene, od 0 do 1. */
    private float unfolded;
    private ValueAnimator unfolding;

    private void openTools(boolean open) {
        toolsOpen = open;
        prefs.edit().putBoolean("toolsOpen", open).apply();
        if (unfolding != null) unfolding.cancel(); // nastavi odatle gdje je stalo
        unfolding = ValueAnimator.ofFloat(unfolded, open ? 1 : 0).setDuration(320);
        unfolding.setInterpolator(new AccelerateDecelerateInterpolator());
        unfolding.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { unfold((Float) v.getAnimatedValue()); }
        });
        unfolding.start();
    }

    private void unfold(float x) {
        unfolded = x;
        int n = tools.getChildCount();
        tools.setVisibility(x == 0 ? View.GONE : View.VISIBLE);
        tools.getLayoutParams().height = Math.round(dp(48) * n * x);
        tools.requestLayout();
        for (int i = 0; i < n; i++) { // prvo izadje ona najblize dugmetu
            float k = Math.max(0, Math.min(1, x * 1.8f - (n - 1 - i) * 0.8f / (n - 1)));
            View v = tools.getChildAt(i);
            v.setAlpha(k);
            v.setScaleX(0.6f + 0.4f * k);
            v.setScaleY(0.6f + 0.4f * k);
        }
        lines.open(x);
    }

    // ---- O aplikaciji ----

    private TextView checkResult;

    private void about() {
        LinearLayout body = openPanel(R.drawable.ic_info, Text.K.ABOUT, true, new Runnable() {
            @Override public void run() { checkResult = null; }
        });
        ImageView logo = new ImageView(this);
        logo.setImageResource(AppIcon.IMAGES[appIcon()]);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(84), dp(84));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(logo, lp);
        logo.setOnClickListener(new View.OnClickListener() {
            private int count;

            @Override public void onClick(View v) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (++count < 7) return;
                prefs.edit().putBoolean("tester", true).apply();
                tester();
            }
        });
        text(body, 22, true, 8).setText(getString(R.string.app_name));
        text(body, 16, false, 2).setText(tr(Text.K.VERSION, Updater.installed(this)));
        LinearLayout row = panelRow(body, R.drawable.ic_refresh, tr(Text.K.CHECK_NEW), " ");
        ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(16);
        checkResult = (TextView) ((LinearLayout) row.getChildAt(1)).getChildAt(1);
        checkResult.setText(updater.available() ? updater.title() : tr(Text.K.CHECK_NEW_INFO));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                checkResult.setText(tr(Text.K.LOOKING));
                asked = true;
                checkUpdate();
            }
        });
        int[] g = Reminder.guesses(this);
        if (g[1] > 0) panelRow(body, R.drawable.ic_yes, tr(Text.K.ACCURACY, g[0], g[1]), tr(Text.K.ALL_PLACES));
        choice(body, R.drawable.ic_report, Text.K.REPORT, Text.K.REPORT_INFO, "", new View.OnClickListener() {
            @Override public void onClick(View v) { report("bug", ""); }
        });
        panelRow(body, R.drawable.ic_star, tr(Text.K.WHATS_NEW), "").setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showNews(0); }
        });
        if (prefs.getBoolean("tester", false)) testRow(body, R.drawable.ic_settings, "Panel za testiranje", "Test panel", "", "",
                new Runnable() { @Override public void run() { tester(); } });
    }

    // ---- Skriveni panel za testiranje: sedam dodira na logo u prozoru sa informacijama ----

    /** Praznicni izgled van praznika; samo dok je aplikacija otvorena. */
    private boolean party;

    /** Panel je za testere, pa je samo na srpskom i engleskom. */
    private String two(String sr, String en) { return lang.equals("sr") ? sr : en; }

    private LinearLayout testRow(LinearLayout body, int image, String sr, String en, String infoSr, String infoEn, final Runnable r) {
        LinearLayout row = panelRow(body, image, two(sr, en), two(infoSr, infoEn));
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
        return row;
    }

    private void part(LinearLayout body, String sr, String en) {
        TextView t = text(body, 14, true, 8);
        t.setText(two(sr, en));
        t.setTextColor(SOFT);
        t.setGravity(edge());
        t.setPadding(dp(8), 0, dp(8), dp(8));
    }

    private void tester() {
        final LinearLayout body = openPanel(R.drawable.ic_settings, Text.K.SETTINGS, true, null);
        ((TextView) ((LinearLayout) panelStatus.getParent()).getChildAt(0)).setText(two("Panel za testiranje", "Test panel"));
        panelStatus.setText(two("Ništa odavde ne mijenja pravu prognozu", "Nothing here changes the real forecast"));
        panelStatus.setVisibility(View.VISIBLE);
        part(body, "Vrijeme na ekranu", "Weather on screen");
        long now = System.currentTimeMillis() / 1000, offset = TimeZone.getDefault().getOffset(now * 1000) / 1000;
        View[] cards = new View[Sample.NAMES.length];
        for (int i = 0; i < cards.length; i++) {
            final Forecast f = Sample.weather(i, now, offset);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setPadding(dp(4), dp(10), dp(4), dp(8));
            card.setBackground(touch(0x1FFFFFFF, 16));
            ImageView v = new ImageView(this);
            v.setImageResource(icon(f, icons));
            card.addView(v, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView t = text(card, 12, false, 4);
            t.setText(tr(Sample.NAMES[i]));
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View b) { pretend(f); }
            });
            cards[i] = card;
        }
        grid(body, cards, 3);
        testRow(body, R.drawable.ic_refresh, "Vrati pravu prognozu", "Back to the real forecast",
                "Može i povlačenjem nadolje", "Pulling down does it too", new Runnable() {
            @Override public void run() {
                panel.dismiss();
                refresh();
            }
        });

        part(body, "Obavještenja", "Notifications");
        String[] sr = {"Jutro", "Nagla promjena", "Veče prije", "Ne zaboravi", "Više mjesta", "Jak vjetar"};
        String[] en = {"Morning", "Sudden change", "Evening before", "Don't forget", "Several places", "Strong wind"};
        int[] images = {R.drawable.ic_bell, R.drawable.ic_bolt, R.drawable.ic_evening, R.drawable.ic_char_yes,
                R.drawable.ic_place, GALE[icons]};
        View[] notes = new View[sr.length];
        for (int i = 0; i < notes.length; i++) {
            final int which = i;
            LinearLayout holder = new LinearLayout(this);
            holder.setOrientation(LinearLayout.VERTICAL);
            testRow(holder, images[i], sr[i], en[i], "", "", new Runnable() {
                @Override public void run() {
                    if (Reminder.allowed(MainActivity.this)) Reminder.sample(MainActivity.this, which);
                    else notificationMenu(); // vodi na dozvolu
                }
            });
            notes[i] = holder;
        }
        for (View v : notes) body.addView(v);

        part(body, "Ostalo", "Other");
        toggle(body, R.drawable.ic_star, two("Praznični izgled", "Holiday look"),
                two("Lampice i kapa odmah, dok ne zatvoriš aplikaciju", "Lights and a hat now, until you close the app"), party, new Toggled() {
            @Override public void set(boolean on) {
                party = on;
                scene.lights = festive();
                scene.invalidateSelf();
                redraw();
            }
        });
        testRow(body, R.drawable.ic_info, "Zanimljivost", "Fun fact", "Bez tri dodira na lik", "Without three taps on the character", new Runnable() {
            @Override public void run() {
                panel.dismiss();
                ui.post(new Runnable() { // lik cuti dok je prozor otvoren
                    @Override public void run() {
                        Loaded l = shown();
                        if (l != null && talking == null && !speech.on()) tell(l.forecast);
                    }
                });
            }
        });
        testRow(body, R.drawable.ic_language, "Prvo pokretanje", "First start", "Prozor za izbor jezika", "The language window", new Runnable() {
            @Override public void run() { chooseLanguage(true); }
        });

        part(body, "Stanje telefona", "Phone status");
        final String state = phoneState();
        TextView t = text(body, 13, false, 0);
        t.setText(state);
        t.setGravity(edge());
        t.setPadding(dp(14), dp(12), dp(14), dp(12));
        t.setBackground(rounded(0x1FFFFFFF, 18));
        ((LinearLayout.LayoutParams) t.getLayoutParams()).bottomMargin = dp(8);
        testRow(body, R.drawable.ic_share, "Kopiraj stanje", "Copy status", "Bez tvojih mjesta", "Without your places", new Runnable() {
            @Override public void run() {
                getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("UmmBrella", state));
                android.widget.Toast.makeText(MainActivity.this, two("Kopirano", "Copied"), android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        testRow(body, R.drawable.ic_arrow_up, "Sakrij panel", "Hide panel", "Sedam dodira na logo ga vraća", "Seven taps on the logo bring it back", new Runnable() {
            @Override public void run() {
                prefs.edit().remove("tester").apply();
                panel.dismiss();
            }
        });
        if (font != 0) letters(body);
    }

    /** Izmisljeno vrijeme samo na ekranu, za izabrano mjesto; radi i bez interneta. */
    private void pretend(Forecast f) {
        if (panel != null) panel.dismiss();
        request++;
        stopLocation();
        busy = false;
        if (speech.on() || talking != null) quiet();
        Loaded old = loaded.get(cacheKey(selected));
        Loaded l = new Loaded(f, old == null ? "" : old.where, old == null ? 0 : old.lat, old == null ? 0 : old.lon);
        l.test = true;
        loaded.put(cacheKey(selected), l);
        move = FULL;
        render(l);
    }

    private String phoneState() {
        long ran = prefs.getLong("ranAt", 0);
        String yes = two("da", "yes"), no = two("ne", "no");
        return reportData(null)
                + "\n" + two("Obavještenja uključena: ", "Notifications on: ") + (Reminder.enabled(this) ? yes : no)
                + "\n" + two("Telefon ih dozvoljava: ", "Allowed by the phone: ") + (Reminder.allowed(this) ? yes : no)
                + "\n" + two("Rad u pozadini bez ograničenja: ", "Unrestricted in the background: ")
                + (getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()) ? yes : no)
                + "\n" + two("Zadnja provjera u pozadini: ", "Last check in the background: ") + (ran == 0 ? "–"
                : new java.text.SimpleDateFormat("dd.MM. HH:mm", Locale.ROOT).format(new java.util.Date(ran)))
                + "\n" + two("Animacije: ", "Animations: ") + (ValueAnimator.areAnimatorsEnabled() ? yes : no)
                + "\n" + two("Widgeta: ", "Widgets: ") + Widget.ids(this).length;
    }

    private void updateBell() {
        bell.setImageResource(Reminder.active(this) ? R.drawable.ic_bell : R.drawable.ic_bell_off);
        bell.setContentDescription(Reminder.label(this));
        bell.setTooltipText(Reminder.label(this));
        if (panelStatus != null && panelBell) panelStatus.setText(Reminder.label(this));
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
        box.addView(v, new LinearLayout.LayoutParams(dp(48), dp(48)));
        return v;
    }

    TextView text(LinearLayout box, int sp, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(font(bold));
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
    private static final int[] GALE = {R.drawable.ic_char_gale, R.drawable.ic_flat_gale, R.drawable.ic_line_gale};

    static int icon(Forecast f, int icons) {
        if (f.raincoat) return GALE[icons];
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

    private int theme, icons, sceneStyle, shownMood = CALM;
    private Scene scene;
    private Tools corner;
    /** Boje koje su trenutno na ekranu, i usred prelaza. */
    private int[] painted;
    private GradientDrawable background;
    private ValueAnimator fade;

    static GradientDrawable gradient(int theme, int mood) {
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
                paint(new int[]{(Integer) mix.evaluate(t, from[0], to[0]),
                        (Integer) mix.evaluate(t, from[1], to[1])});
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
                scene.inset(in.getSystemWindowInsetBottom());
                return in;
            }
        });
    }

    /** Preko crteza tekst dobija sjenku. */
    private void readable() {
        boolean on = sceneStyle != Scene.NONE;
        for (TextView t : new TextView[]{title, subtitle, details, besideTitle, besideSubtitle, besideDetails}) {
            t.setShadowLayer(on ? dp(5) : 0, 0, on ? dp(1) : 0, 0x99000000);
        }
    }

    // ---- Izgled, zajednicki ili za svako mjesto posebno ----

    private boolean sameLook() { return sameLook(prefs); }

    private static boolean sameLook(SharedPreferences prefs) { return prefs.getBoolean("sameLook", true); }

    /** Izbor za mjesto: "theme", "scene" ili "icons". Mjesto bez svog izbora prati zajednicki. */
    private int chosen(int index, String what) {
        return chosen(prefs, index < 0 ? null : places.optJSONObject(index), what);
    }

    /** place je null za trenutnu lokaciju. */
    static int chosen(SharedPreferences prefs, JSONObject place, String what) {
        int all = prefs.getInt(what, what.equals("theme") ? Palette.DEFAULT : what.equals("scene") ? Scene.ORDER[0] : 0);
        int v = sameLook(prefs) ? all : place == null ? prefs.getInt("here_" + what, all) : place.optInt(what, all);
        if (what.equals("theme")) return Palette.valid(v);
        if (what.equals("scene")) return Scene.valid(v);
        return v < 0 || v >= ICONS.length ? 0 : v;
    }

    private void choose(String what, int value) {
        if (sameLook()) {
            prefs.edit().putInt(what, value).apply();
        } else if (selected < 0) {
            prefs.edit().putInt("here_" + what, value).apply();
        } else {
            try {
                places.optJSONObject(selected).put(what, value);
            } catch (JSONException ignored) { } // cijeli broj je uvijek ispravan
            savePlaces();
        }
    }

    private void look(int index) {
        theme = chosen(index, "theme");
        sceneStyle = chosen(index, "scene");
        icons = chosen(index, "icons");
    }

    /** Prikazi izgled izabranog mjesta, s istim blagim prelazom boja. */
    private void applyLook() {
        int oldTheme = theme, oldScene = sceneStyle;
        look(selected);
        if (theme != oldTheme) {
            background.setOrientation(gradient(theme, shownMood).getOrientation());
            fadeColors();
        }
        if (sceneStyle != oldScene) {
            scene.style(sceneStyle);
            readable();
        }
    }

    /** Isto mjesto, novi izgled: osvjezi ikonicu bez animacije i boje otvorenog prozora. */
    private void redraw() {
        Loaded l = loaded.get(cacheKey(selected));
        if (!busy && loadedAt != 0 && l != null) {
            move = NONE;
            render(l);
        }
        if (panel != null) dress(panel);
    }

    // ---- Teme ----

    /** Prozor ostaje otvoren, pa se izbor odmah vidi i iza njega. */
    private void chooseTheme() { chooseTheme(0); }

    /** Tri kartice: 0 je pozadina s bojama, 1 ikonice, 2 detalji. Primjer na vrhu ostaje dok se spisak pomjera. */
    private void chooseTheme(int tab) {
        themeTab = tab;
        LinearLayout body = openPanel(R.drawable.ic_theme, Text.K.THEME, true, null);
        final LinearLayout list = body;
        LinearLayout all = (LinearLayout) ((View) body.getParent()).getParent();
        themeSample = new LinearLayout(this);
        // Na malom ekranu mora ostati mjesta za izbor.
        int tall = getResources().getConfiguration().screenHeightDp < 640 ? 84 : 118;
        all.addView(themeSample, 1, new LinearLayout.LayoutParams(-1, dp(tall)));
        themeTabs = new LinearLayout(this);
        LinearLayout.LayoutParams tabsAt = new LinearLayout.LayoutParams(-1, -2);
        tabsAt.topMargin = dp(10);
        tabsAt.bottomMargin = dp(8);
        all.addView(themeTabs, 2, tabsAt);
        Text.K[] names = {Text.K.SCENES, Text.K.ICONS, Text.K.FINE_TUNE};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = text(themeTabs, 14, true, 0);
            t.setText(tr(names[i]));
            t.setPadding(dp(6), dp(11), dp(6), dp(11));
            oneLine(t);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1);
            if (i > 0) lp.setMarginStart(dp(6));
            t.setLayoutParams(lp);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (index == themeTab) return;
                    themeTab = index;
                    fillThemes(list);
                    ((ScrollView) list.getParent()).scrollTo(0, 0);
                }
            });
        }
        fillThemes(list);
    }

    private int themeTab;
    private LinearLayout themeSample, themeTabs;

    private void fillThemes(final LinearLayout list) {
        fillSample();
        for (int i = 0; i < themeTabs.getChildCount(); i++) {
            themeTabs.getChildAt(i).setBackground(touch(i == themeTab ? 0x59FFFFFF : 0x1FFFFFFF, 16));
            themeTabs.getChildAt(i).setSelected(i == themeTab);
        }
        // Kad svako mjesto ima svoj izgled, pise za koje se bira; detalji su uvijek zajednicki.
        panelStatus.setText(sameLook() ? "" : themeTab == 2 ? tr(Text.K.WHOLE_APP) : placeName(selected));
        panelStatus.setVisibility(sameLook() ? View.GONE : View.VISIBLE);
        list.removeAllViews();
        if (themeTab == 0) fillBackgrounds(list);
        else if (themeTab == 1) fillIcons(list);
        else fillDetails(list);
    }

    /** Sva tri odgovora onako kako ce izgledati na ekranu. */
    private void fillSample() {
        themeSample.removeAllViews();
        Forecast.State[] weather = {Forecast.State.CLEAR, Forecast.State.DRIZZLE, Forecast.State.RAIN};
        Face.Kind[] kinds = {Face.Kind.SUN, Face.Kind.MAYBE, Face.Kind.RAIN};
        for (int mood : new int[]{Forecast.YES, Forecast.MAYBE, Forecast.NO}) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            Scene small = new Scene(sceneStyle, 0.5f);
            int[] colors = Palette.COLORS[theme][mood];
            small.lights = scene.lights;
            small.walk(-1); // da ne prolazi preko rijeci
            small.colors(colors[0], colors[1]);
            small.weather(weather[mood], mood);
            card.setBackground(new LayerDrawable(new Drawable[]{gradient(theme, mood), small}));
            round(card, 16);
            ImageView v = new ImageView(this);
            if (icons == 0 && festive()) v.setImageDrawable(hatted(new Face(kinds[mood], true)).rest());
            else v.setImageResource(ICONS[icons][mood]);
            card.addView(v, new LinearLayout.LayoutParams(-1, 0, 1));
            TextView t = text(card, 15, true, 2);
            t.setText(tr(mood == Forecast.YES ? Text.K.YES : mood == Forecast.MAYBE ? Text.K.MAYBE : Text.K.NO));
            t.setShadowLayer(dp(4), 0, dp(1), 0x99000000);
            oneLine(t);
            card.setPadding(dp(6), dp(8), dp(6), dp(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (mood != Forecast.YES) lp.setMarginStart(dp(6));
            themeSample.addView(card, lp);
        }
    }

    private void round(View v, final int radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(radius));
            }
        });
        v.setClipToOutline(true);
    }

    private void fillBackgrounds(LinearLayout list) {
        heading(list, Text.K.SCENES);
        View[] scenes = new View[Scene.ORDER.length];
        for (int k = 0; k < scenes.length; k++) scenes[k] = sceneCard(list, Scene.ORDER[k]);
        grid(list, scenes, 3);
        heading(list, Text.K.COLORS);
        View[] colors = new View[Palette.ORDER.length];
        for (int k = 0; k < colors.length; k++) colors[k] = colorCard(list, Palette.ORDER[k]);
        grid(list, colors, 2);
        sameSwitch(list);
    }

    private View colorCard(final LinearLayout list, final int index) {
        LinearLayout card = option(index == theme);
        LinearLayout strip = new LinearLayout(this);
        for (int mood : new int[]{Forecast.YES, Forecast.MAYBE, Forecast.NO}) {
            View v = new View(this);
            v.setBackground(gradient(index, mood));
            strip.addView(v, new LinearLayout.LayoutParams(0, -1, 1));
        }
        round(strip, 12);
        card.addView(strip, new LinearLayout.LayoutParams(-1, dp(52)));
        TextView name = text(card, 13, index == theme, 6);
        name.setText(tr(Palette.NAMES[index]));
        oneLine(name);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (index == theme) return;
                theme = index;
                choose("theme", theme);
                background.setOrientation(gradient(theme, shownMood).getOrientation());
                fadeColors();
                if (panel != null) dress(panel);
                fillThemes(list);
            }
        });
        return card;
    }

    private void fillIcons(final LinearLayout list) {
        heading(list, Text.K.ICONS);
        View[] styles = new View[ICONS.length];
        for (int i = 0; i < styles.length; i++) {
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
            oneLine(name);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    icons = index;
                    choose("icons", icons);
                    redraw();
                    fillThemes(list);
                }
            });
            styles[i] = card;
        }
        grid(list, styles, 3);
        sameSwitch(list);
        heading(list, Text.K.APP_ICON);
        View[] apps = new View[AppIcon.IMAGES.length];
        for (int k = 0; k < apps.length; k++) apps[k] = appIconCard(list, k);
        grid(list, apps, 3);
        TextView hint = text(list, 13, false, 0);
        hint.setText(tr(Text.K.APP_ICON_INFO));
        hint.setTextColor(SOFT);
        hint.setGravity(Gravity.START);
        hint.setPadding(dp(4), 0, dp(4), dp(6));
    }

    private void fillDetails(LinearLayout list) {
        heading(list, Text.K.FONT);
        List<View> fonts = new ArrayList<>();
        for (int k = 0; k < Font.NAMES.length; k++) if (Font.fits(k, lang)) fonts.add(fontCard(list, k));
        grid(list, fonts.toArray(new View[0]), 3);
        heading(list, Text.K.GLASS);
        frameSwitch(list, R.drawable.ic_place, Text.K.PLACE_NAME, "glassPlace");
        frameSwitch(list, R.drawable.ic_settings, Text.K.SETTINGS, "glassTools");
        frameSwitch(list, R.drawable.ic_info, Text.K.SOURCE_NAME, "glassSource");
        View holiday = toggle(list, R.drawable.ic_star, tr(Text.K.FESTIVE), tr(Text.K.FESTIVE_INFO), prefs.getBoolean("festive", true),
                new Toggled() {
                    @Override public void set(boolean on) {
                        prefs.edit().putBoolean("festive", on).apply();
                        scene.lights = festive();
                        scene.invalidateSelf();
                        redraw();
                        fillSample();
                    }
                });
        ((LinearLayout.LayoutParams) holiday.getLayoutParams()).topMargin = dp(14);
    }

    /** Bez dodanih mjesta nema sta da se razlikuje. */
    private void sameSwitch(final LinearLayout list) {
        if (places.length() == 0) return;
        View row = toggle(list, R.drawable.ic_place, tr(Text.K.SAME_LOOK), tr(Text.K.SAME_LOOK_INFO), sameLook(), new Toggled() {
            @Override public void set(boolean on) {
                prefs.edit().putBoolean("sameLook", on).apply();
                applyLook();
                redraw();
                fillThemes(list);
            }
        });
        ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(8);
    }

    /** Po nekoliko u redu, iste sirine i kad zadnji red nije pun. */
    private void grid(LinearLayout list, View[] cards, int wide) {
        LinearLayout line = null;
        for (int k = 0; k < (cards.length + wide - 1) / wide * wide; k++) {
            if (k % wide == 0) {
                line = new LinearLayout(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = dp(6);
                list.addView(line, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (k % wide > 0) lp.leftMargin = dp(6);
            line.addView(k < cards.length ? cards[k] : new View(this), lp);
        }
    }

    // ---- Font i ikonica aplikacije ----

    private int font;

    Typeface font(boolean bold) { return Font.get(getAssets(), font, bold); }

    /** Postavi izabrani font na sve natpise u prozoru, osim na primjere drugih fontova i izvor. */
    private void letters(View v) {
        if (v.getTag() == SAMPLE) return;
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            t.setTypeface(font(t.getTypeface() != null && t.getTypeface().isBold()));
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) letters(g.getChildAt(i));
        }
    }

    private static final Object SAMPLE = new Object();

    private View fontCard(final LinearLayout list, final int index) {
        LinearLayout card = option(index == font);
        card.setTag(SAMPLE);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView sample = text(card, 28, true, 0);
        sample.setText("Aa");
        sample.setTypeface(Font.get(getAssets(), index, true));
        sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TextView name = text(card, 13, index == font, 2);
        name.setText(index == 0 ? tr(Text.K.PHONE_FONT) : Font.NAMES[index]);
        name.setTypeface(Font.get(getAssets(), index, index == font));
        oneLine(name);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (index == font) return;
                font = index;
                prefs.edit().putInt("font", index).apply();
                letters(root);
                if (panel != null) letters(panel.getWindow().getDecorView());
                fillThemes(list);
            }
        });
        return card;
    }

    private int appIcon() { return AppIcon.valid(prefs.getInt("appIcon", 0)); }

    private View appIconCard(final LinearLayout list, final int index) {
        LinearLayout card = option(index == appIcon());
        card.setGravity(Gravity.CENTER);
        card.setContentDescription(tr(Text.K.APP_ICON) + " " + (index + 1));
        ImageView v = new ImageView(this);
        v.setImageResource(AppIcon.IMAGES[index]);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(60), dp(60));
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(2);
        card.addView(v, lp);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putInt("appIcon", index).apply(); // mijenja se pri izlasku
                fillThemes(list);
            }
        });
        return card;
    }

    /** Duza rijec se malo smanji umjesto da se prelomi. */
    private void oneLine(TextView t) {
        t.setMaxLines(1);
        t.getLayoutParams().width = -1;
        t.getLayoutParams().height = dp(20);
        t.setAutoSizeTextTypeUniformWithConfiguration(8, 13, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    private View sceneCard(final LinearLayout list, final int style) {
        LinearLayout card = option(style == sceneStyle);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable sky = gradient(theme, Forecast.YES);
        Scene small = new Scene(style, 0.62f);
        int[] colors = Palette.COLORS[theme][Forecast.YES];
        small.colors(colors[0], colors[1]);
        small.weather(Forecast.State.RAIN, Forecast.YES);
        View v = new View(this);
        v.setBackground(new LayerDrawable(new Drawable[]{sky, small}));
        round(v, 12);
        card.addView(v, new LinearLayout.LayoutParams(-1, dp(88)));
        TextView name = text(card, 13, style == sceneStyle, 6);
        name.setText(tr(Scene.NAMES[style]));
        oneLine(name);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (style == sceneStyle) return;
                sceneStyle = style;
                choose("scene", style);
                scene.style(style);
                readable();
                fillThemes(list);
            }
        });
        return card;
    }

    private void heading(LinearLayout list, Text.K key) {
        TextView t = text(list, 14, true, list.getChildCount() == 0 ? 4 : 14);
        t.setText(tr(key));
        t.setTextColor(SOFT);
        t.setGravity(Gravity.START);
        t.setPadding(dp(4), 0, dp(4), dp(8));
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

    /** Poruka umjesto prognoze; pozadina je tada mirna. */
    private void notice(int i, String t, String s, String d) {
        scene.weather(null);
        show(CALM, i, t, s, d);
    }

    private void show(int mood, int i, String t, String s, CharSequence d) {
        stopMotion();
        if (sliding != null) mainKind(null); // ako ima prognoze, play() je odmah upisuje
        fadeTo(mood);
        source.setText("");
        source.setVisibility(View.INVISIBLE); // bez teksta nema ni podloge
        more.setVisibility(View.GONE);
        guess.setVisibility(View.GONE);
        icon.setImageResource(i);
        title.setTextSize(64);
        title.setText(t);
        subtitle.setText(s);
        details.setText(d);
        details.setVisibility(d.length() == 0 ? View.GONE : View.VISIBLE);
    }

    int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
