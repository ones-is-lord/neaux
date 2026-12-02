package app.neaux.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** A faint Matrix grid behind the workstation panels. */
public final class NeauxGridDrawable extends Drawable {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int step;

    public NeauxGridDrawable(android.content.Context c) {
        step = Math.max(12, NeauxTheme.dp(c, 24));
        line.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 18));
        line.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.5f)));
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawColor(NeauxTheme.BG);
        int w = getBounds().width();
        int h = getBounds().height();
        for (int x = 0; x <= w; x += step) canvas.drawLine(x, 0, x, h, line);
        for (int y = 0; y <= h; y += step) canvas.drawLine(0, y, w, y, line);
    }

    @Override
    public void setAlpha(int alpha) {
        line.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        line.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
