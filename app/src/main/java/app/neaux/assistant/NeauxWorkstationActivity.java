package app.neaux.assistant;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.neaux.core.NeauxStore;
import app.neaux.dgaf.DgafManager;
import app.neaux.models.ModelCatalog;
import app.neaux.prompts.PromptStore;
import app.neaux.skills.SkillCatalog;
import app.neaux.ui.NeauxTheme;

import java.util.List;

import static app.neaux.assistant.Ui.*;

/** Neaux's launcher: a Matrix workstation shell over the chat, terminal and Neaux modules. */
public class NeauxWorkstationActivity extends Screen {
    private LinearLayout body;
    private Dialog menuDialog;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.apply(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        ScrollView sv = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 40));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(bottomNav(), full());
        setContentView(protect(insets(root)));
    }

    /** On-device navigation: the four places a user needs without hunting through the menus. */
    private View bottomNav() {
        LinearLayout nav = row(this);
        nav.setBackgroundColor(NeauxTheme.SURFACE);
        nav.setPaddingRelative(dp(this, 6), dp(this, 6), dp(this, 6), dp(this, 6));
        String[] glyphs = {"▣", "▤", ">_", "⚙"};
        String[] labels = {"WORK", "CHAT", "LOG", "SETUP"};
        Runnable[] actions = {
                this::render,
                () -> open(MainActivity.class),
                () -> open(NeauxConsoleActivity.class),
                () -> open(SetupActivity.class)
        };
        for (int i = 0; i < glyphs.length; i++) {
            final int which = i;
            LinearLayout item = column(this);
            item.setGravity(Gravity.CENTER);
            item.setPaddingRelative(0, dp(this, 4), 0, dp(this, 4));
            int color = i == 0 ? NeauxTheme.PRIMARY : NeauxTheme.MUTED;
            TextView g = NeauxTheme.label(this, glyphs[i], 14, color);
            g.setGravity(Gravity.CENTER);
            item.addView(g);
            TextView l = NeauxTheme.label(this, labels[i], 8, color);
            l.setGravity(Gravity.CENTER);
            item.addView(l);
            item.setOnClickListener(v -> actions[which].run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            nav.addView(item, lp);
        }
        return nav;
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        body.addView(header(), full());
        body.addView(wordmark(), gap(6));
        body.addView(menu(), gap(10));

        boolean active = DgafManager.isActive(this);
        if (active) body.addView(dgafBanner(), gap(8));

        int models = ModelCatalog.all(this).size();
        int skills = SkillCatalog.installed(this).size();
        String profile = PromptStore.defaultProfileId(this);
        TextView status = NeauxTheme.mono(this,
                "MODELS " + models + "  ·  SKILLS " + skills + "  ·  PROFILE " + (profile.isEmpty() ? "none" : profile)
                        + "  ·  DGAF " + (DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "PAUSED" : "ACTIVE") : "OFF"),
                10, NeauxTheme.TEXT2);
        status.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
        status.setPaddingRelative(dp(this, 10), dp(this, 6), dp(this, 10), dp(this, 6));
        body.addView(status, gap(8));

        body.addView(section("WORKSPACE"), gap(14));
        body.addView(pair(
                card("▣", "CHAT", "Chats, sessions and the agent", "OPEN", NeauxTheme.PRIMARY, () -> open(MainActivity.class)),
                card(">_", "CONSOLE", "Shared event log", "TAIL", NeauxTheme.SECONDARY, () -> open(NeauxConsoleActivity.class))
        ), gap(6));
        body.addView(pair(
                card("◈", "MODELS", "GGUF library and runability", models + " IMPORTED", NeauxTheme.PRIMARY, () -> open(NeauxModelsActivity.class)),
                card("≡", "PROMPTS", "Stack, profiles and preview", "EDIT", NeauxTheme.SECONDARY, () -> open(NeauxPromptsActivity.class))
        ), gap(6));
        body.addView(pair(
                card("✦", "SKILLS", "Installed, bundled, featured", skills + " INSTALLED", NeauxTheme.PRIMARY, () -> open(NeauxSkillsActivity.class)),
                card("⇄", "MCP", "Servers, catalog, provenance", "BROWSE", NeauxTheme.SECONDARY, () -> open(NeauxMcpActivity.class))
        ), gap(6));
        body.addView(pair(
                card("▲", "DGAF", "Experimental agency mode", DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "PAUSED" : "ACTIVE") : "OFF",
                        DgafManager.isActive(this) ? NeauxTheme.PRIMARY : NeauxTheme.MUTED, () -> open(NeauxDgafActivity.class)),
                card("▤", "FILES", "Browse Neaux's Linux files", "OPEN", NeauxTheme.SECONDARY, () -> open(FilesActivity.class))
        ), gap(6));
        body.addView(pair(
                card("⌘", "TERMINAL", "PTY terminal", "OPEN", NeauxTheme.SECONDARY, () -> open(TerminalActivity.class)),
                card("⚙", "SETUP", "Agents, access and settings", "OPEN", NeauxTheme.SECONDARY, () -> open(SetupActivity.class))
        ), gap(6));

        body.addView(section("TERMINAL PREVIEW"), gap(16));
        List<String> lines = NeauxStore.tailLog(this, 6);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) sb.append(line).append('\n');
        TextView tail = NeauxTheme.mono(this, sb.length() == 0 ? "[00:00:00] INFO console: no events yet" : sb.toString(),
                10, NeauxTheme.TEXT2);
        tail.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
        tail.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        tail.setTextIsSelectable(true);
        body.addView(tail, gap(6));

        TextView footer = NeauxTheme.mono(this,
                "matrix // neaux " + BuildInfo.VERSION + " · based on Buddy (Apache-2.0)",
                9, NeauxTheme.MUTED);
        footer.setGravity(Gravity.CENTER);
        body.addView(footer, gap(20));
    }

    private View header() {
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NeauxTheme.SURFACE);
        top.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        TextView logo = NeauxTheme.label(this, "N", 18, NeauxTheme.BG);
        logo.setBackground(NeauxTheme.panel(this, NeauxTheme.PRIMARY, true));
        logo.setGravity(Gravity.CENTER);
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 30), dp(this, 30)));
        top.addView(logo);
        TextView title = NeauxTheme.label(this, "NEAUX-OS v" + BuildInfo.VERSION, 12, NeauxTheme.PRIMARY);
        title.setPaddingRelative(dp(this, 8), 0, 0, 0);
        top.addView(title, weight1());
        TextView state = NeauxTheme.label(this,
                DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "◼ PAUSED" : "▲ DGAF") : "■ SAFE",
                10, DgafManager.isActive(this) ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
        top.addView(state);
        return top;
    }

    private View wordmark() {
        TextView t = NeauxTheme.label(this, "N E A U X", 30, NeauxTheme.PRIMARY);
        t.setGravity(Gravity.CENTER);
        t.setLetterSpacing(0.18f);
        t.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        t.setPaddingRelative(0, dp(this, 8), 0, dp(this, 8));
        return t;
    }

    private View menu() {
        LinearLayout row = row(this);
        String[] labels = {"SYS", "TOOLS", "MCP", "VIEW", "HELP"};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            TextView t = NeauxTheme.label(this, "▾ " + labels[i], 11, NeauxTheme.PRIMARY);
            t.setGravity(Gravity.CENTER);
            t.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
            t.setPaddingRelative(0, dp(this, 8), 0, dp(this, 8));
            t.setOnClickListener(v -> menuSheet(which));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) lp.setMarginStart(dp(this, 4));
            row.addView(t, lp);
        }
        return row;
    }

    private void menuSheet(int which) {
        LinearLayout c = column(this);
        String title;
        switch (which) {
            case 0:
                title = "SYSTEM";
                c.addView(action("Setup & agents", () -> open(SetupActivity.class)), gap(6));
                c.addView(action("DGAF mode", () -> open(NeauxDgafActivity.class)), gap(6));
                c.addView(action("Prompt stack", () -> open(NeauxPromptsActivity.class)), gap(6));
                c.addView(action("Model library", () -> open(NeauxModelsActivity.class)), gap(6));
                break;
            case 1:
                title = "TOOLS";
                c.addView(action("Chats", () -> open(MainActivity.class)), gap(6));
                c.addView(action("Terminal", () -> open(TerminalActivity.class)), gap(6));
                c.addView(action("Files", () -> open(FilesActivity.class)), gap(6));
                c.addView(action("Console", () -> open(NeauxConsoleActivity.class)), gap(6));
                break;
            case 2:
                title = "MCP";
                c.addView(action("MCP catalog", () -> open(NeauxMcpActivity.class)), gap(6));
                c.addView(action("Manage servers & registry", () -> open(McpServersActivity.class)), gap(6));
                break;
            case 3:
                title = "VIEW";
                c.addView(action("Console tail", () -> open(NeauxConsoleActivity.class)), gap(6));
                c.addView(action("Skills", () -> open(NeauxSkillsActivity.class)), gap(6));
                break;
            default:
                title = "HELP";
                c.addView(action("About Neaux", this::about), gap(6));
                c.addView(action("Verify DGAF audit", () -> {
                    Object[] v = DgafManager.verify(this);
                    aboutText("DGAF audit", (v[1] == Boolean.TRUE ? "✔ chain intact · " : "✖ chain broken · ")
                            + v[0] + " entries\n" + v[2]);
                }), gap(6));
                c.addView(action("Open user guide", () -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ones-is-lord/neaux")));
                    } catch (Exception ignored) {
                    }
                }), gap(6));
                break;
        }
        LinearLayout wrap = column(this);
        wrap.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        wrap.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, true));
        wrap.addView(NeauxTheme.label(this, title, 15, NeauxTheme.PRIMARY));
        wrap.addView(c, gap(10));
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.75f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        menuDialog = d;
        d.show();
    }

    private View action(String label, Runnable r) {
        TextView t = NeauxTheme.mono(this, "› " + label, 13, NeauxTheme.TEXT);
        t.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
        t.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        t.setOnClickListener(v -> {
            if (menuDialog != null && menuDialog.isShowing()) menuDialog.dismiss();
            r.run();
        });
        return t;
    }

    private void about() {
        aboutText("ABOUT NEAUX",
                "Neaux " + BuildInfo.VERSION + " · Android AI companion\n"
                        + "Based on Buddy Android by ghorbelhamdi (Apache-2.0).\n"
                        + "Neaux modifications Copyright 2026 Neaux contributors.\n\n"
                        + "DGAF is experimental and explicit opt-in. Android never lets an app grant itself special access.\n\n"
                        + "Docs: docs/neaux/ · License: Apache-2.0");
    }

    private void aboutText(String title, String text) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, true));
        c.addView(NeauxTheme.label(this, title, 15, NeauxTheme.PRIMARY));
        TextView t = NeauxTheme.mono(this, text, 11, NeauxTheme.TEXT2);
        t.setTextIsSelectable(true);
        c.addView(t, gap(8));
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(c);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.75f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        d.show();
    }

    private View dgafBanner() {
        LinearLayout c = row(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 8), dp(this, 8));
        c.setBackground(NeauxTheme.panel(this, NeauxTheme.DANGER, true));
        TextView t = NeauxTheme.label(this, "▲ DGAF ACTIVE", 11, Color.WHITE);
        c.addView(t, weight1());
        Button kill = outlinedButton(this, "KILL", Color.WHITE);
        kill.setOnClickListener(v -> confirmSheet(this, "Kill DGAF?",
                "Turns DGAF off immediately. The audit log stays.", "Kill DGAF", true, () -> {
                    DgafManager.kill(this, "workstation kill switch");
                    render();
                }));
        c.addView(kill);
        return c;
    }

    private View pair(View a, View b) {
        LinearLayout row = row(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        row.addView(a, lp);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        rp.setMarginStart(dp(this, 6));
        row.addView(b, rp);
        return row;
    }

    private View card(String glyph, String title, String sub, String status, int color, Runnable action) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 9), dp(this, 8), dp(this, 9), dp(this, 9));
        c.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, color == NeauxTheme.PRIMARY));
        c.setMinimumHeight(dp(this, 108));

        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(NeauxTheme.label(this, glyph, 13, NeauxTheme.PRIMARY));
        TextView t = NeauxTheme.label(this, title, 11, NeauxTheme.TEXT);
        t.setPaddingRelative(dp(this, 6), 0, 0, 0);
        bar.addView(t, weight1());
        bar.addView(NeauxTheme.mono(this, "□ ×", 9, NeauxTheme.MUTED));
        c.addView(bar);

        View line = new View(this);
        line.setBackgroundColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 40));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 1));
        lp.topMargin = dp(this, 6);
        c.addView(line, lp);

        c.addView(NeauxTheme.mono(this, sub, 10, NeauxTheme.MUTED), gap(5));
        TextView s = NeauxTheme.mono(this, status, 9, color);
        s.setBackground(NeauxTheme.pill(this, NeauxTheme.SURFACE2, NeauxTheme.alpha(color, 90)));
        s.setPaddingRelative(dp(this, 6), dp(this, 2), dp(this, 6), dp(this, 2));
        s.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.topMargin = dp(this, 6);
        c.addView(s, sp);
        c.setOnClickListener(v -> action.run());
        return c;
    }

    private void open(Class<? extends Activity> cls) {
        try {
            startActivity(new Intent(this, cls));
        } catch (Exception e) {
            NeauxStore.log(this, "error", "workstation", "cannot open " + cls.getSimpleName() + ": " + e.getMessage());
        }
    }

    private TextView section(String s) {
        return NeauxTheme.label(this, "▚ " + s, 12, NeauxTheme.SECONDARY);
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
