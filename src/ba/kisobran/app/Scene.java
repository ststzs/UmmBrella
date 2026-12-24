package ba.kisobran.app;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Arrays;

/**
 * Pozadina koja prati vrijeme, iscrtana preko gradijenta teme i u njenim bojama.
 * Koordinate su jedinice: ekran je sirok 332, a visina se racuna od dna.
 */
final class Scene extends Drawable {
    static final int NONE = 0, LANDSCAPE = 1, CITY = 2, WINDOW = 3, WAVES = 4;
    /** Redoslijed u izboru; prvi je podrazumijevan. */
    static final int[] ORDER = {CITY, LANDSCAPE, WINDOW, WAVES, NONE};
    static final Text.K[] NAMES = {Text.K.NO_SCENE, Text.K.LANDSCAPE, Text.K.CITY, Text.K.WINDOW, Text.K.WAVES};

    static int valid(int style) { return style >= 0 && style < NAMES.length ? style : ORDER[0]; }

    private static final int FRAME_MS = 33;
    private static final float TAU = (float) (Math.PI * 2);
    private static final int GOLD = 0xFFFFD37A, SUN = 0xFFFFD98C, YELLOW = 0xFFFFC53D;

    private int style;
    private int a = Color.BLACK, b = Color.BLACK; // gornja i donja boja teme
    /** Dio visine koji scena smije zauzeti. */
    private final float share;
    private int inset;

    // Vrijeme
    private boolean sun, fog, storm;
    private int clouds, umbrella;
    private float rain, snow, wind;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private long started;
    private float before, t = 1.2f, changed = -9;
    /** Koliko su se padavine i oblaci vec pojavili poslije promjene vremena. */
    private float fresh = 1;

    private Canvas c;
    private float w, h;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private float[] lines = new float[256];

    Scene(int style, float share) {
        this.style = style;
        this.share = share;
        weather(null);
    }

    // ---- Podesavanje ----

    void style(int style) {
        this.style = style;
        builtW = 0;
        if (running) tick.run();
        invalidateSelf();
    }

    private Glass.Source glass;

    /** Stakla iznad pozadine prate svaku njenu promjenu. */
    void glass(Glass.Source glass) { this.glass = glass; }

    @Override public void invalidateSelf() {
        super.invalidateSelf();
        if (glass != null) glass.changed();
    }

    @Override protected void onBoundsChange(android.graphics.Rect bounds) {
        if (glass != null) glass.changed();
    }

    void colors(int top, int bottom) {
        a = top;
        b = bottom;
        invalidateSelf();
    }

    /** Visina navigacione trake, da tlo bude iznad nje. */
    void inset(int px) {
        inset = px;
        invalidateSelf();
    }

    private float gust;

    /** Povlacenje ekrana nakosi kisu i snijeg; 0 je bez vjetra. */
    void gust(float side) {
        if (gust == side) return;
        gust = side;
        invalidateSelf();
    }

    /** Praznicne lampice preko ulice. */
    boolean lights;

    private float walk = 0.55f;

    /** Gdje prolaznik krece, kao dio sirine; negativno znaci da ga nema. */
    void walk(float part) { walk = part; }

    void weather(Forecast f) { weather(f == null ? null : f.state, f == null ? Forecast.NO : f.answer); }

    void weather(Forecast.State s, int answer) {
        float oldRain = rain, oldSnow = snow;
        boolean oldSun = sun, oldStorm = storm, oldFog = fog;
        int oldClouds = clouds;
        sun = fog = storm = false;
        rain = snow = wind = 0;
        clouds = 4;
        umbrella = answer;
        switch (s == null ? Forecast.State.CLOUDY : s) {
            case CLEAR: sun = true; clouds = 0; break;
            case PARTLY: sun = true; clouds = 2; break;
            case FOG: fog = true; break;
            case DRIZZLE: rain = 0.4f; break;
            case RAIN: case FREEZING: rain = 0.7f; break;
            case HEAVY_RAIN: rain = 1; wind = 0.3f; break;
            case SNOW: snow = 0.6f; break;
            case HEAVY_SNOW: snow = 1; wind = 0.2f; break;
            case THUNDER: case HAIL: rain = 1; wind = 0.6f; storm = true; break;
            case BLIZZARD: snow = 1; wind = 1; if (answer != Forecast.NO) umbrella = Forecast.NO; break; // ne pomaze
            default:
        }
        if (answer == Forecast.YES && rain == 0 && snow == 0) { // treba, a pojava nije poznata
            sun = false;
            clouds = 4;
            rain = 0.6f;
        }
        if (answer == Forecast.MAYBE) {
            rain *= 0.5f;
            snow *= 0.6f;
        }
        if (oldRain != rain || oldSnow != snow || oldSun != sun || oldStorm != storm || oldFog != fog
                || oldClouds != clouds) changed = t;
        fresh();
        invalidateSelf();
    }

