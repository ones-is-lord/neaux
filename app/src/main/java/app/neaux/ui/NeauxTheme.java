package app.neaux.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

/** The Matrix palette and small drawing helpers used by the Neaux workstation and module screens. */
public final class NeauxTheme {
    public static final int BG = 0xFF020402;
    public static final int SURFACE = 0xFF050B06;
    public static final int SURFACE2 = 0xFF08140A;
    public static final int PRIMARY = 0xFF00FF32;
    public static final int PRIMARY_DIM = 0xFF00A828;
    public static final int SECONDARY = 0xFF00D9E6;
    public static final int DANGER = 0xFFFF3B30;
    public static final int WARN = 0xFFFFB000;
    public static final int TEXT = 0xFFC8FFD2;
    public static final int TEXT2 = 0xFF7FCE8D;
    public static final int MUTED = 0xFF3F7D4C;
    public static final int LINE = 0x6600FF32;
    public static final int GLOW = 0x3300FF32;

    private NeauxTheme() {
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void apply(Activity a) {
        Window w = a.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        int flags = w.getDecorView().getSystemUiVisibility();
        flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        w.getDecorView().setSystemUiVisibility(flags);
    }

    /** Draw under the system bars; the screen's inset listener keeps its content clear of them. */
    public static void edgeToEdge(Activity a) {
        apply(a);
        Window w = a.getWindow();
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(w.getDecorView().getSystemUiVisibility()
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            w.setStatusBarColor(android.graphics.Color.TRANSPARENT);
            w.setNavigationBarColor(android.graphics.Color.TRANSPARENT);
            w.setNavigationBarDividerColor(android.graphics.Color.TRANSPARENT);
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                w.setNavigationBarContrastEnforced(false);
                w.setStatusBarContrastEnforced(false);
            }
        }
    }

    public static Drawable grid(Context c) {
        return new NeauxGridDrawable(c);
    }

    public static Drawable frame(Context c, boolean glow) {
        return new NeauxFrameDrawable(c, SURFACE, glow ? PRIMARY : LINE, glow);
    }

    public static Drawable frame(Context c, int fill, int line, boolean glow) {
        return new NeauxFrameDrawable(c, fill, line, glow, true);
    }

    public static Drawable frame(Context c, int fill, int line, boolean glow, boolean scanlines) {
        return new NeauxFrameDrawable(c, fill, line, glow, scanlines);
    }

    public static GradientDrawable panel(Context c, int fill, boolean glow) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, 1));
        d.setStroke(dp(c, 1), glow ? PRIMARY : LINE);
        return d;
    }

    public static GradientDrawable pill(Context c, int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, 999));
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    public static TextView mono(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE);
        return t;
    }

    public static TextView label(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        t.setLetterSpacing(0.08f);
        return t;
    }

    public static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    public static int mix(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(b) + (Color.red(a) - Color.red(b)) * t),
                Math.round(Color.green(b) + (Color.green(a) - Color.green(b)) * t),
                Math.round(Color.blue(b) + (Color.blue(a) - Color.blue(b)) * t));
    }
}
