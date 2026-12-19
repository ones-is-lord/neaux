package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/** The distressed NEAUX display wordmark: wide monospace, neon bloom, sliced glitch and scanlines. */
public final class NeauxWordmarkView extends View {
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slice = new Paint();
    private final Paint scan = new Paint();
    private final Paint hazard = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String word = "NEAUX";

    public NeauxWordmarkView(Context c) {
        this(c, null);
    }

    public NeauxWordmarkView(Context c, AttributeSet attrs) {
        super(c, attrs);
        // Hardware accelerated: a software layer plus a 7dp blur is re-rasterised on every frame and made the
        // workstation and settings screens take seconds per frame on a tablet (and trip Android's ANR watchdog).
        text.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        text.setColor(NeauxTheme.PRIMARY);
        text.setFakeBoldText(true);
        text.setTextAlign(Paint.Align.CENTER);
        glow.set(text);
        glow.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 70));
        glow.setFakeBoldText(true);
        slice.setTypeface(text.getTypeface());
        slice.setTextAlign(Paint.Align.CENTER);
        slice.setFakeBoldText(true);
        slice.setColor(NeauxTheme.alpha(NeauxTheme.SECONDARY, 110));
        scan.setColor(NeauxTheme.alpha(NeauxTheme.BG, 120));
        scan.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 1)));
        outline.set(text);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(Math.max(2.2f, NeauxTheme.dp(c, 2.4f)));
        outline.setColor(NeauxTheme.PRIMARY);
        hazard.setColor(NeauxTheme.PRIMARY);
        hazard.setStyle(Paint.Style.STROKE);
        hazard.setStrokeWidth(Math.max(1.5f, NeauxTheme.dp(c, 2)));
    }

    public void setWord(String s) {
        word = s == null ? "" : s;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = (int) (NeauxTheme.dp(getContext(), 96) + getPaddingTop() + getPaddingBottom());
        if (MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY) h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float size = h * 0.90f;
        String glyphs = spaced(word);
        text.setTextSize(size);
        float measured = text.measureText(glyphs);
        if (measured > w * 0.94f) size *= (w * 0.94f) / measured;
        text.setTextSize(size);
        glow.setTextSize(size);
        slice.setTextSize(size);
        outline.setTextSize(size);
        float baseline = h * 0.80f;
        float cx = w / 2f;

        // Cheap neon bloom: three translucent offset copies instead of a mask-filtered software layer.
        float bloom = NeauxTheme.dp(getContext(), 1.6f);
        canvas.drawText(glyphs, cx - bloom, baseline + bloom, glow);
        canvas.drawText(glyphs, cx + bloom, baseline - bloom, glow);
        canvas.drawText(glyphs, cx, baseline, glow);
        text.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 230));
        canvas.drawText(glyphs, cx, baseline, text);

        // The reference wordmark is sliced: a few horizontal bands offset a little, with a cyan ghost.
        int bands = 7;
        float top = baseline - size * 0.90f;
        float bandH = size * 0.90f / bands;
        for (int i = 0; i < bands; i++) {
            float y0 = top + i * bandH;
            canvas.save();
            canvas.clipRect(0, y0, w, y0 + bandH + 1);
            float off = ((i * 7) % 9 - 4) * NeauxTheme.dp(getContext(), 1.1f);
            canvas.translate(off, 0);
            canvas.drawText(glyphs, cx, baseline, text);
            if (i % 3 == 1) {
                canvas.translate(NeauxTheme.dp(getContext(), 2), 0);
                canvas.drawText(glyphs, cx, baseline, slice);
            }
            canvas.restore();
        }
        canvas.drawText(glyphs, cx, baseline, outline);

        // broken scan bands over the letterforms
        for (int y = (int) (h * 0.14f); y < h * 0.88f; y += NeauxTheme.dp(getContext(), 4)) {
            if (((y / 4) & 3) == 0) continue;
            canvas.drawLine(w * 0.04f, y, w * 0.96f, y, scan);
        }

        // diagonal hazard slashes on both flanks, like the reference plates
        float sl = NeauxTheme.dp(getContext(), 15);
        for (int i = 0; i < 4; i++) {
            float x = NeauxTheme.dp(getContext(), 5) + i * NeauxTheme.dp(getContext(), 13);
            canvas.drawLine(x, h * 0.18f, x + sl, h * 0.30f, hazard);
            float xr = w - NeauxTheme.dp(getContext(), 5) - i * NeauxTheme.dp(getContext(), 13);
            canvas.drawLine(xr, h * 0.70f, xr - sl, h * 0.82f, hazard);
        }
    }

    private String spaced(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) b.append(' ');
            b.append(s.charAt(i));
        }
        return b.toString();
    }
}
