package ba.kisobran.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.View;

/**
 * Recenica iznad lika. Otkriva se mekom ivicom u smjeru pisanja, a ne slovo po slovo, jer se arapska i
 * hindi slova spajaju. Vrijeme broji MainActivity, da lik i tekst idu zajedno.
 */
final class Speech extends View {
    static final float FADE = 0.7f;
    private static final float SOFT = 0.28f;

    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mask = new Paint();
    private String text;
    private Layout layout;
    private float[] at;
    private float t, end, read, out;
    /** Donja ivica teksta, u pikselima od vrha. */
    float bottom;

    Speech(Context c) {
        super(c);
        paint.setColor(Color.WHITE);
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    /** Slova se smanje dok tekst ne stane u visinu i tri reda; vraca visinu teksta. */
    int say(String s, Typeface face, boolean shadow, int width, int height) {
        text = s;
        float dp = getResources().getDisplayMetrics().density, sp = getResources().getDisplayMetrics().scaledDensity;
        paint.setTypeface(face);
        paint.setShadowLayer(shadow ? 5 * dp : 0, 0, shadow ? dp : 0, 0x99000000);
        for (float size = 17; ; size -= 0.5f) {
            paint.setTextSize(size * sp);
            layout = StaticLayout.Builder.obtain(s, 0, s.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(2 * dp, 1)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED).setIncludePad(false).build();
            if (size <= 12 || (layout.getLineCount() <= 3 && layout.getHeight() <= height)) break;
        }
        at = Facts.times(s);
        end = at[s.length()];
        read = Facts.reading(s);
        t = out = 0;
        animate().cancel();
        setAlpha(1);
        setVisibility(VISIBLE);
        invalidate();
        return layout.getHeight();
    }

    boolean on() { return text != null; }

    boolean writing() { return on() && t < end; }

    /** Dio blijedjenja koji je prosao, od 0 do 1. */
    float faded() { return Face.clamp(out / FADE); }

    String text() { return text; }

    /** Koliko cijeli tekst ostaje na ekranu kad su animacije iskljucene. */
    float reading() { return read; }

    void finish() {
        t = Math.max(t, end);
        invalidate();
    }

    void leave() { if (out == 0) out = 1e-6f; }

    /** Vraca false kad je tekst nestao. */
    boolean step(float seconds) {
        if (!on()) return false;
        t += seconds;
        if (t > end + SOFT + read) leave();
        if (out > 0) out += seconds;
        invalidate();
        return out < FADE;
    }

    /** Usta za znak koji se upravo pise. */
    float open() {
        if (!writing() || out > 0) return 0;
        int i = 0;
        while (i < text.length() - 1 && at[i + 1] <= t) i++;
        return Facts.open(text.charAt(i));
    }

    void clear() {
        text = null;
        layout = null;
        setVisibility(GONE);
    }

    /** Brzo nestane, npr. kad prst povuce ekran u stranu. */
    void hush() {
        if (!on()) return;
        text = null; // vise se ne pise, a slika ostaje dok ne izblijedi
        animate().alpha(0).setDuration(150).withEndAction(new Runnable() {
            @Override public void run() { if (!on()) clear(); }
        });
    }

    @Override protected void onDraw(Canvas c) {
        if (layout == null) return;
        float dp = getResources().getDisplayMetrics().density, w = getWidth(), edge = 26 * dp;
        float gone = Face.clamp(out / FADE), left = 1 - gone * gone * (3 - 2 * gone);
        c.save();
        c.translate((w - layout.getWidth()) / 2f, bottom - layout.getHeight() - 12 * dp * (1 - left));
        for (int i = 0; i < layout.getLineCount(); i++) {
            int from = layout.getLineStart(i), to = layout.getLineEnd(i);
            if (t <= at[from]) break;
            float k = part(from, to), top = layout.getLineTop(i), bottom = layout.getLineBottom(i);
            float x0 = layout.getLineLeft(i) - 6 * dp, x1 = layout.getLineRight(i) + 6 * dp;
            float rise = 7 * dp * (1 - Face.out((t - at[from]) / 0.5f));
            boolean whole = k >= 1, back = layout.getParagraphDirection(i) < 0;
            if (whole && left >= 1) {
                line(c, i, top, bottom, dp);
                continue;
            }
            c.saveLayerAlpha(x0, top - 6 * dp, x1, bottom + 14 * dp, Math.round(255 * left));
            c.save();
            c.translate(0, rise);
            line(c, i, top, bottom, dp);
            c.restore();
            if (!whole) {
                float x = k * (x1 - x0 + edge), a = back ? x1 - x + edge : x0 + x - edge, b = back ? x1 - x : x0 + x;
                mask.setShader(new LinearGradient(a, 0, b, 0, 0xFF000000, 0, Shader.TileMode.CLAMP));
                c.drawRect(x0, top - 6 * dp, x1, bottom + 14 * dp, mask);
            }
            c.restore();
        }
        c.restore();
    }

    /** Dio reda koji je do sada izgovoren; ivica zavrsi malo poslije zadnjeg slova. */
    private float part(int from, int to) {
        float length = at[to] - at[from];
        return length <= 0 ? 1 : Face.clamp((t - at[from]) / (length + SOFT));
    }

    private void line(Canvas c, int i, float top, float bottom, float dp) {
        c.save();
        c.clipRect(-6 * dp, top - (i == 0 ? 6 * dp : 0), layout.getWidth() + 6 * dp, bottom + (i == layout.getLineCount() - 1 ? 8 * dp : 0));
        layout.draw(c);
        c.restore();
    }
}