    // ---- Vrijeme animacije ----

    /** Radi samo dok je aplikacija na ekranu i dok su animacije ukljucene u telefonu. */
    void run(boolean on) {
        handler.removeCallbacks(tick);
        if (running) before = t;
        running = on && ValueAnimator.areAnimatorsEnabled();
        started = SystemClock.uptimeMillis();
        if (!running) before = t;
        fresh();
        if (running) tick.run();
        else invalidateSelf();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (!running || style == NONE) return;
            t = before + (SystemClock.uptimeMillis() - started) / 1000f;
            fresh();
            invalidateSelf();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    private void fresh() { fresh = running ? clamp((t - changed) / 0.6f) : 1; }

    private float flash() {
        if (!storm || !running) return 0;
        float u = mod(t + 5, 7); // blago i rijetko, da ne smeta ocima
        return u < 0.08f ? u / 0.08f : u < 0.6f ? (0.6f - u) / 0.52f : 0;
    }

    // ---- Racun ----

    private static float clamp(float x) { return Math.max(0, Math.min(1, x)); }

    private static float mod(float x, float m) { return ((x % m) + m) % m; }

    /** Uvijek isti "slucajan" broj od 0 do 1. */
    private static float rnd(float n) {
        double x = Math.sin(n * 127.1 + 311.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    private static float sin(float x) { return (float) Math.sin(x); }

    static int mix(int x, int y, float k) {
        return Color.rgb(Math.round(Color.red(x) + (Color.red(y) - Color.red(x)) * k),
                Math.round(Color.green(x) + (Color.green(y) - Color.green(x)) * k),
                Math.round(Color.blue(x) + (Color.blue(y) - Color.blue(x)) * k));
    }

    // ---- Crtanje ----

    @Override public void draw(Canvas canvas) {
        int pw = getBounds().width(), ph = getBounds().height();
        if (style == NONE || pw == 0 || ph == 0) return;
        c = canvas;
        // Na niskom ekranu scena se smanji, da ostane mjesta za tekst.
        float unit = Math.min(pw / 332f, (ph - inset) * share / 270f);
        w = pw / unit;
        h = (ph - inset) / unit;
        build();
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.clipRect(0, 0, pw, ph);
        c.scale(unit, unit);
        switch (style) {
            case LANDSCAPE: landscape(); break;
            case CITY: city(); break;
            case WINDOW: window(); break;
            default: waves();
        }
        c.restore();
    }

    private float builtW, builtH;
    private final Path[] shapes = {new Path(), new Path(), new Path(), new Path(), new Path(), new Path()};
    private float[] frost = new float[0];

    /** Oblici koji se ne mijenjaju racunaju se jednom za velicinu ekrana. */
    private void build() {
        if (builtW == w && builtH == h) return;
        builtW = w;
        builtH = h;
        for (Path p : shapes) p.reset();
        if (style == LANDSCAPE) buildLandscape();
        if (style == CITY) buildCity();
        if (style == WINDOW) buildWindow();
    }

    private void fill(int color, float alpha) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * clamp(alpha)));
    }

    private void stroke(int color, float alpha, float width) {
        fill(color, alpha);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(width);
    }

    private final int[] glowColors = new int[8];
    private final Shader[] glows = new Shader[8];

    private void glow(float x, float y, float r, int color, float alpha) { glow(x, y, r, r, color, alpha); }

    private void glow(float x, float y, float rx, float ry, int color, float alpha) {
        int i = 0;
        while (i < 7 && glows[i] != null && glowColors[i] != color) i++;
        if (glows[i] == null || glowColors[i] != color) {
            glows[i] = new RadialGradient(0, 0, 1, color, color & 0xFFFFFF, Shader.TileMode.CLAMP);
            glowColors[i] = color;
        }
        fill(Color.BLACK, alpha);
        paint.setShader(glows[i]);
        c.save();
        c.translate(x, y);
        c.scale(rx, ry);
        c.drawCircle(0, 0, 1, paint);
        c.restore();
        paint.setShader(null);
    }

