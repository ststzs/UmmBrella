package ba.kisobran.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Slika u obavjestenju. Mjere su u dp za karticu 312 x 124, a sve sto se krece vraca se na pocetak
 * poslije jednog kruga (p od 0 do 1), da se slicice mogu ponavljati bez skoka.
 */
final class Card {
    enum Kind { DAY, CHANGE, EVENING, FORGET, PLACES, WIND }

    static final int W = 312, H = 124, MOST = 4;
    private static final int FRAMES = 20, FRAME_MS = 110;
    private static final float TAU = (float) (Math.PI * 2);
    private static final int WHITE = Color.WHITE, YELLOW = 0xFFFFC53D;

    /** Jedno mjesto i njegova prognoza, u temi i ikonicama tog mjesta. */
    static final class Spot {
        final String name;
        final Forecast f;
        final int theme, icons;

        Spot(String name, Forecast f, int theme, int icons) {
            this.name = name;
            this.f = f;
            this.theme = theme;
            this.icons = icons;
        }
    }

    private final Context context;
    private final Kind kind;
    private final List<Spot> spots;
    private final Spot spot;
    private final String lang;
    private final boolean rtl;
    private final int font;
    /** Koliko je sati u tom mjestu, npr. 14:10. */
    private final String clock;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    private Canvas c;
    private float p;

    Card(Context context, Kind kind, List<Spot> spots, String clock) {
        this.context = context;
        this.kind = kind;
        this.spots = spots;
        this.clock = clock;
        spot = spots.get(0);
        lang = Reminder.lang(context);
        rtl = lang.equals("ar");
        font = Font.valid(Reminder.prefs(context).getInt("font", 0), lang);
    }

    // ---- Slike ----

    Bitmap still(float scale) { return frame(scale, 0.12f); }

    private Bitmap frame(float scale, float part) {
        Bitmap b = Bitmap.createBitmap(Math.round(W * scale), Math.round(H * scale), Bitmap.Config.ARGB_8888);
        b.setHasAlpha(false);
        c = new Canvas(b);
        c.scale(scale, scale);
        p = part;
        draw();
        return b;
    }

