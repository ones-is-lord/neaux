package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A stylised dot-matrix world map for the network panel, drawn with the Matrix palette. */
public final class NeauxMapView extends View {
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint link = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint node = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] land;
    private final float[][] nodes = {{0.18f, 0.30f}, {0.50f, 0.24f}, {0.76f, 0.30f}, {0.83f, 0.64f}, {0.33f, 0.58f}};

    public NeauxMapView(Context c) {
        super(c);
        dot.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 100));
        fill.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 22));
        fill.setStyle(Paint.Style.FILL);
        edge.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 110));
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.8f)));
        link.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 150));
        link.setStyle(Paint.Style.STROKE);
        link.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 1)));
        node.setColor(NeauxTheme.PRIMARY);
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
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(NeauxTheme.BG);
        Paint grid = new Paint();
        grid.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 16));
        for (int x = 0; x < w; x += Math.max(8, w / 18)) canvas.drawLine(x, 0, x, h, grid);
        for (int y = 0; y < h; y += Math.max(8, h / 9)) canvas.drawLine(0, y, w, y, grid);

        for (Path p : land) {
            Path scaled = new Path(p);
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setScale(w, h);
            scaled.transform(m);
            canvas.drawPath(scaled, fill);
            canvas.drawPath(scaled, edge);
            canvas.save();
            canvas.clipPath(scaled);
            for (int x = 0; x < w; x += 5)
                for (int y = 0; y < h; y += 5) canvas.drawCircle(x, y, 1.1f, dot);
            canvas.restore();
        }

        // link nodes across the map
        for (int i = 0; i < nodes.length - 1; i++) {
            Path arc = new Path();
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
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setColor(NeauxTheme.TEXT2);
        label.setTextSize(NeauxTheme.dp(getContext(), 7));
        label.setTypeface(android.graphics.Typeface.MONOSPACE);
        canvas.drawText("GLOBAL MESH", NeauxTheme.dp(getContext(), 5), h - NeauxTheme.dp(getContext(), 5), label);
    }
}
