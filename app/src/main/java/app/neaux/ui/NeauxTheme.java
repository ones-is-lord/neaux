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
    public static final int BG = 0xFF050805;
    public static final int SURFACE = 0xFF0B120D;
    public static final int SURFACE2 = 0xFF101A13;
    public static final int PRIMARY = 0xFF00FF41;
    public static final int PRIMARY_DIM = 0xFF00A82B;
    public static final int SECONDARY = 0xFF00E5FF;
    public static final int DANGER = 0xFFFF3B30;
    public static final int WARN = 0xFFFFB000;
    public static final int TEXT = 0xFFB8FFC6;
    public static final int TEXT2 = 0xFF78C98A;
    public static final int MUTED = 0xFF4E8A5C;
    public static final int LINE = 0x5500FF41;
    public static final int GLOW = 0x3300FF41;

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

    public static Drawable grid(Context c) {
        return new NeauxGridDrawable(c);
    }

    public static GradientDrawable panel(Context c, int fill, boolean glow) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, 2));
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
