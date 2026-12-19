package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Region;
import android.graphics.Typeface;
import android.view.View;

/** A stylised dot-matrix world map for the network panel, drawn with the Matrix palette. */
public final class NeauxMapView extends View {
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint link = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint node = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arc = new Path();
    private final Path[] land;
    private final float[][] nodes = {{0.18f, 0.30f}, {0.50f, 0.24f}, {0.76f, 0.30f}, {0.83f, 0.64f}, {0.33f, 0.58f}};
    private final int dotStep;
    private Path[] scaled;
    private float[] dotPoints = new float[0];

    public NeauxMapView(Context c) {
        super(c);
        dot.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 135));
        dot.setStrokeWidth(Math.max(1.8f, NeauxTheme.dp(c, 1.4f)));
        dot.setStrokeCap(Paint.Cap.ROUND);
        fill.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 24));
        fill.setStyle(Paint.Style.FILL);
        edge.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 115));
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.8f)));
        link.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 150));
        link.setStyle(Paint.Style.STROKE);
        link.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 1)));
        node.setColor(NeauxTheme.PRIMARY);
        grid.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 16));
        label.setColor(NeauxTheme.TEXT2);
        label.setTextSize(NeauxTheme.dp(c, 7));
        label.setTypeface(Typeface.MONOSPACE);
        dotStep = Math.max(5, NeauxTheme.dp(c, 2.2f));
        land = new Path[]{path(new float[]{0.08f, 0.20f, 0.30f, 0.12f, 0.38f, 0.27f, 0.29f, 0.42f, 0.17f, 0.35f, 0.10f, 0.27f}),
                path(new float[]{0.27f, 0.46f, 0.36f, 0.42f, 0.39f, 0.58f, 0.32f, 0.80f, 0.25f, 0.62f}),
                path(new float[]{0.45f, 0.16f, 0.58f, 0.13f, 0.63f, 0.29f, 0.58f, 0.45f, 0.54f, 0.66f, 0.48f, 0.46f, 0.43f, 0.28f}),
                path(new float[]{0.60f, 0.16f, 0.87f, 0.13f, 0.94f, 0.29f, 0.82f, 0.43f, 0.66f, 0.38f, 0.60f, 0.26f}),
                path(new float[]{0.77f, 0.58f, 0.90f, 0.55f, 0.95f, 0.67f, 0.85f, 0.75f, 0.77f, 0.66f})};
    }

    private Path path(float[] xy) {
        Path p = new Path();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.close();
        return p;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        Matrix m = new Matrix();
        m.setScale(w, h);
        scaled = new Path[land.length];
        Region clip = new Region(0, 0, w, h);
        Region region = new Region();
        java.util.ArrayList<Float> pts = new java.util.ArrayList<>();
        for (int i = 0; i < land.length; i++) {
            Path p = new Path(land[i]);
            p.transform(m);
            scaled[i] = p;
            region.setPath(p, clip);
            for (int x = 0; x < w; x += dotStep) {
                for (int y = 0; y < h; y += dotStep) {
                    if (region.contains(x, y)) {
                        pts.add((float) x);
                        pts.add((float) y);
                    }
                }
            }
        }
        dotPoints = new float[pts.size()];
        for (int i = 0; i < dotPoints.length; i++) dotPoints[i] = pts.get(i);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(NeauxTheme.BG);
        int gx = Math.max(8, w / 18), gy = Math.max(8, h / 9);
        for (int x = 0; x < w; x += gx) canvas.drawLine(x, 0, x, h, grid);
        for (int y = 0; y < h; y += gy) canvas.drawLine(0, y, w, y, grid);

        if (scaled == null) onSizeChanged(w, h, 0, 0);
        if (scaled != null) {
            for (Path p : scaled) {
                canvas.drawPath(p, fill);
                canvas.drawPath(p, edge);
            }
            // All stipple dots go out as one drawPoints call instead of tens of thousands of drawCircle calls.
            if (dotPoints.length >= 2) canvas.drawPoints(dotPoints, 0, dotPoints.length, dot);
        }

        // link nodes across the map
        for (int i = 0; i < nodes.length - 1; i++) {
            arc.reset();
            float x1 = nodes[i][0] * w, y1 = nodes[i][1] * h;
            float x2 = nodes[i + 1][0] * w, y2 = nodes[i + 1][1] * h;
            arc.moveTo(x1, y1);
            arc.quadTo((x1 + x2) / 2, Math.min(y1, y2) - h * 0.18f, x2, y2);
            canvas.drawPath(arc, link);
        }
        for (float[] n : nodes) {
            float x = n[0] * w, y = n[1] * h;
            canvas.drawCircle(x, y, 3f, node);
            canvas.drawCircle(x, y, 7f, edge);
        }
        canvas.drawText("GLOBAL MESH", NeauxTheme.dp(getContext(), 5), h - NeauxTheme.dp(getContext(), 5), label);
    }
}
