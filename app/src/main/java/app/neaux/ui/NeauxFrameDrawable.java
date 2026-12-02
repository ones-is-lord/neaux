package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** A clipped-corner terminal panel with a double neon stroke, hazard tabs and optional scanlines. */
public final class NeauxFrameDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hazard = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scan = new Paint();
    private final Path outer = new Path(), innerPath = new Path(), tab = new Path();
    private final int cut, inset, tabSize, scanStep, tickLen, hazardW, hazardH;
    private final boolean scanlines;

    public NeauxFrameDrawable(Context c, int fillColor, int lineColor, boolean glow) {
        this(c, fillColor, lineColor, glow, true);
    }

    public NeauxFrameDrawable(Context c, int fillColor, int lineColor, boolean glow, boolean scanlines) {
        cut = NeauxTheme.dp(c, 14);
        inset = NeauxTheme.dp(c, 4);
        tabSize = NeauxTheme.dp(c, 8);
        scanStep = NeauxTheme.dp(c, 4);
        tickLen = NeauxTheme.dp(c, 34);
        hazardW = NeauxTheme.dp(c, 64);
        hazardH = NeauxTheme.dp(c, 10);
        this.scanlines = scanlines;
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(fillColor);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(2f, NeauxTheme.dp(c, 2)));
        stroke.setColor(lineColor);
        inner.setStyle(Paint.Style.STROKE);
        inner.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.8f)));
        inner.setColor(NeauxTheme.alpha(lineColor, glow ? 190 : 110));
        hazard.setColor(NeauxTheme.alpha(lineColor, glow ? 220 : 150));
        scan.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 12));
        scan.setStrokeWidth(1f);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        build(outer, b.left, b.top, b.right, b.bottom, cut);
        canvas.drawPath(outer, fill);
        canvas.drawPath(outer, stroke);
        build(innerPath, b.left + inset, b.top + inset, b.right - inset, b.bottom - inset, Math.max(4, cut - inset));
        canvas.drawPath(innerPath, inner);

        if (scanlines) {
            for (int y = b.top + inset + 3; y < b.bottom - inset; y += scanStep) {
                canvas.drawLine(b.left + inset, y, b.right - inset, y, scan);
            }
        }

        // technical corner ticks
        int len = Math.min(w / 5, tickLen);
        canvas.drawLine(b.left + cut, b.top + 2, b.left + cut + len, b.top + 2, stroke);
        canvas.drawLine(b.right - cut - len, b.bottom - 2, b.right - cut, b.bottom - 2, stroke);

        // hazard tabs: top-right and bottom-left, like the reference panels
        int tw = Math.min(w / 4, hazardW);
        int th = hazardH;
        int x = b.right - cut - tw - 4, y = b.top + 4;
        for (int i = 0; i < tw; i += tabSize * 2) {
            tab.reset();
            tab.moveTo(x + i, y + th);
            tab.lineTo(x + i + tabSize, y);
            tab.lineTo(x + i + tabSize * 2, y);
            tab.lineTo(x + i + tabSize, y + th);
            tab.close();
            canvas.drawPath(tab, hazard);
        }
        x = b.left + 4;
        y = b.bottom - th - 4;
        for (int i = 0; i < tw; i += tabSize * 2) {
            tab.reset();
            tab.moveTo(x + i, y);
            tab.lineTo(x + i + tabSize, y + th);
            tab.lineTo(x + i + tabSize * 2, y + th);
            tab.lineTo(x + i + tabSize, y);
            tab.close();
            canvas.drawPath(tab, hazard);
        }
    }

    private static void build(Path p, int l, int t, int r, int bo, int c) {
        p.reset();
        p.moveTo(l + c, t);
        p.lineTo(r - c, t);
        p.lineTo(r, t + c);
        p.lineTo(r, bo - c);
        p.lineTo(r - c, bo);
        p.lineTo(l + c, bo);
        p.lineTo(l, bo - c);
        p.lineTo(l, t + c);
        p.close();
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        stroke.setAlpha(alpha);
        inner.setAlpha(alpha);
        hazard.setAlpha(alpha);
        scan.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
        stroke.setColorFilter(cf);
        inner.setColorFilter(cf);
        hazard.setColorFilter(cf);
        scan.setColorFilter(cf);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
