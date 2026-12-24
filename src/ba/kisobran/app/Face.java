package ba.kisobran.app;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Likovi koji kratko nesto urade: sunce spusti naocale, oblak se naljuti i slicno.
 * Zadnji kadar je isti kao obicna ikonica ic_char_*, pa se poslije animacije vraca ona.
 * Koordinate su iste kao u tim ikonicama (212 x 212, pomjereno za 6).
 */
final class Face extends Drawable {
    enum Kind { SUN, CLOUD, MAYBE, RAIN, SNOW, THUNDER, BLIZZARD, GALE }

    private static final int DARK = 0xFF1F2937, WHITE = 0xFFF1F5F9, YELLOW = 0xFFFFC53D, SKY = 0xFFBAE6FD, SNOW_WHITE = 0xFFFFFFFF;

    private final Kind kind;
    /** Kraci izraz, pri prelasku na drugo mjesto. */
    private final boolean quick;
    private float t;
    private Canvas c;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF box = new RectF();
    /** Providnost onoga sto se upravo crta. */
    private float alpha = 1;

    Face(Kind kind, boolean quick) {
        this.kind = kind;
        this.quick = quick;
    }

    /** Trajanje u sekundama. */
    static float length(boolean faces, boolean quick) { return faces ? quick ? 1.3f : 2.5f : quick ? 0.6f : 1.3f; }

    /** Praznicna kapa. */
    boolean hat;
    /** Smijeh kad ga korisnik dodirne, od 0 do 1. */
    private float laugh;

    /** Mirna ikonica, ista kao ic_char_*. */
    Face rest() {
        blow(new Drift.Lean(), 0, 0);
        return this;
    }

    /** Dok govori: otvorenost usta od 0 do 1, i treptanje. */
    private float mouth, lids = 1;

    /** Za obavjestenja: uvece spava, a zaboravljen je tuzan. */
    boolean asleep, sad;
    private float drip, tear;

    /** Mirna ikonica u krugu od 0 do 1: trepne jednom, a kapi se spuste i vrate. */
    void idle(float part) {
        mouth = 0;
        lids = asleep || part > 0.8f && part < 0.88f ? 0 : 1;
        drip = 5 - 5 * (float) Math.cos(part * Math.PI * 4);
        tear = part;
        blow(new Drift.Lean(), 0, 0);
    }

    /** Mirna ikonica koja izgovara; sa 0 i otvorenim ocima ista je kao rest(). */
    void speak(float open, float seconds) {
        mouth = open;
        lids = seconds % 3.4f > 3.2f ? 0 : 1;
        blow(new Drift.Lean(), 0, 0);
    }

    /** Usta od starog osmijeha (ili ljutog luka) do otvorenih; grow je koliko se donja usna spusti. */
    private void mouth(float width, float x0, float y0, float x1, float y1, float x2, float y2, float grow) {
        if (mouth < 0.03f) {
            curve(width, x0, y0, x1, y1, x2, y2);
            return;
        }
        float in = 2 * mouth, upper = y1 < y0 ? y1 : mix(y1, y0 + 1, clamp(1.8f * mouth));
        path.reset();
        path.moveTo(x0 + in, y0);
        path.quadTo(x1, upper, x2 - in, y2);
        path.quadTo(x1, y1 + grow * mouth, x0 + in, y0);
        path.close();
        lips(width, x1, (y0 + y1 + grow * mouth) / 2, (x2 - x0) / 2);
    }

    private void lips(float width, float x, float y, float half) {
        fill(DARK);
        c.drawPath(path, paint);
        if (mouth > 0.3f) { // jezik
            c.save();
            c.clipPath(path);
            alpha = clamp(3 * (mouth - 0.3f));
            fill(0xFFFF7A7A);
            oval(x, y + 3, 0.62f * half, 4.5f);
            alpha = 1;
            c.restore();
        }
        stroke(width, DARK);
        c.drawPath(path, paint);
    }

    static final float POKE = 1.2f;

    /** Dodir: oblak se zagolica, kisobran se nasmije dok se vrti, a sunce namigne. */
    void poke(float seconds) {
        if (kind == Kind.SUN) {
            at(seconds * length(true, true) / POKE);
            return;
        }
        blow(new Drift.Lean(), 0, seconds);
        laugh = hold(0.02f, 1, 0.12f);
        if (kind == Kind.CLOUD || kind == Kind.MAYBE || kind == Kind.BLIZZARD) {
            bend = 0.42f * (float) Math.sin(seconds * 26) * (1 - clamp(seconds / POKE));
        }
    }

