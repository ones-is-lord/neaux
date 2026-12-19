package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A compact glowing line chart used by the workstation system monitor. */
public final class NeauxSparklineView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float[] values = new float[0];

    public NeauxSparklineView(Context c) {
        super(c);
        line.setColor(NeauxTheme.PRIMARY);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 1.1f)));
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 38));
        fill.setStyle(Paint.Style.FILL);
        // Wider translucent stroke for the glow: no software layer and no blur filter, so it stays on the GPU.
        glow.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 70));
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(Math.max(3f, NeauxTheme.dp(c, 3.2f)));
        glow.setStrokeJoin(Paint.Join.ROUND);
        glow.setStrokeCap(Paint.Cap.ROUND);
        dot.setColor(NeauxTheme.PRIMARY);
    }

    public void setValues(float[] next) {
        values = next == null ? new float[0] : next;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : NeauxTheme.dp(getContext(), 20);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (values.length < 2) {
            canvas.drawLine(0, h * 0.65f, w, h * 0.65f, line);
            return;
        }
        float step = w / (float) (values.length - 1);
        path.reset();
        float base = h - NeauxTheme.dp(getContext(), 2);
        path.moveTo(0, base - clamp(values[0]) * base);
        for (int i = 1; i < values.length; i++) {
            path.lineTo(i * step, base - clamp(values[i]) * base);
        }
        Path area = new Path(path);
        area.lineTo(w, base);
        area.lineTo(0, base);
        area.close();
        canvas.drawPath(area, fill);
        canvas.drawPath(path, glow);
        canvas.drawPath(path, line);
        canvas.drawCircle(w, base - clamp(values[values.length - 1]) * base,
                Math.max(1.5f, NeauxTheme.dp(getContext(), 1.6f)), dot);
    }

    private static float clamp(float v) {
        return Math.max(0.04f, Math.min(1f, v));
    }
}