    private void sunDisc(float x, float y, float r) {
        glow(x, y, r * 4.2f, 0xFFFFC97A, 0.5f * fresh);
        fill(SUN, fresh);
        c.drawCircle(x, y, r, paint);
    }

    private void cloud(float x, float y, float s, int color, float alpha) {
        path.rewind();
        path.setFillType(Path.FillType.WINDING);
        path.addCircle(x - 34 * s, y, 20 * s, Path.Direction.CW);
        path.addCircle(x - 8 * s, y - 14 * s, 28 * s, Path.Direction.CW);
        path.addCircle(x + 26 * s, y - 4 * s, 22 * s, Path.Direction.CW);
        path.addRect(x - 34 * s, y - 4 * s, x + 26 * s, y + 19 * s, Path.Direction.CW);
        fill(color, alpha);
        c.drawPath(path, paint);
    }

    private void clouds(float y) {
        int n = clouds == 0 ? 0 : Math.max(clouds, Math.round(clouds * w / 332));
        for (int i = 0; i < n; i++) {
            float x = mod(i * (w + 120) / n + t * (2 + 3 * rnd(i) + 14 * wind), w + 120) - 60;
            cloud(x, y + rnd(i + 4) * 46 - i % 2 * 26, 1 + rnd(i) * 0.5f, mix(b, Color.WHITE, 0.35f),
                    (umbrella == Forecast.YES ? 0.22f : 0.32f) * fresh);
        }
        if (!fog) return;
        for (int i = 0; i < 4; i++) {
            float mid = y + 40 + i * 48, dx = 24 * sin(t * 0.5f + i * 2);
            glow(w * (0.25f + 0.5f * (i % 2)) + dx, mid, w * 0.6f, 34, Color.WHITE, 0.32f * fresh);
        }
    }

    /** Iza teksta su padavine slabije. */
    private float quiet(float y) { return y < h * 0.72f ? 0.5f : 1; }

    private void rainfall() {
        if (rain <= 0) return;
        int n = Math.round((30 + 70 * rain) * Math.min(1.6f, w * h / (332 * 750f)));
        if (lines.length < n * 4) lines = new float[n * 4];
        float slope = 0.12f + 0.3f * wind - 0.5f * gust, tall = h + 100;
        for (int zone = 0; zone < 2; zone++) {
            int k = 0;
            for (int i = 0; i < n; i++) {
                float z = 0.5f + rnd(i) * 0.5f, y = mod(rnd(i + 99) * tall + t * 620 * z, tall) - 40;
                if (y < h * 0.72f != (zone == 0)) continue;
                float x = mod(rnd(i + 50) * (w + 80) - slope * y, w + 80) - 40;
                lines[k++] = x;
                lines[k++] = y;
                lines[k++] = x - slope * 20 * z;
                lines[k++] = y + 20 * z;
            }
            stroke(0xFFBAD7FF, (zone == 0 ? 0.2f : 0.42f) * fresh, 1.4f);
            c.drawLines(lines, 0, k, paint);
        }
    }

    private void snowfall() {
        if (snow <= 0) return;
        int n = Math.round((wind >= 1 ? 170 : 85) * snow * Math.min(1.6f, w * h / (332 * 750f)));
        for (int i = 0; i < n; i++) {
            float z = 0.35f + rnd(i) * 0.65f;
            float y = mod(rnd(i + 99) * (h + 60) + t * (28 + 50 * z) * (1 + wind), h + 60) - 20;
            float x = mod(rnd(i + 50) * (w + 20) + 12 * sin(t * 1.1f + i) - t * 120 * wind * z + gust * y * 0.3f, w + 20) - 10;
            fill(Color.WHITE, 0.85f * z * quiet(y) * fresh);
            c.drawCircle(x, y, 3.2f * z, paint);
        }
    }