    /** Pokret cijele ikonice na dodir, za sve stilove. */
    static void poke(View v, Kind kind, boolean faces, float t, float unit) {
        still(v);
        float left = 1 - clamp(t / POKE);
        if (kind == Kind.SUN) {
            float s = 1 + 0.1f * (float) Math.sin(Math.PI * clamp(t / 0.5f));
            v.setScaleX(s);
            v.setScaleY(s);
            if (!faces) v.setRotation(360 * out(t / POKE)); // zraci su simetricni
        } else if (kind == Kind.CLOUD || kind == Kind.BLIZZARD || (kind == Kind.MAYBE && faces)) {
            v.setTranslationX(5 * left * (float) Math.sin(t * 30) * unit);
            v.setRotation(4 * left * (float) Math.sin(t * 26));
        } else {
            v.setScaleX((float) Math.cos(4 * Math.PI * out(t / POKE)));
            v.setTranslationY(-14 * (float) Math.sin(Math.PI * clamp(t / 0.7f)) * unit);
        }
    }

    void at(float seconds) {
        t = seconds;
        invalidateSelf();
    }

    // ---- Kretanje cijele ikonice, za sve stilove ----

    /** unit je velicina jedne jedinice crteza u pikselima; dir je strana sa koje mjesto dolazi. */
    static void place(View v, Kind kind, boolean faces, boolean quick, int dir, float t, float unit) {
        float x = 0, y = 0, sx = 1, sy = 1, r = 0;
        float in = quick ? t / 0.5f : t / 0.7f;
        switch (kind) {
            case SUN:
                sx = sy = quick ? 0.75f + 0.25f * back(in) : 0.5f + 0.5f * back(in);
                if (!quick) y = 50 * (1 - back(in));
                if (quick || !faces) r = (quick ? dir * 80 : -90) * (1 - out(quick ? in : t / 1.2f));
                break;
            case MAYBE:
                if (!faces) { // skupljen kisobran se zanjise
                    float swing = quick ? 0.6f : 1.3f;
                    r = (quick ? dir * 14 : 20) * (float) Math.sin(t / swing * 3 * Math.PI) * (1 - clamp(t / swing));
                    sx = sy = 0.7f + 0.3f * back(in);
                    break;
                } // oblak ulazi kao i ostali oblaci
            case CLOUD:
                x = (quick ? dir * 110 : -150) * (1 - back(in));
                break;
            case BLIZZARD:
                x = (quick ? dir * 130 : -150) * (1 - back(in));
                if (!faces && t > 0.5f && t < 1.1f) x += 5 * (float) Math.sin(t * 50) * (1.1f - t);
                break;
            default:
                sx = quick ? 0.55f + 0.45f * back(in) : 0.3f + 0.7f * back(in);
                sy = quick ? 0.85f + 0.15f * back(in) : 0.8f + 0.2f * back(in);
        }
        v.setTranslationX(x * unit);
        v.setTranslationY(y * unit);
        v.setScaleX(sx);
        v.setScaleY(sy);
        v.setRotation(r);
        v.setAlpha(quick ? 1 : clamp(t / 0.2f));
    }

    static void still(View v) {
        v.setTranslationX(0);
        v.setTranslationY(0);
        v.setScaleX(1);
        v.setScaleY(1);
        v.setRotation(0);
        v.setAlpha(1);
    }

    static float clamp(float x) { return Math.max(0, Math.min(1, x)); }

    static float out(float x) {
        float y = 1 - clamp(x);
        return 1 - y * y * y;
    }

    /** Malo prebaci cilj, pa se vrati. */
    static float back(float x) {
        float y = clamp(x) - 1;
        return 1 + 2.4f * y * y * y + 1.4f * y * y;
    }

    private float ramp(float from, float length) {
        float x = clamp((t - from) / length);
        return x * x * (3 - 2 * x);
    }