    /** Isto to u pokretu; prva slicica je ista kao mirna slika. */
    @SuppressWarnings("deprecation")
    byte[] moving(float scale) {
        List<byte[]> all = new ArrayList<>();
        int w = 0, h = 0;
        for (int i = 0; i < FRAMES; i++) {
            Bitmap b = frame(scale, (0.12f + (float) i / FRAMES) % 1);
            w = b.getWidth();
            h = b.getHeight();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.WEBP, 85, out);
            b.recycle();
            all.add(out.toByteArray());
        }
        return Webp.animate(all, w, h, FRAME_MS);
    }

    /** Lik na maloj podlozi, za zatvoreno obavjestenje. */
    Bitmap thumb(int size) {
        Bitmap flat = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        c = new Canvas(flat);
        c.scale(size / 48f, size / 48f);
        p = 0.12f;
        int[] colors = colors();
        paint.setShader(new LinearGradient(0, 0, 0, 48, colors[0], colors[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 48, 48, paint);
        paint.setShader(null);
        character(main(), 3, 3, 42, 0, 0);
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Paint round = new Paint(Paint.ANTI_ALIAS_FLAG);
        round.setShader(new BitmapShader(flat, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        new Canvas(out).drawRoundRect(new RectF(0, 0, size, size), size * 0.28f, size * 0.28f, round);
        flat.recycle();
        return out;
    }

    // ---- Kartice ----

    private int[] colors() {
        switch (kind) {
            case EVENING: return new int[]{0xFF0B1030, 0xFF2D2A6B};
            case FORGET: return new int[]{0xFF6D1B5A, 0xFFC44A2C};
            case WIND: return new int[]{0xFF16324F, 0xFF3E5C8A};
            case CHANGE: return Palette.COLORS[spot.theme][Forecast.MAYBE];
            default: return Palette.COLORS[spot.theme][spot.f.answer];
        }
    }

    private void draw() {
        if (kind == Kind.PLACES) {
            places();
            return;
        }
        int[] colors = colors();
        paint.setShader(new LinearGradient(0, 0, W * 0.6f, H, colors[0], colors[1], Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, paint);
        paint.setShader(null);
        switch (kind) {
            case DAY: day(colors); break;
            case CHANGE: change(colors); break;
            case EVENING: evening(); break;
            case FORGET: forget(); break;
            default: wind();
        }
    }

    private void day(int[] colors) {
        Forecast f = spot.f;
        city(Scene.mix(colors[0], Color.BLACK, 0.15f), 0, 3);
        weather(1);
        character(main(), 10, 8, 96, 3 * wave(1), -2.5f + 2.5f * wave(2));
        String[] parts = f.weather(lang).split(" · ", 2);
        if (f.hours == null) { // sacuvana prognoza nema sate
            words(parts[0], 122, 60, 20, true, 178);
            if (parts.length > 1) words(parts[1], 122, 82, 15, false, 178);
            return;
        }
        String chance = f.maxProb + "%";
        words(parts[parts.length - 1], 122, 32, 19, true, 134);
        fill(WHITE, 0.85f);
        type(11.5f, true);
        put(chance, 300, 32, Paint.Align.RIGHT, 40);
        // Petnaest sati, pomjereno tako da se kisa uvijek vidi.
        int first = f.answer == Forecast.NO ? 7 : Math.max(0, Math.min(9, Math.min(7, f.fromHour)));
        if (f.answer != Forecast.NO && f.toHour > first + 15) first = Math.min(9, f.toHour - 15);
        float left = rtl ? 14 : 122; // vrijeme uvijek tece slijeva nadesno, kao u aplikaciji
        for (int i = 0; i < 15; i++) {
            int at = f.at(first + i);
            if (at < 0) continue;
            int level = f.hours.level(at);
            float tall = Math.max(4, f.hours.prob[at] * 0.42f), x = left + i * 12;
            fill(level == Forecast.YES ? HourBars.SURE : level == Forecast.MAYBE ? HourBars.PERHAPS : WHITE, level == Forecast.NO ? 0.32f : 1);
            box.set(x, 92 - tall, x + 8, 92);
            c.drawRoundRect(box, 3.5f, 3.5f, paint);
            if (i % 4 != 0 && i != 14 || i == 12) continue;
            fill(WHITE, 0.8f);
            type(9.5f, true);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText("" + (first + i), x + 4, 107, paint);
        }
    }

    private void change(int[] colors) {
        city(Scene.mix(colors[0], Color.BLACK, 0.3f), 0, 8);
        float a = 40, b = 272, at = 0.34f + 0.05f * wave(1);
        stroke(WHITE, 0.28f, 5);
        c.drawLine(a, 96, b, 96, paint);
        stroke(HourBars.SURE, 1, 5);
        c.drawLine(mirror(a), 96, mirror(a + (b - a) * at), 96, paint);
        fill(WHITE, 1);
        c.drawCircle(mirror(a), 96, 6, paint);
        c.drawCircle(mirror(b), 96, 7, paint);
        fill(HourBars.SURE, 1);
        c.drawCircle(mirror(b), 96, 5, paint);
        fill(WHITE, 0.9f);
        type(11, true);
        put(clock, 40, 116, Paint.Align.CENTER, 60);
        put(String.format(Locale.ROOT, "%02d:00", spot.f.fromHour), 272, 116, Paint.Align.CENTER, 60);
        character(cloud(), a + (b - a) * at - 41, 8, 82, 3 * wave(1), 0);
        character(target(), 236, 18, 70, p > 0.7f && p < 0.95f ? 7 * (float) Math.sin((p - 0.7f) / 0.25f * TAU * 2) : 0, 0);
    }

    private void evening() {
        for (int i = 0; i < 34; i++) {
            fill(WHITE, 0.35f + 0.6f * (0.5f + 0.5f * (float) Math.sin(TAU * (p + rnd(i + 40)))));
            c.drawCircle(6 + 300 * rnd(i), 5 + 30 * rnd(i + 20), 0.7f + 0.9f * rnd(i + 60), paint);
        }
        path.reset(); // mladi mjesec
        path.addCircle(270, 30, 15, Path.Direction.CW);
        Path bite = new Path();
        bite.addCircle(262, 24, 14, Path.Direction.CW);
        path.op(bite, Path.Op.DIFFERENCE);
        c.save();
        if (rtl) c.scale(-1, 1, W / 2f, 0);
        fill(0xFFFFE7A8, 1);
        c.drawPath(path, paint);
        c.restore();
        city(0xFF0A0D2A, 0xFFFFD98A, 12);
        Drawable d = main();
        character(d, 14, 14, 96, 0, 1.5f * wave(1));
        if (d instanceof Face && spot.f.answer == Forecast.YES && !spot.f.longTitle()) {
            for (int i = 0; i < 2; i++) {
                float q = (p + 0.45f * i) % 1;
                fill(WHITE, (float) Math.sin(q * Math.PI));
                type(15 - 4 * i, true);
                put("z", 98 + 9 * i + 7 * q, 42 - 10 * i - 12 * q, Paint.Align.LEFT, 20);
            }
        }
        Forecast f = spot.f;
        String[] parts = f.weather(lang).split(" · ", 2);
        fill(WHITE, 0.78f);
        type(11.5f, true);
        put(Text.get(lang, Text.K.TOMORROW).toUpperCase(Locale.ROOT), 134, 48, Paint.Align.LEFT, 110);
        words(parts[0], 134, 71, 21, true, 166);
        words((parts.length > 1 ? parts[1] + " · " : "") + f.temperature(lang) + (rtl ? " \u2066°C\u2069" : " °C"), 134, 88, 12, false, 166);
    }

    private void forget() {
        fill(YELLOW, 0.85f);
        c.drawCircle(mirror(232), 78, 26, paint);
        city(0xFF4A1140, 0xFFFFD98A, 21);
        fill(0xFF2D0A2C, 1);
        c.drawRect(0, 112, W, H, paint);
        stroke(0xFFF0D9C0, 1, 5);
        for (int y = 74; y < 100; y += 20) c.drawLine(mirror(22), y, mirror(122), y, paint);
        for (int x = 34; x < 120; x += 76) c.drawLine(mirror(x), 94, mirror(x), 113, paint);
        for (int x = 28; x < 120; x += 88) c.drawLine(mirror(x), 72, mirror(x), 94, paint);
        character(sad(), 31, 8, 84, 0, 1.2f * wave(1));
        float x = mirror(236), step = 5.2f * (float) Math.cos(TAU * p * 4); // hoda u mjestu, da nema skoka
        stroke(WHITE, 1, 4);
        c.drawLine(x, 91, x, 103, paint);
        c.drawLine(x, 103, x - step, 113, paint);
        c.drawLine(x, 103, x + step, 113, paint);
        fill(WHITE, 1);
        c.drawCircle(x, 84, 5, paint);
        String hey = Text.get(lang, Text.K.HEY);
        type(13, true);
        float wide = Math.min(110, paint.measureText(hey) + 24), up = p < 0.2f ? 2 * (float) Math.sin(p / 0.2f * Math.PI) : 0;
        fill(WHITE, 1);
        float l = mirror(116), r = mirror(116 + wide);
        box.set(Math.min(l, r), 20 - up, Math.max(l, r), 45 - up);
        c.drawRoundRect(box, 12.5f, 12.5f, paint);
        path.reset();
        path.moveTo(mirror(123), 36 - up);
        path.lineTo(mirror(110), 48 - up);
        path.lineTo(mirror(134), 44 - up);
        path.close();
        c.drawPath(path, paint);
        fill(0xFF6D1B5A, 1);
        put(hey, 116 + wide / 2, 37 - up, Paint.Align.CENTER, wide - 14);
    }

    private void wind() {
        Forecast f = spot.f;
        city(0xFF10243B, 0xFFFFD98A, 30);
        for (int i = 0; i < 4; i++) { // zapuh prodje cijelom sirinom u jednom krugu
            float q = (p + 0.27f * i) % 1, x = -120 + 460 * q, y = new float[]{30, 62, 98, 14}[i], wide = 40 + 16 * i;
            path.reset();
            path.moveTo(x, y);
            path.lineTo(x + wide, y);
            path.cubicTo(x + wide + 12, y, x + wide + 14, y - 13, x + wide + 5, y - 13);
            stroke(0xFFBAE6FD, 0.45f, 3);
            c.drawPath(path, paint);
        }
        weather(0.8f);
        character(main(), 14, 10, 100, f.blizzard() ? 4 * wave(1) : 9 + 5 * wave(2), 0);
        String[] parts = f.weather(lang).split(" · ", 2);
        int gust = (int) Math.round(f.gust());
        if (gust > 0) {
            fill(WHITE, 1);
            words(gust + "", 134, 50, 28, true, 60);
            type(28, true);
            float after = Math.min(60, paint.measureText(gust + "")) + 6;
            words(Text.get(lang, Text.K.GUSTS), 134 + after, 50, 12.5f, false, 166 - after);
            words(parts[parts.length - 1], 134, 71, 13, true, 166);
            fill(WHITE, 0.25f);
            bar(134, 160);
            fill(YELLOW, 1);
            bar(134, 160 * Math.min(1, gust / 100f + 0.015f * wave(3)));
        } else {
            words(parts[0], 134, 56, 20, true, 166);
            if (parts.length > 1) words(parts[1], 134, 78, 14, false, 166);
        }
    }

    private void bar(float x, float wide) {
        float a = mirror(x), b = mirror(x + wide);
        box.set(Math.min(a, b), 82, Math.max(a, b), 89);
        c.drawRoundRect(box, 3.5f, 3.5f, paint);
    }

    /** Mjesta jedno pored drugog, svako u svojim bojama. */
    private void places() {
        // Isto kao podloga obavjestenja nije moguce znati, pa su razmaci tamna boja prvog mjesta.
        c.drawColor(Scene.mix(Palette.COLORS[spot.theme][spot.f.answer][0], Color.BLACK, 0.55f));
        int n = Math.min(MOST, spots.size());
        float wide = (W - 5f * (n - 1)) / n;
        for (int i = 0; i < n; i++) {
            Spot s = spots.get(i);
            float x = i * (wide + 5), mid = x + wide / 2;
            float middle = rtl ? W - mid : mid, side = middle - wide / 2;
            int[] colors = Palette.COLORS[s.theme][s.f.answer];
            paint.setShader(new LinearGradient(0, 0, 0, H, colors[0], colors[1], Shader.TileMode.CLAMP));
            c.drawRect(side, 0, side + wide, H, paint);
            paint.setShader(null);
            fill(WHITE, 0.95f);
            type(11.5f, true);
            put(s.name, mid, 18, Paint.Align.CENTER, wide - 10);
            float turn = 3 * (float) Math.sin(TAU * (p + 0.3f * i));
            character(MainActivity.character(context, s.f, s.icons), mid - 29, 21, 58, turn, 0);
            fill(WHITE, 1);
            type(18, true);
            put(s.f.title(lang), mid, 97, Paint.Align.CENTER, wide - 10);
            String[] parts = s.f.weather(lang).split(" · ", 2);
            fill(WHITE, 0.92f);
            type(10.5f, false);
            put(parts[parts.length - 1], mid, 113, Paint.Align.CENTER, wide - 8);
        }
    }

    // ---- Likovi ----

    private Drawable main() {
        if (kind == Kind.CHANGE) return cloud();
        if (kind == Kind.FORGET) return sad();
        Drawable d = MainActivity.character(context, spot.f, spot.icons);
        if (kind == Kind.EVENING && d instanceof Face && spot.f.answer == Forecast.YES) ((Face) d).asleep = true;
        return d;
    }

    private Drawable cloud() {
        if (spot.icons == 0) return new Face(Face.Kind.MAYBE, true);
        return context.getDrawable(MainActivity.icon(Forecast.MAYBE, spot.icons)).mutate();
    }

    private Drawable target() { return MainActivity.character(context, spot.f, spot.icons); }

    private Drawable sad() {
        if (spot.icons != 0) return context.getDrawable(MainActivity.icon(Forecast.YES, spot.icons)).mutate();
        Face f = new Face(Face.Kind.RAIN, true);
        f.sad = true;
        return f;
    }

    /** Njise se oko tacke pri dnu, trepne jednom u krugu, a kapi se spustaju. */
    private void character(Drawable d, float x, float y, float size, float turn, float up) {
        if (rtl && size > 45 && kind != Kind.PLACES) x = W - x - size;
        else if (rtl && kind == Kind.PLACES) x = W - x - size;
        if (d instanceof Face) ((Face) d).idle(p);
        c.save();
        c.rotate(turn, x + size / 2, y + size * 0.9f);
        c.translate(x, y - up);
        c.scale(size / 212, size / 212);
        d.setBounds(0, 0, 212, 212);
        d.draw(c);
        c.restore();
    }

    // ---- Pozadina ----

    private void city(int color, int window, int seed) {
        float x = -4;
        for (int i = 0; x < W; i++) {
            float wide = 18 + 12 * rnd(seed * 7 + i), tall = 16 + 24 * rnd(seed * 13 + i);
            fill(color, 1);
            c.drawRect(x, H - tall, x + wide, H, paint);
            if (window != 0) {
                fill(window, 0.9f);
                for (float wx = x + 5; wx < x + wide - 6; wx += 7) {
                    for (float wy = H - tall + 6; wy < H - 6; wy += 9) {
                        if (rnd(wx * 3.1f + wy * 7.7f + seed) < 0.42f) c.drawRect(wx, wy, wx + 3, wy + 4.5f, paint);
                    }
                }
            }
            x += wide + 1;
        }
    }

    /** Kisa ili snijeg; svaka kap prodje cijelu visinu cijeli broj puta u krugu. */
    private void weather(float strength) {
        Forecast f = spot.f;
        if (f.answer == Forecast.NO) return;
        boolean snow = f.snow || f.blizzard();
        int n = Math.round((f.answer == Forecast.YES ? 26 : 13) * strength);
        float slope = kind == Kind.WIND ? 0.7f : 0.2f;
        for (int i = 0; i < n; i++) {
            float q = (rnd(i + 80) + p * (snow ? 1 : 2 + i % 2)) % 1, y = -14 + (H + 28) * q;
            float x = -10 + (W + 60) * rnd(i) - slope * y + (snow ? 4 * (float) Math.sin(TAU * (p + rnd(i + 9))) : 0);
            if (snow) {
                fill(WHITE, 0.7f);
                c.drawCircle(x, y, 1 + 1.2f * rnd(i + 30), paint);
            } else {
                stroke(WHITE, 0.3f, 1.2f);
                c.drawLine(x, y, x - slope * 11, y + 11, paint);
            }
        }
    }

    // ---- Pomocno ----

    private float wave(int times) { return (float) Math.sin(TAU * p * times); }

    private static float rnd(float n) {
        double x = Math.sin(n * 127.1 + 311.7) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    private float mirror(float x) { return rtl ? W - x : x; }

    private void words(String s, float x, float y, float size, boolean bold, float wide) {
        fill(WHITE, bold ? 1 : 0.9f);
        type(size, bold);
        put(s, x, y, Paint.Align.LEFT, wide);
    }

    private void type(float size, boolean bold) {
        Typeface t = Font.get(context.getAssets(), font, bold);
        paint.setTypeface(t);
        paint.setTextSize(size);
    }

    /** Slova se smanje ako rijec ne staje. */
    private void put(String s, float x, float y, Paint.Align align, float wide) {
        float need = paint.measureText(s);
        if (need > wide) paint.setTextSize(paint.getTextSize() * wide / need * 0.98f);
        paint.setTextAlign(align == Paint.Align.CENTER || !rtl ? align
                : align == Paint.Align.LEFT ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(s, mirror(x), y, paint);
    }

    private void fill(int color, float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * Face.clamp(alpha)));
    }

    private void stroke(int color, float alpha, float width) {
        fill(color, alpha);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }
}