    private void lightning(float x, float y, float size) {
        float f = flash();
        if (f <= 0) return;
        glow(x, y + size / 3, size * 1.8f, 0xFFE9E4FF, 0.4f * f);
        path.rewind();
        path.moveTo(x, y);
        path.lineTo(x - 14, y + size * 0.25f);
        path.lineTo(x + 6, y + size * 0.3f);
        path.lineTo(x - 16, y + size * 0.62f);
        path.lineTo(x + 2, y + size * 0.66f);
        path.lineTo(x - 12, y + size);
        stroke(0xFFFFF3B0, f, 3.2f);
        c.drawPath(path, paint);
    }

    // ---- 1. Pejzaz ----

    private float hill(int i, float x) {
        switch (i) {
            case 0: return h - 160 - 30 * sin(x / 62 + 1) - 14 * sin(x / 27);
            case 1: return h - 110 - 24 * sin(x / 78 + 3) - 8 * sin(x / 30);
            default: return h - 56 - 16 * sin(x / 90 + 0.6f);
        }
    }

    private void buildLandscape() {
        for (int i = 0; i < 3; i++) {
            Path p = shapes[i];
            p.moveTo(-4, h + 400);
            for (float x = -4; x <= w + 8; x += 4) p.lineTo(x, hill(i, x));
            p.lineTo(w + 8, h + 400);
            p.close();
        }
        for (int i = 0; 84 + i * 24 < w; i++) {
            float x = 90 + i * 24 + rnd(i) * 12, y = hill(2, x) + 6, tall = 34 + rnd(i + 7) * 30;
            for (int k = 0; k < 3; k++) {
                float foot = y - tall * k * 0.27f, half = tall * (0.3f - 0.07f * k), top = foot - tall * 0.46f;
                triangle(shapes[3], x, top, half, foot);
                triangle(shapes[4], x, top, half * 0.45f, foot - tall * 0.25f);
            }
        }
    }

    private static void triangle(Path p, float x, float top, float half, float foot) {
        p.moveTo(x - half, foot);
        p.lineTo(x, top);
        p.lineTo(x + half, foot);
        p.close();
    }

    private void landscape() {
        if (sun) {
            sunDisc(w * 0.68f, h - 158, 40);
            birds();
        }
        clouds(h - 250);
        lightning(w * 0.75f, h - 300, 140);
        boolean white = snow > 0;
        int[] color = {mix(a, b, 0.75f), mix(a, b, 0.35f), mix(a, Color.BLACK, 0.35f)};
        float[] cover = {0.42f, 0.55f, 0.7f};
        for (int i = 0; i < 3; i++) {
            fill(white ? mix(color[i], 0xFFE6E8FA, cover[i] * fresh) : color[i], 1);
            if (i == 2) { // borovi stoje iza najblizeg brda
                fill(mix(a, Color.BLACK, 0.5f), 1);
                c.drawPath(shapes[3], paint);
                if (white) {
                    fill(Color.WHITE, 0.9f * fresh);
                    c.drawPath(shapes[4], paint);
                }
                fill(white ? mix(color[i], 0xFFE6E8FA, cover[i] * fresh) : color[i], 1);
            }
            c.drawPath(shapes[i], paint);
        }
        rainfall();
        snowfall();
    }

    private void birds() {
        path.rewind();
        for (int i = 0; i < 4; i++) {
            float x = mod(40 + i * 26 + t * 16, w + 160) - 80, y = h - 232 + i % 2 * 15 + i * 4;
            float s = 5 + 3 * sin(t * 7 + i);
            path.moveTo(x - 8, y - s + 4);
            path.quadTo(x - 3, y - 2, x, y + 3);
            path.quadTo(x + 3, y - 2, x + 8, y - s + 4);
        }
        stroke(mix(a, Color.BLACK, 0.5f), fresh, 2);
        c.drawPath(path, paint);
    }

    // ---- 2. Grad ----

    /** Visina ulice; ispod je mjesto za natpis izvora. */
    private static final int GROUND = 70;

