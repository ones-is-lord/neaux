package app.neaux.assistant;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.ui.NeauxTheme;

import java.util.List;

import static app.neaux.assistant.Ui.*;

/** The shared Neaux event log: every module writes here. */
public class NeauxConsoleActivity extends Screen {
    private LinearLayout body;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.apply(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.addView(topBar(), full());
        scroll = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 32));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(protect(insets(root)));
    }

    private View topBar() {
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NeauxTheme.SURFACE);
        top.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        Button back = outlinedButton(this, "‹ BACK", NeauxTheme.PRIMARY);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView t = NeauxTheme.label(this, "CONSOLE", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
        Button clear = outlinedButton(this, "CLEAR", NeauxTheme.WARN);
        clear.setOnClickListener(v -> confirmSheet(this, "Clear console?",
                "This only clears the visible console log; the DGAF audit chain is separate and is never cleared.",
                "Clear", true, () -> {
                    NeauxStore.clearLog(this);
                    NeauxStore.log(this, "info", "console", "console cleared by user");
                    render();
                }));
        top.addView(clear);
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        List<String> lines = NeauxStore.tailLog(this, 500);
        if (lines.isEmpty()) {
            body.addView(NeauxTheme.mono(this, "No events yet.", 12, NeauxTheme.MUTED));
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String line : lines) sb.append(line).append('\n');
        TextView t = NeauxTheme.mono(this, sb.toString(), 10, NeauxTheme.TEXT2);
        t.setTextIsSelectable(true);
        body.addView(t);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }
}
