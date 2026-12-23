package ba.kisobran.app;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Tri crte koje se pretvore u X dok se postavke otvaraju. */
final class MenuIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private float open;

    MenuIcon(int size) {
        this.size = size;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2);
    }

    /** 0 su tri crte, 1 je X. */
    void open(float open) {
        this.open = open;
        invalidateSelf();
    }

    @Override public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        paint.setColor(Color.WHITE);
        for (int side = -1; side <= 1; side += 2) {
            c.save();
            c.translate(12, 12 + side * 6 * (1 - open));
            c.rotate(-side * 45 * open);
            c.drawLine(-8, 0, 8, 0, paint);
            c.restore();
        }
        paint.setAlpha(Math.round(255 * (1 - open)));
        c.drawLine(4 + 6 * open, 12, 20 - 6 * open, 12, paint);
        c.restore();
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