    /** 0 i 1 zgrade, 2 i 3 upaljeni prozori, 4 i 5 snijeg na krovovima. */
    private void buildCity() {
        for (int row = 0; row < 2; row++) {
            float x = -10;
            for (int i = 0; x < w; i++) {
                float s = row * 40 + i, wide = 30 + rnd(s) * 26;
                float tall = (row == 1 ? 74 : 116) + rnd(s + 5) * (row == 1 ? 62 : 80), top = h - GROUND - tall;
                shapes[row].addRect(x, top, x + wide + (row == 0 ? 0.5f : 0), h - GROUND + 4, Path.Direction.CW);
                if (rnd(s + 8) > 0.6f) {
                    shapes[row].addRect(x + wide / 2 - 1, top - 16, x + wide / 2 + 1.5f, top, Path.Direction.CW);
                }
                box.set(x - 1, top - 4, x + wide + 1, top + 3);
                shapes[4 + row].addRoundRect(box, 3.5f, 3.5f, Path.Direction.CW);
                for (float wy = top + 12; wy < h - GROUND - 14; wy += 15) {
                    for (float wx = x + 7; wx < x + wide - 8; wx += 11) {
                        if (rnd(wx * 3.1f + (h - wy) * 7.7f + row) < (row == 1 ? 0.45f : 0.22f)) {
                            shapes[2 + row].addRect(wx, wy, wx + 5, wy + 7, Path.Direction.CW);
                        }
                    }
                }
                x += wide + (row == 1 ? 3 : 0);
            }
        }
    }

    private void city() {
        if (sun) sunDisc(w * 0.27f, h - 190, 36);
        clouds(h - 268);
        lightning(w * 0.72f, h - 310, 140);
        fill(sun ? mix(a, b, 0.5f) : mix(a, Color.WHITE, 0.16f), 1);
        c.drawPath(shapes[0], paint);
        if (snow > 0) { // daleki krovovi su iza teksta, pa im je snijeg jedva vidljiv
            fill(0xFFF1F1FC, 0.28f * fresh);
            c.drawPath(shapes[4], paint);
        }
        fill(GOLD, 0.3f);
        c.drawPath(shapes[2], paint);
        fill(mix(a, Color.BLACK, 0.35f), 1);
        c.drawPath(shapes[1], paint);
        fill(GOLD, sun ? 0.5f : 0.85f);
        c.drawPath(shapes[3], paint);
        boolean white = snow > 0;
        if (white) {
            fill(0xFFF1F1FC, 0.95f * fresh);
            c.drawPath(shapes[5], paint);
        }
        int ground = mix(a, Color.BLACK, 0.6f);
        fill(white ? mix(ground, 0xFFE6E8FA, 0.8f * fresh) : ground, 1);
        c.drawRect(0, h - GROUND - 2, w, h + 400, paint);
        if (rain > 0) { // odsjaj prozora na mokroj ulici
            fill(GOLD, 0.15f * fresh);
            for (int i = 0; 20 + i * 38 < w; i++) {
                c.drawRect(20 + i * 38, h - GROUND + 4, 25 + i * 38, h - GROUND + 38 - rnd(i) * 14, paint);
            }
        }
        if (lights) garland();
        if (walk >= 0) walker(white);
        rainfall();
        snowfall();
    }

    private static final int[] BULBS = {0xFFFF6B6B, 0xFFFFD37A, 0xFF7CE0A3, 0xFF8CC8FF};

    private void garland() {
        float y = h - GROUND - 52, wide = 74;
        for (int i = 0; i * wide - 20 < w; i++) {
            float x = i * wide - 20;
            path.reset();
            path.moveTo(x, y);
            path.quadTo(x + wide / 2, y + 26, x + wide, y);
            stroke(Color.WHITE, 0.35f, 1.2f);
            c.drawPath(path, paint);
            for (int j = 0; j < 5; j++) {
                float k = (j + 0.5f) / 5, by = y + 52 * k * (1 - k) + 3;
                int color = BULBS[(i * 5 + j) % 4];
                float on = 0.7f + 0.3f * sin(t * 2.2f + (i * 5 + j) * 1.7f);
                fill(color, 0.22f * on);
                c.drawCircle(x + wide * k, by, 7, paint);
                fill(color, on);
                c.drawCircle(x + wide * k, by, 2.8f, paint);
            }
        }
    }

