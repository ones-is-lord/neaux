package app.neaux.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** A faint Matrix grid behind the workstation panels. */
public final class NeauxGridDrawable extends Drawable {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scan = new Paint();
    private final Paint glitch = new Paint();
    private final int step, scanStep;

    public NeauxGridDrawable(android.content.Context c) {
        step = Math.max(12, NeauxTheme.dp(c, 24));
        scanStep = Math.max(2, NeauxTheme.dp(c, 3));
        line.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 15));
        line.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.5f)));
        scan.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 10));
        scan.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.6f)));
        glitch.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 24));
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawColor(NeauxTheme.BG);
        int w = getBounds().width();
        int h = getBounds().height();
        for (int x = 0; x <= w; x += step) canvas.drawLine(x, 0, x, h, line);
        for (int y = 0; y <= h; y += step) canvas.drawLine(0, y, w, y, line);
        for (int y = 0; y <= h; y += scanStep) canvas.drawLine(0, y, w, y, scan);
        // deterministic torn-data flecks, so the backdrop feels printed and damaged rather than clean
        int seed = 0x4e454155;
        for (int i = 0; i < 90; i++) {
            seed = seed * 1103515245 + 12345;
            int x = (seed >>> 8) % Math.max(1, w);
            seed = seed * 1103515245 + 12345;
            int y = (seed >>> 8) % Math.max(1, h);
            seed = seed * 1103515245 + 12345;
            int len = 2 + ((seed >>> 8) % Math.max(2, w / 9));
            canvas.drawRect(x, y, Math.min(w, x + len), y + Math.max(1, scanStep / 2), glitch);
        }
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
