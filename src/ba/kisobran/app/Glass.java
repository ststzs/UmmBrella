package ba.kisobran.app;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Staklena povrsina: zamucena pozadina se vidi kroz nju, uz ivicu se prelama,
 * a rub hvata svjetlo. Isti izgled imaju gornji okvir, postavke, izvor i prozori.
 */
final class Glass extends Drawable {

    /** Mala zamucena slika pozadine, zajednicka za sva stakla. */
    static final class Source {
        private static final int SCALE = 10, EVERY_MS = 100;

        private final View root;
        private final Drawable image;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Set<Glass> users = Collections.newSetFromMap(new WeakHashMap<Glass, Boolean>());
        private Bitmap bitmap;
        private BitmapShader shader;
        private int[] pixels, spare;
        private boolean waiting;
        private long last;

        Source(View root, Drawable image) {
            this.root = root;
            this.image = image;
        }

        /** Pozadina se promijenila; slika se obnavlja najvise deset puta u sekundi. */
        void changed() {
            if (waiting) return;
            waiting = true;
            handler.postDelayed(refresh, Math.max(0, last + EVERY_MS - SystemClock.uptimeMillis()));
        }

        private final Runnable refresh = new Runnable() {
            @Override public void run() {
                waiting = false;
                if (!render()) return;
                for (Glass g : users) g.invalidateSelf();
            }
        };

        void stop() {
            handler.removeCallbacks(refresh);
            waiting = false;
        }

        private boolean render() {
            int w = image.getBounds().width() / SCALE, h = image.getBounds().height() / SCALE;
            if (w < 2 || h < 2) return false;
            last = SystemClock.uptimeMillis();
            if (bitmap == null || bitmap.getWidth() != w || bitmap.getHeight() != h) {
                bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                pixels = new int[w * h];
                spare = new int[w * h];
            }
            Canvas c = new Canvas(bitmap);
            c.scale(1f / SCALE, 1f / SCALE);
            image.draw(c);
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
            blur(pixels, spare, w, h);
            blur(spare, pixels, h, w);
            blur(pixels, spare, w, h);
            blur(spare, pixels, h, w);
            for (int i = 0; i < pixels.length; i++) pixels[i] = calm(pixels[i]);
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
            return true;
        }
    }

    /** Prosjek pet susjeda u redu; rezultat je okrenut, pa drugi poziv radi kolone. */
    static void blur(int[] in, int[] out, int w, int h) {
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0;
                for (int k = -2; k <= 2; k++) {
                    int p = in[y * w + Math.max(0, Math.min(w - 1, x + k))];
                    r += p >> 16 & 255;
                    g += p >> 8 & 255;
                    b += p & 255;
                }
                out[x * h + y] = 0xFF000000 | r / 5 << 16 | g / 5 << 8 | b / 5;
            }
        }
    }

    /** Svijetla mjesta (snijeg, sunce, prozori) se priguse, da bijeli natpis ostane citljiv. */
    static int calm(int p) {
        int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
        float light = (0.3f * r + 0.59f * g + 0.11f * b) / 255;
        if (light <= 0.32f) return p;
        float k = (0.32f + (light - 0.32f) * 0.2f) / light;
        return Color.rgb(Math.round(r * k), Math.round(g * k), Math.round(b * k));
    }

    private final Source source;
    private final float radius, px;
    /** Boja preko stakla; prozori sa mnogo teksta su manje providni. */
    private final int top, bottom;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Matrix matrix = new Matrix();
    private final int[] mine = new int[2], base = new int[2];

    /** px je jedan dp u pikselima. */
    Glass(Source source, float radius, float px, int top, int bottom) {
        this.source = source;
        this.radius = radius;
        this.px = px;
        this.top = top;
        this.bottom = bottom;
        source.users.add(this);
    }

    private View view() {
        Object cb = getCallback();
        while (cb instanceof Drawable) cb = ((Drawable) cb).getCallback(); // umotan u okvir prozora
        return cb instanceof View ? (View) cb : null;
    }

    /** Dio pozadine tacno iza stakla; shift > 0 uz ivicu dovlaci i ono sto je pored njega. */
    private void behind(float shift) {
        float cx = getBounds().exactCenterX(), cy = getBounds().exactCenterY();
        matrix.setScale(Source.SCALE, Source.SCALE);
        matrix.postTranslate(base[0] - mine[0] - cx, base[1] - mine[1] - cy);
        matrix.postScale(1 / (1 + 2 * shift / getBounds().width()), 1 / (1 + 2 * shift / getBounds().height()));
        matrix.postTranslate(cx, cy);
        source.shader.setLocalMatrix(matrix);
        paint.setShader(source.shader);
    }

    private void ring(Canvas c, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        box.set(getBounds());
        box.inset(width / 2, width / 2);
        float r = Math.max(0, round() - width / 2);
        c.drawRoundRect(box, r, r, paint);
    }

    private float round() { return Math.min(radius, Math.min(getBounds().width(), getBounds().height()) / 2f); }

    @Override public void draw(Canvas c) {
        if (getBounds().isEmpty()) return;
        paint.setAlpha(255);
        paint.setStyle(Paint.Style.FILL);
        box.set(getBounds());
        View v = view();
        if (v != null && (source.bitmap != null || source.render())) {
            v.getLocationOnScreen(mine);
            source.root.getLocationOnScreen(base);
            behind(-6 * px); // sredina blago uvecava
            c.drawRoundRect(box, round(), round(), paint);
            behind(16 * px);
            paint.setAlpha(120);
            ring(c, 7 * px);
            behind(30 * px);
            paint.setAlpha(170);
            ring(c, 3.5f * px);
        }
        float x = getBounds().left, y = getBounds().top, h = getBounds().height();
        paint.setStyle(Paint.Style.FILL);
        paint.setAlpha(255);
        paint.setShader(new LinearGradient(x, y, x, y + h, top, bottom, Shader.TileMode.CLAMP));
        box.set(getBounds());
        c.drawRoundRect(box, round(), round(), paint);
        // Svjetlo pada odozgo lijevo, a dio izlazi dolje desno.
        float d = Math.min(getBounds().width(), h);
        paint.setShader(new LinearGradient(x, y, x + d * 0.7f, y + h, new int[]{0xB3FFFFFF, 0x2EFFFFFF, 0x24FFFFFF, 0x80FFFFFF},
                new float[]{0, 0.35f, 0.65f, 1}, Shader.TileMode.CLAMP));
        ring(c, 1.2f * px);
        paint.setShader(null);
    }

    @Override public void getOutline(Outline o) {
        o.setRoundRect(getBounds(), round());
        o.setAlpha(1);
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
