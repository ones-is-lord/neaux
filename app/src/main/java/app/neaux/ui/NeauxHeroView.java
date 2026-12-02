package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** A stylised hooded Neaux figure in a neon city, used as the workstation hero art. */
public final class NeauxHeroView extends View {
    private final Paint city = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cityLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint window = new Paint();
    private final Paint haze = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloak = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eye = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyeGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scan = new Paint();
    private final Paint glitch = new Paint();
    private final Paint emblem = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cloakPath = new Path();
    private final Path hoodPath = new Path();
    private final Path innerHood = new Path();
    private final Path leftEye = new Path();
    private final Path rightEye = new Path();

    public NeauxHeroView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        city.setColor(0xFF031007);
        cityLine.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 55));
        cityLine.setStyle(Paint.Style.STROKE);
        cityLine.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.7f)));
        window.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 95));
        haze.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 55));
        cloak.setColor(0xFF040A05);
        edge.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 150));
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 1.2f)));
        face.setColor(0xFF000000);
        eye.setColor(NeauxTheme.PRIMARY);
        eyeGlow.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 150));
        eyeGlow.setMaskFilter(new android.graphics.BlurMaskFilter(NeauxTheme.dp(c, 8), android.graphics.BlurMaskFilter.Blur.NORMAL));
        scan.setColor(NeauxTheme.alpha(NeauxTheme.BG, 90));
        scan.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.6f)));
        glitch.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 34));
        emblem.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 115));
        emblem.setTextSize(NeauxTheme.dp(c, 34));
        emblem.setTypeface(android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD));
        emblem.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : NeauxTheme.dp(getContext(), 180);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(NeauxTheme.BG);
        drawCity(canvas, w, h);

        haze.setShader(new RadialGradient(w * 0.52f, h * 0.52f, h * 0.62f,
                new int[]{NeauxTheme.alpha(NeauxTheme.PRIMARY, 45), 0x0000FF32}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(w * 0.52f, h * 0.52f, h * 0.62f, haze);

        cloakPath.reset();
        cloakPath.moveTo(w * 0.03f, h);
        cloakPath.cubicTo(w * 0.08f, h * 0.72f, w * 0.27f, h * 0.60f, w * 0.36f, h * 0.55f);
        cloakPath.lineTo(w * 0.64f, h * 0.55f);
        cloakPath.cubicTo(w * 0.75f, h * 0.61f, w * 0.92f, h * 0.74f, w * 0.97f, h);
        cloakPath.close();
        canvas.drawPath(cloakPath, cloak);
        canvas.drawPath(cloakPath, edge);

        hoodPath.reset();
        hoodPath.moveTo(w * 0.50f, h * 0.04f);
        hoodPath.cubicTo(w * 0.29f, h * 0.07f, w * 0.19f, h * 0.25f, w * 0.21f, h * 0.45f);
        hoodPath.cubicTo(w * 0.23f, h * 0.55f, w * 0.32f, h * 0.61f, w * 0.39f, h * 0.62f);
        hoodPath.lineTo(w * 0.61f, h * 0.62f);
        hoodPath.cubicTo(w * 0.69f, h * 0.61f, w * 0.78f, h * 0.55f, w * 0.80f, h * 0.45f);
        hoodPath.cubicTo(w * 0.82f, h * 0.25f, w * 0.71f, h * 0.07f, w * 0.50f, h * 0.04f);
        hoodPath.close();
        canvas.drawPath(hoodPath, cloak);
        canvas.drawPath(hoodPath, edge);

        innerHood.reset();
        innerHood.moveTo(w * 0.50f, h * 0.14f);
        innerHood.cubicTo(w * 0.36f, h * 0.16f, w * 0.29f, h * 0.29f, w * 0.30f, h * 0.45f);
        innerHood.cubicTo(w * 0.31f, h * 0.53f, w * 0.39f, h * 0.58f, w * 0.50f, h * 0.59f);
        innerHood.cubicTo(w * 0.61f, h * 0.58f, w * 0.69f, h * 0.53f, w * 0.70f, h * 0.45f);
        innerHood.cubicTo(w * 0.71f, h * 0.29f, w * 0.64f, h * 0.16f, w * 0.50f, h * 0.14f);
        innerHood.close();
        canvas.drawPath(innerHood, face);

        leftEye.reset();
        leftEye.moveTo(w * 0.37f, h * 0.37f);
        leftEye.lineTo(w * 0.47f, h * 0.40f);
        leftEye.lineTo(w * 0.45f, h * 0.45f);
        leftEye.lineTo(w * 0.36f, h * 0.41f);
        leftEye.close();
        rightEye.reset();
        rightEye.moveTo(w * 0.63f, h * 0.37f);
        rightEye.lineTo(w * 0.53f, h * 0.40f);
        rightEye.lineTo(w * 0.55f, h * 0.45f);
        rightEye.lineTo(w * 0.64f, h * 0.41f);
        rightEye.close();
        canvas.drawPath(leftEye, eyeGlow);
        canvas.drawPath(rightEye, eyeGlow);
        canvas.drawPath(leftEye, eye);
        canvas.drawPath(rightEye, eye);

        canvas.drawText("N", w * 0.32f, h * 0.83f, emblem);
        drawTexture(canvas, w, h);
    }

    private void drawCity(Canvas canvas, int w, int h) {
        int blocks = 17;
        float bw = w / (float) blocks;
        for (int i = 0; i < blocks; i++) {
            float x = i * bw;
            float bh = h * (0.18f + ((i * 29) % 58) / 100f);
            float top = h - bh;
            canvas.drawRect(x, top, x + bw + 1, h, city);
            canvas.drawLine(x, top, x + bw, top, cityLine);
            for (int yy = (int) top + 6; yy < h - 3; yy += 9) {
                for (int xx = (int) x + 4; xx < x + bw - 3; xx += 8) {
                    if (((xx + yy + i) % 4) == 0) canvas.drawRect(xx, yy, xx + 2, yy + 2, window);
                }
            }
        }
    }

    private void drawTexture(Canvas canvas, int w, int h) {
        for (int y = 0; y < h; y += NeauxTheme.dp(getContext(), 3)) {
            canvas.drawLine(0, y, w, y, scan);
        }
        for (int i = 0; i < 9; i++) {
            int y = (int) (h * (0.08f + i * 0.105f));
            int x = (int) (w * (0.04f + ((i * 17) % 40) / 100f));
            int len = (int) (w * (0.10f + ((i * 13) % 20) / 100f));
            canvas.drawRect(x, y, Math.min(w, x + len), y + Math.max(1, NeauxTheme.dp(getContext(), 1)), glitch);
        }
    }
}
