package ba.kisobran.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.widget.LinearLayout;

/** Stub s postavkama. Bez stakla ikonice imaju tanku sjenu, da se vide i na snijegu. */
final class Tools extends LinearLayout {
    private final Paint shade = new Paint();
    private final float dp;
    private boolean bare;

    Tools(Context c) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        shade.setColorFilter(new PorterDuffColorFilter(Color.BLACK, PorterDuff.Mode.SRC_IN));
        shade.setAlpha(46);
    }

    void bare(boolean bare) {
        this.bare = bare;
        invalidate();
    }

    @Override protected void dispatchDraw(Canvas c) {
        if (bare) {
            for (int i = 0; i < 8; i++) {
                c.saveLayer(0, 0, getWidth(), getHeight(), shade);
                c.translate((float) Math.cos(i * Math.PI / 4) * 1.3f * dp, (float) Math.sin(i * Math.PI / 4) * 1.3f * dp + 0.5f * dp);
                super.dispatchDraw(c);
                c.restore();
            }
        }
        super.dispatchDraw(c);
    }
}