    /** 0, pa 1 izmedju from i to, pa opet 0. */
    private float hold(float from, float to, float soft) { return ramp(from, soft) * (1 - ramp(to, soft)); }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }

    // ---- Pod prstom ----

    private boolean blown;
    private float bend, flip, roll;

    /** Vjetar pri povlacenju. Bez vjetra (sve 0) crtez je isti kao obicna ikonica. */
    void blow(Drift.Lean l, float at, float seconds) {
        blown = true;
        bend = l.bend;
        flip = l.flip;
        roll = at;
        t = seconds;
        invalidateSelf();
    }

    /** Put ikonice preko ekrana; at je u sirinama ekrana, a kind je null za ikonice bez prognoze. */
    static void drift(View v, Kind kind, boolean faces, Drift.Lean l, float at, float width, float dp) {
        still(v);
        v.setTranslationX(at * width * 0.92f);
        if (kind == null) return;
        boolean sun = kind == Kind.SUN, cloud = kind == Kind.CLOUD || kind == Kind.BLIZZARD || (kind == Kind.MAYBE && faces);
        v.setTranslationY(-Math.abs(at) * (sun ? -26 : cloud ? 18 : 70) * dp);
        if (faces) return; // lik se savija sam
        float a = Math.min(1.2f, Math.abs(l.bend));
        v.setRotation(sun ? at * 150 : cloud ? -10 * l.bend : -28 * l.bend);
        if (cloud) {
            v.setScaleX(1 + 0.15f * a);
            v.setScaleY(1 - 0.1f * a);
        }
    }

    /** Kisobran i izvrnut kisobran, lijeva polovina: vrh, pa po tri tacke za luk do ruba i dva do sredine. */
    private static final float[] DOME = {100, 34, 56, 34, 24, 68, 22, 110, 33, 99, 48, 99, 60, 110, 71, 98, 89, 98, 100, 110},
            BOWL = {100, 52, 72, 52, 40, 48, 12, 30, 24, 42, 40, 62, 50, 86, 64, 88, 86, 98, 100, 116};

    private void blownUmbrella() {
        float a = Math.min(1.2f, Math.abs(bend));
        boolean storm = kind == Kind.THUNDER, cold = kind == Kind.SNOW, gale = kind == Kind.GALE;
        if (gale) { // vjetar ga izvrne, pa takav i ostane
            if (blown) flip = 1;
            else {
                flip = back((t - (quick ? 0.35f : 0.9f)) / 0.35f);
                if (t < (quick ? 0.35f : 0.9f)) flip = 0;
                bend = 0.5f * (quick ? hold(0.1f, 0.6f, 0.15f) : hold(0.4f, 1.5f, 0.3f)) * (float) Math.sin(t * 9);
            }
        }
        if (storm) {
            c.save();
            c.translate(-26 * bend, 6 * a);
            fill(0xFFFDE047);
            bolt(30);
            bolt(170);
            c.restore();
        }
        float[][] at = storm ? new float[0][] : cold ? new float[][]{{33, 36, 14}, {167, 36, 14}, {13, 74, 9}, {187, 74, 9}}
                : gale ? new float[][]{{58, 2, 9}, {142, 2, 9}, {14, 84, 7}, {186, 84, 7}}
                : new float[][]{{34, 24.8f, 9.9f}, {166, 24.8f, 9.9f}, {12, 62.4f, 7.2f}, {188, 62.4f, 7.2f}};
        for (int i = 0; i < at.length && !asleep && !sad; i++) {
            float x = at[i][0] - bend * (26 + 4 * i), y = at[i][1] + 6 * a + drip;
            if (cold) flake(x, y, at[i][2], -80 * bend, 0xFFE0F2FE);
            else slanted(x, y, at[i][2], i < 2 ? 0xFF7DD3FC : SKY, 43 * bend, 1 + 0.45f * a);
        }
        c.save();
        c.translate(100 + 6 * bend, 172);
        c.rotate(-28.6f * bend);
        c.scale(1 - 0.07f * a, 1 + 0.07f * a);
        c.translate(-100, -172);
        stroke(9, 0xFFF8FAFC);
        c.drawLine(100, mix(34, 62, flip), 100, mix(20, 44, flip), paint);
        path.reset();
        path.moveTo(100, 100);
        path.lineTo(100, 160);
        box.set(72, 146, 100, 174);
        path.arcTo(box, 0, 180);
        c.drawPath(path, paint);
        float[] m = new float[DOME.length];
        for (int i = 0; i < m.length; i++) m[i] = mix(DOME[i], BOWL[i], flip);
        path.reset();
        path.moveTo(m[0], m[1]);
        for (int i = 2; i < 20; i += 6) path.cubicTo(m[i], m[i + 1], m[i + 2], m[i + 3], m[i + 4], m[i + 5]);
        for (int i = 16; i > 0; i -= 6) {
            path.cubicTo(200 - m[i], m[i + 1], 200 - m[i - 2], m[i - 1], 200 - m[i - 4], m[i - 3]);
        }
        path.close();
        fill(YELLOW);
        c.drawPath(path, paint);
        if (flip > 0.05f) { // zice se vide tek kad se izvrne
            alpha = clamp(flip);
            for (int side = -1; side < 2; side += 2) {
                path.reset();
                path.moveTo(100 + side * 50, 86);
                path.quadTo(100 + side * 46, 66, 100 + side * 50, 50);
                stroke(4, 0xFFE09F1F);
                c.drawPath(path, paint);
                stroke(6, 0xFFF8FAFC);
                c.drawLine(100 + side * 88, 30, 100 + side * 94, 22, paint);
            }
            alpha = 1;
        }
        float x = 8 * bend, y = 72 + 2 * flip, r = 5.5f + 2.2f * clamp(1.2f * a - 0.3f);
        eye(82 + x, y, laugh > 0.5f ? 0 : lids, r);
        eye(118 + x, y, laugh > 0.5f ? 0 : lids, r);
        alpha = 0.65f;
        fill(0xFFFF7A7A);
        oval(68 + 0.7f * x, y + 10, 7, 4.5f);
        oval(132 + 0.7f * x, y + 10, 7, 4.5f);
        alpha = 1;
        if (laugh < 0.5f && (a > 0.42f || (gale && flip > 0.5f))) {
            fill(DARK);
            float w = 4.5f + 2 * a, tall = (3 + 5 * a) * (1 - 0.25f * flip);
            if (gale) { // vec otvorena usta: govor ih siri i skuplja
                w = Math.max(5, w) + 2 * mouth;
                tall = Math.max(5, tall) + 4 * mouth;
            }
            oval(100 + x, y + 15, w, tall);
        } else if (sad) {
            curve(5, 91, y + 17, 100, y + 8, 109, y + 17);
            curve(4.5f, 72, 62, 78, 59, 84, 57);
            curve(4.5f, 116, 57, 122, 59, 128, 62);
            alpha = clamp(3 * (float) Math.sin(tear * Math.PI));
            drop(127, 78 + 30 * tear, 5.5f, 0xFF7DD3FC);
            alpha = 1;
        } else {
            mouth(5, 91 - 3 * laugh + x, y + 10, 100 + x, y + 20 + 7 * laugh, 109 + 3 * laugh + x, y + 10, 17);
        }
        if (!gale) hat(100, 44 - 60 * flip, 40 * flip, 0.72f, 1 - flip); // jak vjetar je odnese
        c.restore();
    }

    private void blownCloud() {
        float a = Math.min(1.25f, Math.abs(bend)), side = Math.signum(bend);
        boolean angry = kind == Kind.BLIZZARD;
        if (angry) c.translate(0, -32);
        for (int i = 0; i < 4; i++) { // oblacici koji ostaju iza njega
            float k = (t * 1.6f + i * 0.25f) % 1, r = (12 - 2 * i) * (1 - k / 2);
            alpha = 0.9f * clamp(1.5f * a - 0.35f) * (1 - k);
            if (alpha <= 0) continue;
            fill(WHITE);
            oval(100 - side * (78 + 56 * k), 104 + i % 2 * 30 - 6 * i + 8 * (float) Math.sin(i * 3), r, r);
        }
        alpha = 1;
        if (kind == Kind.MAYBE) slanted(100 - 40 * bend, 157.6f - 4 * a, 10.8f, 0xFF7DD3FC, 54 * bend, 1 + 0.6f * a);
        c.save();
        c.translate(100, 146);
        c.skew(0.34f * bend, 0);
        c.scale(1 + 0.17f * a, 1 - 0.13f * a);
        c.translate(-100, -146);
        puff();
        float x = 13 * bend, r = 5.5f + 1.6f * a, up = 7 * clamp(1.6f * a);
        eye(82 + x, 102, laugh > 0.5f ? 0 : lids, r);
        eye(120 + x, 102, laugh > 0.5f ? 0 : lids, r);
        if (angry && laugh < 0.5f) {
            stroke(5, DARK);
            c.drawLine(74 + x, 90, 90 + x, 94, paint);
            c.drawLine(128 + x, 90, 112 + x, 94, paint);
        } else {
            curve(5, 74 + x, 87 - up, 82 + x, 82 - up, 90 + x, 87 - up);
            c.drawLine(112 + x, 84 - up, 128 + x, 90 - up, paint);
        }
        if (laugh > 0.5f) {
            curve(5, 90 + x, 117, 101 + x, 133, 112 + x, 117);
        } else if (a > 0.55f) {
            fill(DARK);
            oval(103 + x, 122, 7 + 2 * a, 5 + 5 * a);
        } else if (angry) {
            mouth(5, 94 + x, 122, 101 + x, 115, 108 + x, 122, 26);
        } else if (mouth > 0.03f) { // talasasta usta se ispravljaju dok se otvaraju
            path.reset();
            path.moveTo(92, mix(122, 120, mouth));
            path.quadTo(99, mix(116, 117, mouth), 105, mix(121, 118, mouth));
            path.quadTo(111, mix(126, 117, mouth), 118, mix(119, 120, mouth));
            path.quadTo(105, 120 + 26 * mouth, 92, mix(122, 120, mouth));
            path.close();
            lips(5, 105, 122 + 13 * mouth, 13);
        } else {
            float shiver = 2.2f * a * (float) Math.sin(t * 34);
            path.reset();
            path.moveTo(92 + x, 122 + shiver);
            path.quadTo(99 + x, 116 - shiver, 105 + x, 121);
            path.quadTo(111 + x, 126 + shiver, 118 + x, 119 - shiver);
            stroke(5, DARK);
            c.drawPath(path, paint);
        }
        hat(97, 57, -8, 0.95f, 1);
        c.restore();
        if (!angry) return;
        stroke(9, SKY); // vjetar i pahulje kasne za oblakom
        c.drawLine(18 - 18 * bend - 10 * a, 172, 112 - 18 * bend + 10 * a, 172, paint);
        c.drawLine(34 - 34 * bend - 10 * a, 196, 146 - 34 * bend + 10 * a, 196, paint);
        flake(140 - 26 * bend, 172, 13, -120 * bend, SNOW_WHITE);
        flake(172 - 40 * bend, 192, 11, -120 * bend, SNOW_WHITE);
        flake(178 - 34 * bend, 158, 9, -120 * bend, SNOW_WHITE);
    }

    private void blownSun() {
        float a = Math.min(1.2f, Math.abs(bend)), low = clamp(1.3f * a - 0.15f), x = 7 * bend;
        c.save();
        c.rotate(150 * roll, 100, 100);
        stroke(11, 0xFFFFD666);
        for (int i = 0; i < 12; i++) {
            c.drawLine(162, 100, 182, 100, paint);
            c.rotate(30, 100, 100);
        }
        c.restore();
        fill(YELLOW);
        oval(100, 100, 50 * (1 + 0.07f * a), 50 * (1 - 0.06f * a));
        if (low > 0.05f) {
            eye(78 + x, mix(94, 81, low), 1, 5.5f);
            eye(122 + x, mix(94, 81, low), 1, 5.5f);
        }
        mouth(5, 82 + x, 122 + 7 * low, 100 + x, 140 + 3 * low, 118 + x, 122 + 7 * low, 17);
        c.save();
        c.translate(-9 * bend, 15 * low);
        c.rotate(11.5f * bend, 100, 86);
        glasses();
        c.restore();
        hat(100 - 6 * bend, 60, 8 * bend, 0.95f, 1);
    }

    /** x i y su sredina oboda. */
    private void hat(float x, float y, float turn, float size, float shown) {
        if (!hat || shown <= 0) return;
        float before = alpha;
        c.save();
        c.translate(x, y);
        c.rotate(turn);
        c.scale(size, size);
        alpha = clamp(shown);
        path.reset();
        path.moveTo(-32, 0);
        path.cubicTo(-27, -34, 2, -54, 26, -42);
        path.cubicTo(42, -34, 48, -20, 47, -6);
        path.cubicTo(40, -16, 33, -20, 26, -20);
        path.cubicTo(30, -13, 32, -6, 32, 0);
        path.close();
        fill(0xFFE11D48);
        c.drawPath(path, paint);
        fill(0xFFFFFFFF);
        c.drawCircle(47, -3, 8, paint);
        box.set(-38, -8, 38, 8);
        c.drawRoundRect(box, 8, 8, paint);
        c.restore();
        alpha = before;
    }

    /** Kap nakosena oko svoje sredine i razvucena. */
    private void slanted(float x, float y, float r, int color, float turn, float stretch) {
        c.save();
        c.rotate(turn, x, y + 1.5f * r);
        c.scale(1 / (float) Math.sqrt(stretch), stretch, x, y + 1.5f * r);
        drop(x, y, r, color);
        c.restore();
    }

    // ---- Crtanje ----

    @Override public void draw(Canvas canvas) {
        c = canvas;
        alpha = 1;
        c.save();
        c.translate(getBounds().left, getBounds().top);
        float unit = getBounds().width() / 212f;
        c.scale(unit, unit);
        c.translate(6, 6);
        if (blown) {
            if (kind == Kind.SUN) blownSun();
            else if (kind == Kind.CLOUD || kind == Kind.MAYBE || kind == Kind.BLIZZARD) blownCloud();
            else blownUmbrella();
            c.restore();
            return;
        }
        switch (kind) {
            case SUN: sun(); break;
            case CLOUD: cloud(false); break;
            case MAYBE: cloud(true); break;
            case BLIZZARD: blizzard(); break;
            case GALE: blownUmbrella(); break;
            default: umbrella();
        }
        c.restore();
    }

    private void sun() {
        float low = quick ? hold(0.3f, 0.95f, 0.2f) : hold(0.8f, 1.95f, 0.3f);
        float wink = quick ? hold(0.55f, 0.75f, 0.09f) : hold(1.3f, 1.58f, 0.1f);
        c.save();
        // Dvanaest zraka: svaki okret za 30 stepeni izgleda isto kao mirna ikonica.
        if (!quick) c.rotate(-90 * (1 - out(t / 2.4f)), 100, 100);
        stroke(11, 0xFFFFD666);
        for (int i = 0; i < 12; i++) {
            c.drawLine(162, 100, 182, 100, paint);
            c.rotate(30, 100, 100);
        }
        c.restore();
        fill(YELLOW);
        c.drawCircle(100, 100, 50, paint);
        if (low > 0.02f) {
            eye(78, mix(94, 82, low), 1, 5.5f);
            eye(122, mix(94, 82, low), 1 - wink, 5.5f);
        }
        curve(5, 82, 122 + 7 * low, 100, 140 + 3 * low + 3 * wink, 118, 122 + 7 * low - 3 * wink);
        c.save();
        c.translate(0, 14 * low);
        c.rotate(-4 * low, 100, 86);
        glasses();
        c.restore();
        hat(100, 60, 0, 0.95f, 1);
    }

    private void glasses() {
        stroke(6, DARK);
        c.drawLine(58, 86, 142, 86, paint);
        fill(DARK);
        for (int x : new int[]{62, 106}) {
            path.reset();
            path.moveTo(x, 86);
            path.lineTo(x + 32, 86);
            path.lineTo(x + 32, 92);
            box.set(x, 76, x + 32, 108);
            path.arcTo(box, 0, 180);
            path.close();
            c.drawPath(path, paint);
        }
        alpha = 0.7f;
        stroke(4, SNOW_WHITE);
        c.drawLine(69, 92, 77, 92, paint);
        c.drawLine(113, 92, 121, 92, paint);
        alpha = 1;
    }

    private void puff() {
        fill(WHITE);
        path.reset();
        path.moveTo(60, 146);
        arc(60, 146, -4, -63.7f, 32, false);
        arc(56, 82.3f, 87, -9, 46, false);
        arc(143, 73.3f, 1, 72.7f, 36.5f, false);
        path.close();
        c.drawPath(path, paint);
    }

    /** Stari zabrinuti oblak; kap ima samo uz MOZDA. */
    private void cloud(boolean drop) {
        float look = quick ? 5 * hold(0.35f, 0.8f, 0.18f)
                : -5 * hold(0.8f, 1.15f, 0.22f) + 5 * hold(1.25f, 1.65f, 0.22f);
        float up = quick ? hold(0.35f, 0.8f, 0.18f) : hold(0.8f, 1.9f, 0.22f);
        float open = quick ? 1 - hold(0.95f, 1.05f, 0.08f) : 1 - hold(2.1f, 2.2f, 0.08f);
        float shiver = quick ? 0 : hold(1.2f, 1.9f, 0.22f) * (float) Math.sin(t * 22) * 1.6f;
        if (drop) {
            float from = quick ? 0.6f : 1.75f;
            alpha = ramp(from, 0.2f);
            drop(100, 157.6f - 16 * (1 - back((t - from) / 0.45f)), 10.8f, 0xFF7DD3FC);
            alpha = 1;
        }
        puff();
        eye(82 + look, 102, open, 5.5f);
        eye(120 + look, 102, open, 5.5f);
        c.save();
        c.translate(look / 2, -5 * up);
        curve(5, 74, 87, 82, 82, 90, 87);
        c.drawLine(112, 84, 128, 90, paint);
        c.restore();
        path.reset();
        path.moveTo(92, 122 + shiver);
        path.quadTo(99, 116 - shiver, 105, 121);
        path.quadTo(111, 126 + shiver, 118, 119 - shiver);
        stroke(5, DARK);
        c.drawPath(path, paint);
        hat(97, 57 - 3 * up, -8, 0.95f, 1);
    }

    private void umbrella() {
        boolean storm = kind == Kind.THUNDER, cold = kind == Kind.SNOW;
        float look, joy, scared = 0, open = 1, x = 0, y = 0;
        if (storm) { // trgne se kad sijevne, pa odahne
            scared = quick ? hold(0.4f, 0.75f, 0.08f) : hold(0.8f, 1.35f, 0.08f);
            look = 0;
            joy = quick ? 0 : hold(1.7f, 2.2f, 0.2f);
            open = quick ? 1 : 1 - hold(1.5f, 1.6f, 0.08f);
            y = -7 * scared;
            x = scared * 1.6f * (float) Math.sin(t * 55);
        } else {
            look = quick ? 0 : hold(0.75f, 1.35f, 0.22f);
            joy = quick ? hold(0.5f, 0.95f, 0.15f) : hold(1.65f, 2.15f, 0.22f);
            if (!quick) y = -4 * (float) Math.sin(Math.PI * clamp((t - 1.6f) / 0.5f));
            if (cold) { // zadrhti od hladnoce
                x = joy * 2 * (float) Math.sin(t * 50);
                y = 0;
            }
        }
        c.save();
        c.translate(x, y);
        stroke(9, 0xFFF8FAFC);
        c.drawLine(100, 34, 100, 20, paint);
        path.reset();
        path.moveTo(100, 100);
        path.lineTo(100, 160);
        box.set(72, 146, 100, 174);
        path.arcTo(box, 0, 180);
        c.drawPath(path, paint);
        fill(YELLOW);
        path.reset();
        path.moveTo(100, 34);
        path.cubicTo(56, 34, 24, 68, 22, 110);
        path.cubicTo(33, 99, 48, 99, 60, 110);
        path.cubicTo(71, 98, 89, 98, 100, 110);
        path.cubicTo(111, 98, 129, 98, 140, 110);
        path.cubicTo(152, 99, 167, 99, 178, 110);
        path.cubicTo(176, 68, 144, 34, 100, 34);
        path.close();
        c.drawPath(path, paint);
        float eyes = joy > 0.5f ? 0 : open, size = 5.5f + 2 * scared;
        eye(82 - 4 * look, 72 - 6 * look, eyes, size);
        eye(118 - 4 * look, 72 - 6 * look, eyes, size);
        float gasp = Math.max(look, scared);
        if (gasp > 0.4f) {
            fill(DARK);
            oval(100, 87, 4.5f, 5.5f * gasp);
        } else if (cold && joy > 0.3f) { // cvokoce
            path.reset();
            path.moveTo(89, 86);
            path.quadTo(92.5f, 81, 96, 86);
            path.quadTo(99.5f, 91, 103, 86);
            path.quadTo(106.5f, 81, 110, 86);
            stroke(5, DARK);
            c.drawPath(path, paint);
        } else {
            curve(5, 91 - 3 * joy, 82, 100, 92 + 7 * joy, 109 + 3 * joy, 82);
        }
        alpha = 0.65f + 0.3f * joy;
        fill(0xFFFF7A7A);
        oval(68, 82, 7, 4.5f);
        oval(132, 82, 7, 4.5f);
        alpha = 1;
        hat(100, 44, 0, 0.72f, 1);
        c.restore();

        if (storm) {
            float from = quick ? 0.38f : 0.78f;
            float flash = t < from ? 0 : t < from + 0.07f ? 1 : t < from + 0.14f ? 0.2f : 1;
            alpha = flash;
            fill(0xFFFDE047);
            bolt(30);
            bolt(170);
            alpha = 1;
            return;
        }
        float[][] at = cold ? new float[][]{{33, 36, 14}, {167, 36, 14}, {13, 74, 9}, {187, 74, 9}}
                : new float[][]{{34, 24.8f, 9.9f}, {166, 24.8f, 9.9f}, {12, 62.4f, 7.2f}, {188, 62.4f, 7.2f}};
        float[] from = quick ? new float[]{0.15f, 0.21f, 0.27f, 0.33f} : new float[]{0.6f, 0.8f, 0.95f, 1.05f};
        for (int i = 0; i < 4; i++) {
            float k = out((t - from[i]) / (quick ? 0.3f : cold ? 0.8f : 0.4f)), fall = -40 * (1 - k);
            alpha = k;
            if (cold) flake(at[i][0], at[i][1] + fall, at[i][2], 90 * (1 - k), 0xFFE0F2FE);
            else drop(at[i][0], at[i][1] + fall, at[i][2], i < 2 ? 0xFF7DD3FC : SKY);
        }
        alpha = 1;
    }

    private void blizzard() {
        float angry = quick ? ramp(0.15f, 0.2f) : ramp(0.7f, 0.25f);
        float full = quick ? 0 : hold(0.95f, 1.45f, 0.2f); // naduvani obrazi
        float blow = quick ? 0.4f : 1.4f;
        float mouth = quick ? hold(0.4f, 0.9f, 0.12f) : hold(1.4f, 2.1f, 0.15f);
        float squint = 1 - 0.35f * angry * (1 - (quick ? ramp(0.95f, 0.25f) : ramp(2.1f, 0.3f)));
        c.translate(0, -32);
        c.save();
        if (!quick && t > 0.8f && t < 1.4f) c.translate(2.2f * (float) Math.sin(t * 60), 0);
        c.scale(1 + 0.09f * full, 1 + 0.07f * full, 100, 146);
        puff();
        eye(82, 102, squint, 5.5f);
        eye(120, 102, squint, 5.5f);
        stroke(5, DARK);
        float side = mix(87, 90, angry), inner = mix(87, 94, angry) + 3 * full;
        c.drawLine(74, side, 90, inner, paint);
        c.drawLine(128, side, 112, inner, paint);
        if (full > 0.05f) {
            alpha = 0.6f * full;
            fill(0xFFFF7A7A);
            oval(70, 114, 8, 6);
            oval(132, 114, 8, 6);
            alpha = 1;
        }
        if (mouth > 0.3f) {
            fill(DARK);
            oval(101, 120, 6 * mouth, 7 * mouth);
        } else {
            curve(5, 94 + 3 * full, 122, 101, 115 + 5 * full, 108 - 3 * full, 122);
        }
        hat(97, 57, -8, 0.95f, 1);
        c.restore();
        stroke(9, SKY);
        float a = ramp(blow, 0.45f), b = ramp(blow + 0.1f, 0.45f);
        if (a > 0) c.drawLine(18, 172, mix(18, 112, a), 172, paint);
        if (b > 0) c.drawLine(34, 196, mix(34, 146, b), 196, paint);
        float[][] at = {{140, 172, 13}, {172, 192, 11}, {178, 158, 9}};
        for (int i = 0; i < 3; i++) {
            float k = out((t - blow - 0.05f - i * 0.12f) / 0.5f);
            alpha = k;
            flake(at[i][0] - 70 * (1 - k), at[i][1] - 10 * (1 - k), at[i][2], -180 * (1 - k), SNOW_WHITE);
        }
        alpha = 1;
    }

    // ---- Oblici ----

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        color(color);
    }

    private void stroke(float width, int color) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        color(color);
    }

    private void color(int color) {
        paint.setColor(color);
        paint.setAlpha(Math.round(255 * clamp(alpha)));
    }

    private void oval(float x, float y, float rx, float ry) {
        box.set(x - rx, y - ry, x + rx, y + ry);
        c.drawOval(box, paint);
    }

    private void curve(float width, float x0, float y0, float x1, float y1, float x2, float y2) {
        path.reset();
        path.moveTo(x0, y0);
        path.quadTo(x1, y1, x2, y2);
        stroke(width, DARK);
        c.drawPath(path, paint);
    }

    /** open: 1 otvoreno, 0 zatvoreno. */
    private void eye(float x, float y, float open, float r) {
        if (open < 0.25f) {
            curve(4.5f, x - r, y, x, y + 3, x + r, y);
            return;
        }
        fill(DARK);
        oval(x, y, r, r * open);
    }

    /** Kap ciji je vrh u (x, y), a donji dio krug poluprecnika r. */
    private void drop(float x, float y, float r, int color) {
        fill(color);
        path.reset();
        path.moveTo(x, y);
        path.cubicTo(x + r * 7 / 9, y + r, x + r, y + r * 14 / 9, x + r, y + r * 2);
        box.set(x - r, y + r, x + r, y + 3 * r);
        path.arcTo(box, 0, 180);
        path.cubicTo(x - r, y + r * 14 / 9, x - r * 7 / 9, y + r, x, y);
        path.close();
        c.drawPath(path, paint);
    }

    private void flake(float x, float y, float r, float turn, int color) {
        stroke(6, color);
        c.save();
        c.rotate(turn, x, y);
        path.reset();
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * (0.5 + i / 3.0);
            float dx = r * (float) Math.cos(a), dy = r * (float) Math.sin(a);
            path.moveTo(x - dx, y - dy);
            path.lineTo(x + dx, y + dy);
        }
        c.drawPath(path, paint);
        c.restore();
    }

    private void bolt(float x) {
        path.reset();
        path.moveTo(x + 8, 8);
        path.lineTo(x - 12, 38);
        path.lineTo(x, 38);
        path.lineTo(x - 7, 62);
        path.lineTo(x + 14, 30);
        path.lineTo(x + 2, 30);
        path.close();
        c.drawPath(path, paint);
    }

    /** Luk kruga u smjeru kazaljke od (x, y) do (x + dx, y + dy), kao "a r,r 0 0 1 dx,dy" u SVG-u. */
    private void arc(float x, float y, float dx, float dy, float r, boolean large) {
        double half = Math.hypot(dx, dy) / 2;
        double rr = Math.max(r, half), h = Math.sqrt(rr * rr - half * half) * (large ? -1 : 1);
        double cx = x + dx / 2 - dy / (2 * half) * h, cy = y + dy / 2 + dx / (2 * half) * h;
        double a = Math.toDegrees(Math.atan2(y - cy, x - cx)), b = Math.toDegrees(Math.atan2(y + dy - cy, x + dx - cx));
        box.set((float) (cx - rr), (float) (cy - rr), (float) (cx + rr), (float) (cy + rr));
        path.arcTo(box, (float) a, (float) ((b - a + 720) % 360));
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
