package ba.kisobran.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;

/** Dan po satima: visina stupca je vjerovatnoca, a boja odgovor za taj sat. */
final class HourBars extends View {
    static final int SURE = 0xFF38BDF8, PERHAPS = 0xFFBAE6FD, DRY = 0x4DFFFFFF, OUT = 0xFFFFC53D;
    private final Forecast f;
    private final long now;
    private final Typeface font;
    private final float dp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    HourBars(Context c, Forecast f, long now, Typeface font) {
        super(c);
        this.f = f;
        this.now = now;
        this.font = font;
        dp = c.getResources().getDisplayMetrics().density;
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth() / 24f, bottom = getHeight() - 42 * dp, top = 4 * dp;
        paint.setTypeface(font);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int h = 0; h < 24; h++) {
            int i = f.at(h);
            float x = h * w;
            boolean past = i < 0 || f.hours.time[i] <= now;
            if (i >= 0) {
                int level = f.hours.level(i);
                paint.setColor(level == Forecast.YES ? SURE : level == Forecast.MAYBE ? PERHAPS : DRY);
                if (past) paint.setAlpha(paint.getAlpha() * 3 / 10);
                float tall = Math.max(4 * dp, (bottom - top) * f.hours.prob[i] / 100f);
                box.set(x + w * 0.14f, bottom - tall, x + w * 0.86f, bottom);
                c.drawRoundRect(box, 3 * dp, 3 * dp, paint);
            }
            if (f.out != null && f.out[h]) {
                paint.setColor(OUT);
                box.set(x + w * 0.06f, bottom + 4 * dp, x + w * 0.94f, bottom + 7 * dp);
                c.drawRoundRect(box, 1.5f * dp, 1.5f * dp, paint);
            }
            if (h % 3 != 0) continue;
            float mid = x + w / 2;
            paint.setTextSize(11 * dp);
            paint.setColor(0xFFE2E8F0);
            if (h == 0) mid = Math.max(mid, 7 * dp);
            c.drawText(String.format(Locale.ROOT, "%02d", h), mid, bottom + 21 * dp, paint);
            if (i < 0) continue;
            paint.setColor(0xFFFFFFFF);
            c.drawText(Math.round(f.hours.temp[i]) + "°", mid, bottom + 37 * dp, paint);
        }
    }
}
