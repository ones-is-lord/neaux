package app.neaux.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import java.util.Locale;
import java.util.Random;

/**
 * The workstation's ASCII core panel: terminal frames, hex dumps and block-letter NEAUX. No mascot, no photograph:
 * the negative space is filled with generated machine text, like the reference plates.
 */
public final class NeauxHeroView extends View {
    private static final String[] NEAUX = {
            " _   _ _____ _   _ _   _",
            "| \\ | | ____| | | | | | |",
            "|  \\| |  _| | | | | | | |",
            "| |\\  | |___| |_| | |_| |",
            "|_| \\_|_____|\\___/ \\___/",
    };
    private static final String[] LOG = {
            "> boot neaux-core ........ OK",
            "> mount /dev/neural0 ..... OK",
            "> link github ............ WAIT",
            "> link huggingface ....... WAIT",
            "> model bus .............. IDLE",
            "> mcp registry ........... 0x04",
            "> permission matrix ...... 15/15",
            "> sandbox /root .......... RW",
            "> telemetry .............. LIVE",
            "> agent socket ........... OPEN",
    };
    private static final String[] HEX = {
            "00 4e 45 41 55 58 00 01", "02 0f a3 7c 11 9e 4d 00", "ff 00 32 7f 00 32 ff 01",
            "4e 45 41 55 58 2f 4f 53", "c0 de 00 32 13 37 be ef", "7f 45 4c 46 02 01 01 00",
    };

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scan = new Paint();
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);

    public NeauxHeroView(Context c) {
        super(c);
        // Drawn directly on the hardware canvas; no full-view software bitmap every frame.
        Typeface mono = Typeface.MONOSPACE;
        text.setTypeface(mono);
        text.setColor(NeauxTheme.PRIMARY);
        dim.setTypeface(mono);
        dim.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 125));
        line.setColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 80));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.8f)));
        scan.setColor(NeauxTheme.alpha(NeauxTheme.BG, 90));
        scan.setStrokeWidth(Math.max(1f, NeauxTheme.dp(c, 0.7f)));
        shadow.setColor(0x99000000);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY
                ? MeasureSpec.getSize(heightSpec) : NeauxTheme.dp(getContext(), 200);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.drawColor(NeauxTheme.BG);
        float pad = NeauxTheme.dp(getContext(), 8);
        halo.setShader(new RadialGradient(w * 0.56f, h * 0.28f, Math.max(w, h) * 0.72f,
                new int[]{NeauxTheme.alpha(NeauxTheme.PRIMARY, 20), 0x00000000}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, halo);
        canvas.drawRect(pad + NeauxTheme.dp(getContext(), 2), pad + NeauxTheme.dp(getContext(), 4),
                w - pad + NeauxTheme.dp(getContext(), 2), h - pad + NeauxTheme.dp(getContext(), 4), shadow);
        drawFrame(canvas, pad, pad, w - pad, h - pad);

        float small = Math.max(NeauxTheme.dp(getContext(), 6.5f), Math.min(NeauxTheme.dp(getContext(), 9),
                h / 26f));
        text.setTextSize(small);
        dim.setTextSize(small);
        float left = pad + NeauxTheme.dp(getContext(), 6);
        float top = pad + NeauxTheme.dp(getContext(), 13);
        float lh = small * 1.28f;

        canvas.drawText("+--[ NEAUX // ASCII CORE ]", left, top, text);
        canvas.drawText("--[ 0x4E454155 ]--", w - pad - NeauxTheme.dp(getContext(), 78), top, dim);
        if (w > NeauxTheme.dp(getContext(), 300)) {
            canvas.drawText("[ CORE OK ] [ MCP 04 ] [ MEM 0x1F ]", left, h - pad - NeauxTheme.dp(getContext(), 3), dim);
        }

        // Block-letter NEAUX along the bottom; the log and telemetry share the space above it.
        float artSize = Math.min(h * 0.11f, w / 14.5f);
        float artH = artSize * 5f * 1.02f;
        float artTop = h - pad - artH;
        int logLines = Math.max(2, (int) ((artTop - top - lh) / lh));
        float y = top + lh;
        for (int i = 0; i < Math.min(logLines, LOG.length); i++, y += lh) {
            canvas.drawText(LOG[i], left, y, i == 2 || i == 3 ? dim : text);
        }

        if (artSize > NeauxTheme.dp(getContext(), 4)) {
            Paint art = text;
            art.setTextSize(artSize);
            float artW = art.measureText(NEAUX[0]);
            float ax = Math.max(left, (w - artW) / 2f);
            float ay = artTop + artSize;
            for (String row : NEAUX) {
                canvas.drawText(row, ax, ay, art);
                ay += artSize * 1.02f;
            }
            art.setTextSize(small);
        }

        // Right-hand telemetry column.
        float rx = w * 0.66f;
        float ry = top + lh;
        canvas.drawText("[ TELEMETRY ]", rx, ry, text);
        ry += lh;
        for (int i = 0; i < 6 && ry < artTop - lh; i++, ry += lh) {
            canvas.drawText(HEX[i], rx, ry, dim);
        }
        if (ry < artTop - lh) {
            canvas.drawText("[ QUEUE ]", rx, ry, text);
            ry += lh;
            for (int i = 0; i < 3 && ry < artTop - lh; i++, ry += lh) {
                canvas.drawText(String.format(Locale.ROOT, "job-%02d  %s", i + 1,
                        i == 0 ? "RUN" : "WAIT"), rx, ry, i == 0 ? text : dim);
            }
        }

        // Hex rain in the gutter, deterministic so it doesn't flicker while scrolling.
        Random r = new Random(0x00ff32 + w * 31L + h);
        for (int i = 0; i < 28; i++) {
            float gx = pad + r.nextInt(Math.max(1, (int) (w - pad * 2)));
            float gy = pad + r.nextInt(Math.max(1, (int) (h - pad * 2)));
            canvas.drawText(Integer.toHexString(r.nextInt(0xffff)), gx, gy, dim);
        }
        for (float sy = 0; sy < h; sy += NeauxTheme.dp(getContext(), 3)) {
            canvas.drawLine(0, sy, w, sy, scan);
        }
    }

    private void drawFrame(Canvas canvas, float l, float t, float r, float b) {
        canvas.drawRect(l, t, r, b, line);
        float c = NeauxTheme.dp(getContext(), 10);
        canvas.drawLine(l, t, l + c, t, text);
        canvas.drawLine(l, t, l, t + c, text);
        canvas.drawLine(r, b, r - c, b, text);
        canvas.drawLine(r, b, r, b - c, text);
        canvas.drawLine(r, t, r - c, t, dim);
        canvas.drawLine(l, b, l + c, b, dim);
        for (int i = 0; i < 5; i++) {
            float x = r - NeauxTheme.dp(getContext(), 10) - i * NeauxTheme.dp(getContext(), 5);
            canvas.drawLine(x, t + NeauxTheme.dp(getContext(), 3), x + NeauxTheme.dp(getContext(), 3),
                    t + NeauxTheme.dp(getContext(), 7), dim);
        }
    }
}