    /** Prolaznik nosi ono sto odgovor kaze: otvoren kisobran, sklopljen ili nista. */
    private void walker(boolean white) {
        float x = mod(w * walk + t * 24, w + 80) - 40, y = h - GROUND + 12, step = sin(t * 9);
        int body = white ? 0xFF231B4D : 0xFFF8F2FF;
        c.save();
        c.translate(x, y);
        if (wind >= 1) c.rotate(12); // probija se kroz mecavu
        stroke(body, 1, 4);
        c.drawLine(0, -14, 6 * step, 0, paint);
        c.drawLine(0, -14, -6 * step, 0, paint);
        c.drawLine(0, -14, 0, -30, paint);
        fill(body, 1);
        c.drawCircle(0, -38, 5.5f, paint);
        if (umbrella == Forecast.YES) {
            stroke(body, 1, 2);
            c.drawLine(0, -26, 8, -30, paint);
            c.drawLine(8, -30, 8, -62, paint);
            fill(YELLOW, 1);
            box.set(-14, -68, 26, -28);
            c.drawArc(box, 180, 180, true, paint);
        } else if (umbrella == Forecast.MAYBE) {
            stroke(YELLOW, 1, 3.5f);
            c.drawLine(7, -24, 9, -5, paint);
        }
        c.restore();
    }

    // ---- 3. Kroz prozor ----

    private static final int[] LIGHTS = {0xFFFFC97A, 0xFFFF8FA3, 0xFF9EC5FF, 0xFFFFE3A8};
    private static final Shader TRAIL =
            new LinearGradient(0, -130, 0, 0, 0x00FFFFFF, 0x3AFFFFFF, Shader.TileMode.CLAMP);

    /** 0 kapi, 1 odsjaj na njima, a mraz su linije. */
    private void buildWindow() {
        int n = Math.round(85 * Math.min(1.6f, w * h / (332 * 750f)));
        for (int i = 0; i < n; i++) {
            float x = rnd(i) * w, y = rnd(i + 300) * (h + 30), r = 1.5f + rnd(i + 600) * 3.6f;
            box.set(x - r * 0.85f, y - r, x + r * 0.85f, y + r);
            shapes[0].addOval(box, Path.Direction.CW);
            shapes[1].addCircle(x - r * 0.3f, y - r * 0.35f, r * 0.24f, Path.Direction.CW);
        }
        count = 0;
        float low = h + 40;
        frost = new float[4 * 1200];
        fern(w, low, -2.5f, 180, 4);
        fern(w, low, -1.95f, 170, 4);
        fern(w, low, -2.95f, 170, 4);
        fern(0, low, -0.5f, 130, 4);
        fern(0, low, -1.1f, 130, 4);
        fern(w, 0, 2.5f, 75, 3);
        fern(0, 0, 0.6f, 75, 3);
        frost = Arrays.copyOf(frost, count);
    }

    private int count;

    private void fern(float x, float y, float angle, float size, int depth) {
        if (depth < 2 || size < 4 || count + 4 > frost.length) return;
        float x2 = x + (float) Math.cos(angle) * size, y2 = y + sin(angle) * size;
        frost[count++] = x;
        frost[count++] = y;
        frost[count++] = x2;
        frost[count++] = y2;
        for (int k = 1; k <= 5; k++) {
            float px = x + (x2 - x) * k / 5.5f, py = y + (y2 - y) * k / 5.5f, next = size * 0.42f * (1.15f - k / 7f);
            fern(px, py, angle + 0.95f, next, depth - 1);
            fern(px, py, angle - 0.95f, next, depth - 1);
        }
    }

    private void window() {
        for (int i = 0; i < 14; i++) {
            float x = rnd(i + 20) * w + 5 * sin(t * 0.8f + i), y = h - 270 + rnd(i + 40) * 290, r = 22 + rnd(i) * 36;
            glow(x, y, r, LIGHTS[i % 4], 0.36f);
            fill(Color.WHITE, 0.08f);
            c.drawCircle(x, y, r * 0.55f, paint);
        }
        if (sun) {
            for (int i = 0; i < 4; i++) {
                float o = i * w * 0.32f - 60;
                path.rewind();
                path.moveTo(w - o + 40, 0);
                path.lineTo(w - o + 105, 0);
                path.lineTo(w - o - 215, h + 60);
                path.lineTo(w - o - 320, h + 60);
                path.close();
                fill(0xFFFFE3A8, (0.08f + 0.04f * sin(t * 0.9f + i * 1.4f)) * fresh);
                c.drawPath(path, paint);
            }
            for (int i = 0; i < 26; i++) { // prasina na suncu
                fill(0xFFFFF1CC, (0.3f + 0.3f * sin(t * 1.7f + i)) * fresh);
                c.drawCircle(rnd(i) * w + 8 * sin(t * 0.6f + i), mod(rnd(i + 9) * h - t * (6 + 8 * rnd(i + 3)), h), 1.5f, paint);
            }
        }
        if (clouds > 2 && rain == 0 && snow == 0) clouds(h - 250);
        float f = flash();
        if (f > 0) {
            fill(0xFFE6E1FF, 0.16f * f);
            c.drawRect(0, 0, w, h + 400, paint);
        }
        if (rain > 0) {
            fill(Color.WHITE, 0.2f * fresh);
            c.drawPath(shapes[0], paint);
            fill(Color.WHITE, 0.6f * fresh);
            c.drawPath(shapes[1], paint);
            int n = 3 + Math.round(8 * rain);
            for (int i = 0; i < n; i++) {
                float k = mod(rnd(i + 70) + t * (0.1f + 0.12f * rnd(i + 90)), 1);
                float y = (k + 0.03f * sin(k * TAU * 3)) * (h + 160) - 40, x = 12 + rnd(i + 80) * (w - 24) + 2 * sin(y / 40);
                c.save();
                c.translate(x, y);
                fill(Color.BLACK, fresh);
                paint.setShader(TRAIL);
                c.drawRect(-2.5f, -130, 2.5f, 0, paint);
                fill(Color.WHITE, 0.32f * fresh);
                box.set(-5.5f, -6.5f, 5.5f, 6.5f);
                c.drawOval(box, paint);
                fill(Color.WHITE, 0.8f * fresh);
                c.drawCircle(-2, -2.3f, 1.5f, paint);
                c.restore();
            }
        }
        if (snow > 0) {
            snowfall();
            glow(w, h, 220, 0xFFEAF4FF, 0.3f * fresh);
            glow(0, h, 160, 0xFFEAF4FF, 0.2f * fresh);
            stroke(0xFFEAF4FF, 0.5f * fresh, 1.1f);
            c.drawLines(frost, paint);
        }
    }

    // ---- 4. Talasi ----

    private void waves() {
        if (sun) {
            for (int i = 4; i > 0; i--) {
                fill(SUN, 0.1f * fresh);
                c.drawCircle(w * 0.71f, h - 178, 32 + i * 20 + 3 * sin(t * 1.2f + i), paint);
            }
            fill(SUN, fresh);
            c.drawCircle(w * 0.71f, h - 178, 36, paint);
        }
        if (clouds > 0) clouds(h - 285);
        float high = storm ? 34 : 13 + 12 * rain + 12 * wind, speed = 0.7f + 1.2f * rain + 1.2f * wind;
        int crest = snow > 0 ? mix(b, 0xFFE6E8FA, 0.5f * fresh) : mix(b, Color.WHITE, 0.2f);
        for (int i = 0; i < 6; i++) {
            float y = h - 205 + i * 40, phase = t * speed * (i % 2 == 0 ? 1 : -1);
            path.rewind();
            path.moveTo(-4, h + 400);
            for (float x = -4; x <= w + 8; x += 6) {
                path.lineTo(x, y + high * sin(x / (storm ? 50 : 74) + i * 1.3f + phase) + high * 0.35f * sin(x / 31 + i - phase));
            }
            path.lineTo(w + 8, h + 400);
            path.close();
            fill(mix(crest, mix(a, Color.BLACK, 0.35f), (i + 1) / 6f), 0.86f);
            c.drawPath(path, paint);
        }
        lightning(w * 0.72f, h - 330, 130);
        if (rain > 0) {
            int n = Math.round(10 + 20 * rain);
            for (int i = 0; i < n; i++) {
                float k = mod(rnd(i) + t * (0.6f + 0.3f * rnd(i + 5)), 1), x = rnd(i + 30) * w, end = h - 185 + rnd(i + 60) * 190;
                if (k < 0.8f) {
                    float y = k * 1.25f * end;
                    stroke(0xFFD5DEFF, 0.55f * quiet(y) * fresh, 2.4f);
                    c.drawLine(x, y - 13, x, y, paint);
                } else { // krug na vodi
                    float q = (k - 0.8f) / 0.2f;
                    stroke(Color.WHITE, 0.6f * (1 - q) * fresh, 1.6f);
                    box.set(x - 24 * q, end - 7 * q, x + 24 * q, end + 7 * q);
                    c.drawOval(box, paint);
                }
            }
        }
        snowfall();
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
