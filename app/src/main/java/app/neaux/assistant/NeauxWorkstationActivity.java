package app.neaux.assistant;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.dgaf.DgafManager;
import app.neaux.models.DeviceProfile;
import app.neaux.models.ModelCatalog;
import app.neaux.prompts.PromptStore;
import app.neaux.skills.SkillCatalog;
import app.neaux.ui.NeauxMapView;
import app.neaux.ui.NeauxTheme;
import app.neaux.ui.NeauxWordmarkView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static app.neaux.assistant.Ui.*;

/** The NEAUX cyberpunk workstation: fixed header, dropdowns, rail and live workspace panels. */
public class NeauxWorkstationActivity extends Screen implements ChatHub.Listener {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<String> terminalHistory = new ArrayList<>();
    private final StringBuilder terminalText = new StringBuilder();
    private final Map<String, View> panelViews = new HashMap<>();
    private SharedPreferences workspace;
    private ChatHub hub;
    private LinearLayout body;
    private ScrollView contentScroll;
    private LinearLayout content;
    private PopupWindow menuPopup;

    private LinearLayout assistantMessages;
    private TextView assistantStatus;
    private EditText assistantInput;
    private Button assistantSend, assistantStop;
    private LinearLayout terminalBody;
    private TextView terminalOutput;
    private ScrollView terminalScroll;
    private EditText terminalInput;
    private LinearLayout agentsBody;
    private LinearLayout mcpBody;
    private TextView mcpStatus;
    private LinearLayout monitorBody;
    private LinearLayout logBody;
    private ScrollView logScroll;
    private TextView bottomAgent, bottomAndroid, bottomTask, bottomNet;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.edgeToEdge(this);
        workspace = getSharedPreferences("neaux_workspace", MODE_PRIVATE);
        hub = ChatHub.get(this);
        body = column(this);
        body.setBackground(NeauxTheme.grid(this));
        setContentView(protect(insets(body)));
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hub.addListener(this);
        if (GitHub.login == null && Linux.installed(this)) GitHub.refresh(this);
        OnPhone.sync(this);
        render();
        if (Linux.installed(this)) {
            for (Account a : Account.ALL) a.refreshIfStale(this);
            main.postDelayed(this::renderAgents, 1200);
        }
    }

    @Override
    protected void onPause() {
        hub.removeListener(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onChatsChanged() {
        if (isFinishing() || isDestroyed()) return;
        renderAssistant();
        renderBottom();
    }

    @Override
    public void onMessage(Sessions.Session ses, Sessions.Msg msg) {
        if (isFinishing() || isDestroyed()) return;
        renderAssistant();
        renderBottom();
    }

    // ------------------------------------------------------------------ shell

    private void render() {
        body.removeAllViews();
        panelViews.clear();
        body.addView(header(), full());
        body.addView(navRow(), gap(4));
        LinearLayout main = row(this);
        main.setGravity(Gravity.TOP);
        main.addView(rail(), new LinearLayout.LayoutParams(railWidth(), LinearLayout.LayoutParams.MATCH_PARENT));
        contentScroll = new ScrollView(this);
        contentScroll.setFillViewport(true);
        content = column(this);
        content.setPaddingRelative(dp(this, 5), dp(this, 5), dp(this, 6), dp(this, 12));
        contentScroll.addView(content);
        main.addView(contentScroll, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        body.addView(main, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        body.addView(bottomStrip(), full());
        buildPanels();
        renderAssistant();
        renderAgents();
        renderMcp();
        renderMonitor();
        renderLog();
        renderBottom();
    }

    private int railWidth() {
        return dp(this, isTablet() ? 68 : 54);
    }

    private boolean isTablet() {
        return getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    private boolean grid() {
        String mode = workspace.getString("layout", "auto");
        if ("grid".equals(mode)) return true;
        if ("stack".equals(mode)) return false;
        return isTablet();
    }

    private View header() {
        LinearLayout h = column(this);
        h.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        h.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 5));

        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.neaux_mascot);
        mark.setScaleType(ImageView.ScaleType.CENTER_CROP);
        top.addView(mark, new LinearLayout.LayoutParams(dp(this, 30), dp(this, 30)));
        TextView os = NeauxTheme.label(this, "NEAUX-OS v" + BuildInfo.VERSION, 10, NeauxTheme.PRIMARY);
        os.setPaddingRelative(dp(this, 6), 0, 0, 0);
        top.addView(os, weight1());
        String clock = new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date());
        TextView time = NeauxTheme.mono(this, clock, 10, NeauxTheme.TEXT);
        top.addView(time);
        TextView wifi = NeauxTheme.mono(this, "≋ " + network(), 9, NeauxTheme.SECONDARY);
        wifi.setPaddingRelative(dp(this, 8), 0, dp(this, 8), 0);
        top.addView(wifi);
        int battery = -1;
        android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);
        if (bm != null) battery = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        TextView batt = NeauxTheme.mono(this, (battery >= 0 ? battery + "%" : "?") + " ▮", 9,
                battery >= 20 ? NeauxTheme.PRIMARY : NeauxTheme.WARN);
        top.addView(batt);
        h.addView(top, full());

        NeauxWordmarkView word = new NeauxWordmarkView(this);
        word.setWord("NEAUX");
        h.addView(word, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 76)));

        String login = GitHub.login;
        String state = login == null ? "○ LINK GITHUB" : login.isEmpty() ? "○ LINK GITHUB" : "● @" + login;
        String dgaf = DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "DGAF PAUSED" : "DGAF ACTIVE") : "SAFE MODE";
        TextView tag = NeauxTheme.mono(this, "AN AGENT FOR ANDROID // " + state + " // " + dgaf, 8, NeauxTheme.TEXT2);
        tag.setGravity(Gravity.CENTER);
        tag.setLetterSpacing(0.08f);
        tag.setSingleLine(true);
        tag.setEllipsize(TextUtils.TruncateAt.END);
        tag.setOnClickListener(v -> open(GitHubActivity.class));
        h.addView(tag, full());
        return h;
    }

    private View navRow() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = row(this);
        row.setPaddingRelative(dp(this, 2), 0, dp(this, 2), 0);
        String[] labels = {"SYS", "TOOLS", "MCP", "VIEW", "HELP"};
        String[] glyphs = {"⌂", "⌬", "⬡", "▤", "?"};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            TextView t = NeauxTheme.label(this, glyphs[i] + " " + labels[i] + " ▾", 10, NeauxTheme.PRIMARY);
            t.setGravity(Gravity.CENTER);
            t.setPaddingRelative(dp(this, 9), dp(this, 8), dp(this, 9), dp(this, 8));
            t.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false, false));
            t.setOnClickListener(v -> showMenu(which, t));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.setMarginStart(dp(this, 3));
            row.addView(t, lp);
        }
        TextView hazard = NeauxTheme.label(this, "/////", 11, NeauxTheme.PRIMARY);
        hazard.setLetterSpacing(0.2f);
        hazard.setGravity(Gravity.CENTER);
        hazard.setPaddingRelative(dp(this, 10), dp(this, 4), dp(this, 10), dp(this, 4));
        hazard.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT);
        hp.setMarginStart(dp(this, 5));
        row.addView(hazard, hp);
        hs.addView(row);
        return hs;
    }

    private View rail() {
        LinearLayout rail = column(this);
        rail.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        rail.setBackgroundColor(NeauxTheme.SURFACE);
        rail.setPaddingRelative(dp(this, 2), dp(this, 6), dp(this, 2), dp(this, 4));
        ImageView face = new ImageView(this);
        face.setImageResource(R.drawable.neaux_mascot);
        face.setScaleType(ImageView.ScaleType.CENTER_CROP);
        rail.addView(face, new LinearLayout.LayoutParams(dp(this, isTablet() ? 46 : 38), dp(this, isTablet() ? 46 : 38)));
        String[] glyphs = {"▤", ">_", "◎", "⚙", "♲", "#", "⌬"};
        String[] labels = {"/root", "term", "net", "sys", "trash", "chat", "cfg"};
        for (int i = 0; i < glyphs.length; i++) {
            final int which = i;
            LinearLayout item = column(this);
            item.setGravity(Gravity.CENTER);
            item.setPaddingRelative(0, dp(this, 4), 0, dp(this, 3));
            item.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
            TextView g = NeauxTheme.label(this, glyphs[i], isTablet() ? 18 : 15, NeauxTheme.PRIMARY);
            g.setGravity(Gravity.CENTER);
            item.addView(g);
            TextView l = NeauxTheme.mono(this, labels[i], 7, NeauxTheme.MUTED);
            l.setGravity(Gravity.CENTER);
            item.addView(l);
            item.setOnClickListener(v -> railAction(which));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(this, isTablet() ? 58 : 50));
            lp.topMargin = dp(this, 3);
            rail.addView(item, lp);
        }
        return rail;
    }

    private void railAction(int which) {
        switch (which) {
            case 0:
                if (contentScroll != null) contentScroll.smoothScrollTo(0, 0);
                break;
            case 1:
                scrollToPanel("terminal");
                break;
            case 2:
                scrollToPanel("mcp");
                break;
            case 3:
                open(NeauxDiagnosticsActivity.class);
                break;
            case 4:
                open(FilesActivity.class);
                break;
            case 5:
                scrollToPanel("assistant");
                break;
            default:
                open(SetupActivity.class);
                break;
        }
    }

    private View bottomStrip() {
        LinearLayout strip = row(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPaddingRelative(dp(this, 4), dp(this, 4), dp(this, 4), dp(this, 4));
        strip.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE2, NeauxTheme.PRIMARY, true, false));
        bottomAgent = cell(strip, "AGENT", 0);
        bottomAndroid = cell(strip, "ANDROID", 1);
        bottomTask = cell(strip, "TASK", 2);
        bottomNet = cell(strip, "NET", 3);
        return strip;
    }

    private TextView cell(LinearLayout strip, String label, int index) {
        LinearLayout c = column(this);
        c.setGravity(Gravity.CENTER);
        c.setPaddingRelative(dp(this, 2), dp(this, 1), dp(this, 2), dp(this, 1));
        TextView l = NeauxTheme.mono(this, label, 7, NeauxTheme.MUTED);
        l.setGravity(Gravity.CENTER);
        c.addView(l);
        TextView v = NeauxTheme.mono(this, "…", 9, NeauxTheme.PRIMARY);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        if (index > 0) lp.setMarginStart(dp(this, 2));
        strip.addView(c, lp);
        return v;
    }

    // ------------------------------------------------------------------ panels

    private void buildPanels() {
        content.removeAllViews();
        List<View> list = new ArrayList<>();
        if (visible("assistant")) list.add(panel("assistant", "NEAUX ASSISTANT", assistantPanel(), 238));
        if (visible("terminal")) list.add(panel("terminal", "TERMINAL // ALPINE", terminalPanel(), 215));
        if (visible("agents")) list.add(panel("agents", "CODING AGENTS // INSTALL", agentsPanel(), 190));
        if (visible("mcp")) list.add(panel("mcp", "MCP SERVERS", mcpPanel(), 195));
        if (visible("monitor")) list.add(panel("monitor", "SYSTEM MONITOR", monitorPanel(), 205));
        if (visible("map")) list.add(panel("map", "NETWORK // GLOBAL", mapPanel(), 158));
        if (visible("log")) list.add(panel("log", "ACTIVITY LOG", logPanel(), 170));
        if (list.isEmpty()) {
            content.addView(NeauxTheme.mono(this, "All panels are hidden. VIEW ▾ → Panel visibility.", 11, NeauxTheme.WARN));
            return;
        }
        if (!grid()) {
            addPhone("assistant");
            addPhone("terminal");
            addPhone("agents");
            View mcp = panelViews.get("mcp"), monitor = panelViews.get("monitor");
            if (mcp != null && monitor != null) {
                LinearLayout pair = row(this);
                pair.setGravity(Gravity.TOP);
                pair.addView(mcp, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                mp.setMarginStart(dp(this, 5));
                pair.addView(monitor, mp);
                content.addView(pair, gap(6));
            } else {
                if (mcp != null) content.addView(mcp, gap(6));
                if (monitor != null) content.addView(monitor, gap(6));
            }
            addPhone("map");
            addPhone("log");
            return;
        }
        for (int i = 0; i < list.size(); i += 2) {
            LinearLayout row = row(this);
            row.setGravity(Gravity.TOP);
            View a = list.get(i);
            row.addView(a, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            if (i + 1 < list.size()) {
                View b = list.get(i + 1);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                bp.setMarginStart(dp(this, 6));
                row.addView(b, bp);
            }
            content.addView(row, gap(6));
        }
    }

    private View panel(String id, String title, View body, int minHeight) {
        LinearLayout c = column(this);
        c.setMinimumHeight(dp(this, minHeight));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false));
        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 5), dp(this, 4));
        TextView t = NeauxTheme.label(this, "▚ " + title, 10, NeauxTheme.PRIMARY);
        bar.addView(t, weight1());
        TextView hazard = NeauxTheme.mono(this, "////", 8, NeauxTheme.PRIMARY_DIM);
        hazard.setLetterSpacing(0.18f);
        hazard.setPaddingRelative(0, 0, dp(this, 6), 0);
        bar.addView(hazard);
        TextView min = NeauxTheme.mono(this, "−", 12, NeauxTheme.MUTED);
        min.setPaddingRelative(dp(this, 4), 0, dp(this, 6), 0);
        min.setOnClickListener(v -> {
            body.setVisibility(body.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            min.setText(body.getVisibility() == View.VISIBLE ? "−" : "+");
        });
        bar.addView(min);
        TextView max = NeauxTheme.mono(this, "□", 11, NeauxTheme.MUTED);
        max.setPaddingRelative(dp(this, 6), 0, dp(this, 6), 0);
        max.setOnClickListener(v -> scrollToPanel(id));
        bar.addView(max);
        TextView close = NeauxTheme.mono(this, "×", 13, NeauxTheme.DANGER);
        close.setPaddingRelative(dp(this, 4), 0, dp(this, 3), 0);
        close.setOnClickListener(v -> {
            setVisible(id, false);
            render();
        });
        bar.addView(close);
        c.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 65));
        c.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 1)));
        c.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        panelViews.put(id, c);
        return c;
    }

    private View assistantPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 6), dp(this, 8), dp(this, 8));
        LinearLayout status = row(this);
        assistantStatus = NeauxTheme.mono(this, "○ IDLE", 9, NeauxTheme.MUTED);
        status.addView(assistantStatus, weight1());
        Button open = outlinedButton(this, "OPEN", NeauxTheme.SECONDARY);
        open.setOnClickListener(v -> openChat());
        status.addView(open);
        c.addView(status, full());

        assistantMessages = column(this);
        assistantMessages.setPaddingRelative(0, dp(this, 3), 0, dp(this, 3));
        c.addView(assistantMessages, gap(3));

        LinearLayout compose = row(this);
        assistantInput = new EditText(this);
        assistantInput.setHint("Message NEAUX…");
        assistantInput.setHintTextColor(NeauxTheme.MUTED);
        assistantInput.setTextColor(NeauxTheme.TEXT);
        assistantInput.setTypeface(android.graphics.Typeface.MONOSPACE);
        assistantInput.setTextSize(11);
        assistantInput.setMaxLines(3);
        assistantInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        assistantInput.setBackground(NeauxTheme.frame(this, NeauxTheme.BG, NeauxTheme.LINE, false, false));
        assistantInput.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 5));
        compose.addView(assistantInput, new LinearLayout.LayoutParams(0, dp(this, 42), 1));
        assistantSend = outlinedButton(this, "SEND", NeauxTheme.PRIMARY);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 42));
        sp.setMarginStart(dp(this, 4));
        assistantSend.setOnClickListener(v -> sendAssistant());
        compose.addView(assistantSend, sp);
        assistantStop = outlinedButton(this, "STOP", NeauxTheme.DANGER);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 42));
        stp.setMarginStart(dp(this, 4));
        assistantStop.setOnClickListener(v -> stopAssistant());
        compose.addView(assistantStop, stp);
        c.addView(compose, gap(4));
        return c;
    }

    private View terminalPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 7), dp(this, 5), dp(this, 7), dp(this, 7));
        if (terminalText.length() == 0) {
            terminalText.append("NEAUX SHELL // Alpine Linux // /root\n");
            terminalText.append("Type a command and press RUN, or open TTY for the full terminal.\n");
            List<String> recent = NeauxStore.tailLog(this, 5);
            for (String line : recent) terminalText.append(line).append('\n');
            terminalText.append("$ ");
        }
        terminalScroll = new ScrollView(this);
        terminalOutput = NeauxTheme.mono(this, terminalText.toString(), 9, NeauxTheme.TEXT2);
        terminalOutput.setTextIsSelectable(true);
        terminalOutput.setTypeface(android.graphics.Typeface.MONOSPACE);
        terminalOutput.setMovementMethod(new ScrollingMovementMethod());
        terminalScroll.addView(terminalOutput);
        c.addView(terminalScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 125)));

        LinearLayout row = row(this);
        terminalInput = new EditText(this);
        terminalInput.setHint("$ command");
        terminalInput.setHintTextColor(NeauxTheme.MUTED);
        terminalInput.setTextColor(NeauxTheme.PRIMARY);
        terminalInput.setTypeface(android.graphics.Typeface.MONOSPACE);
        terminalInput.setTextSize(11);
        terminalInput.setSingleLine(true);
        terminalInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        terminalInput.setBackground(NeauxTheme.frame(this, NeauxTheme.BG, NeauxTheme.LINE, false, false));
        terminalInput.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 5));
        terminalInput.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO) {
                runTerminal();
                return true;
            }
            return false;
        });
        row.addView(terminalInput, new LinearLayout.LayoutParams(0, dp(this, 38), 1));
        Button run = outlinedButton(this, "RUN", NeauxTheme.PRIMARY);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 38));
        rp.setMarginStart(dp(this, 4));
        run.setOnClickListener(v -> runTerminal());
        row.addView(run, rp);
        Button open = outlinedButton(this, "TTY", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 38));
        op.setMarginStart(dp(this, 4));
        open.setOnClickListener(v -> open(TerminalActivity.class));
        row.addView(open, op);
        c.addView(row, gap(4));
        return c;
    }

    private View agentsPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 7));
        LinearLayout actions = row(this);
        actions.addView(NeauxTheme.mono(this, "AGENTS RUN INSIDE NEAUX LINUX", 9, NeauxTheme.MUTED), weight1());
        Button setup = outlinedButton(this, "SETUP", NeauxTheme.PRIMARY);
        setup.setOnClickListener(v -> openPage("agents"));
        actions.addView(setup);
        Button refresh = outlinedButton(this, "REFRESH", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 38));
        rp.setMarginStart(dp(this, 4));
        refresh.setOnClickListener(v -> {
            for (Account a : Account.ALL) a.refreshIfStale(this);
            main.postDelayed(this::renderAgents, 900);
        });
        actions.addView(refresh, rp);
        c.addView(actions);
        agentsBody = column(this);
        c.addView(agentsBody, gap(3));
        return c;
    }

    private View mcpPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 7));
        LinearLayout actions = row(this);
        mcpStatus = NeauxTheme.mono(this, "", 9, NeauxTheme.MUTED);
        actions.addView(mcpStatus, weight1());
        Button market = outlinedButton(this, "MARKET", NeauxTheme.SECONDARY);
        market.setOnClickListener(v -> open(NeauxMcpActivity.class));
        actions.addView(market);
        Button add = outlinedButton(this, "ADD", NeauxTheme.PRIMARY);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 38));
        ap.setMarginStart(dp(this, 4));
        add.setOnClickListener(v -> open(McpServersActivity.class));
        actions.addView(add, ap);
        c.addView(actions);
        mcpBody = column(this);
        c.addView(mcpBody, gap(3));
        return c;
    }

    private View monitorPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 7));
        LinearLayout actions = row(this);
        actions.addView(NeauxTheme.mono(this, "LIVE DEVICE TELEMETRY", 9, NeauxTheme.MUTED), weight1());
        Button refresh = outlinedButton(this, "REFRESH", NeauxTheme.SECONDARY);
        refresh.setOnClickListener(v -> renderMonitor());
        actions.addView(refresh);
        c.addView(actions);
        monitorBody = column(this);
        c.addView(monitorBody, gap(3));
        return c;
    }

    private View mapPanel() {
        LinearLayout c = row(this);
        c.setPaddingRelative(dp(this, 5), dp(this, 5), dp(this, 5), dp(this, 5));
        NeauxMapView map = new NeauxMapView(this);
        c.addView(map, new LinearLayout.LayoutParams(0, dp(this, 135), 1));
        LinearLayout labels = column(this);
        labels.setGravity(Gravity.CENTER_VERTICAL);
        labels.setPaddingRelative(dp(this, 7), 0, 0, 0);
        String[] values = {"ONLINE", "GLOBAL", "SYNC", "ACTIVE", "NEAUX"};
        for (int i = 0; i < values.length; i++) {
            TextView t = NeauxTheme.mono(this, values[i], 8, i == 4 ? NeauxTheme.PRIMARY : NeauxTheme.TEXT2);
            t.setPaddingRelative(0, dp(this, 2), 0, dp(this, 2));
            labels.addView(t);
        }
        c.addView(labels, new LinearLayout.LayoutParams(dp(this, 64), LinearLayout.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private View logPanel() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 7));
        LinearLayout actions = row(this);
        actions.addView(NeauxTheme.mono(this, "NEAUX EVENT STREAM", 9, NeauxTheme.MUTED), weight1());
        Button open = outlinedButton(this, "CONSOLE", NeauxTheme.SECONDARY);
        open.setOnClickListener(v -> open(NeauxConsoleActivity.class));
        actions.addView(open);
        c.addView(actions);
        logScroll = new ScrollView(this);
        logBody = column(this);
        logScroll.addView(logBody);
        c.addView(logScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 112)));
        return c;
    }

    // ------------------------------------------------------------------ live content

    private void renderAssistant() {
        if (assistantMessages == null) return;
        assistantMessages.removeAllViews();
        Sessions.Session s = hub.sessions.current;
        if (s == null) {
            assistantStatus.setText("○ NO CHAT · SEND TO START");
            assistantStatus.setTextColor(NeauxTheme.MUTED);
            assistantMessages.addView(NeauxTheme.mono(this,
                    "No conversation yet. Type below; Neaux creates a chat and starts the configured agent.", 10, NeauxTheme.MUTED));
            if (assistantStop != null) assistantStop.setEnabled(false);
            return;
        }
        assistantStatus.setText((s.running ? "● STREAMING" : "○ IDLE") + " · " + s.brainName()
                + (s.model == null || s.model.isEmpty() ? "" : " · " + s.model));
        assistantStatus.setTextColor(s.running ? NeauxTheme.PRIMARY : NeauxTheme.SECONDARY);
        if (assistantStop != null) assistantStop.setEnabled(s.running);
        if (s.messages.isEmpty()) {
            assistantMessages.addView(NeauxTheme.mono(this, "Ready. " + s.brainName() + " is waiting.", 10, NeauxTheme.MUTED));
            return;
        }
        int from = Math.max(0, s.messages.size() - 7);
        for (int i = from; i < s.messages.size(); i++) {
            Sessions.Msg m = s.messages.get(i);
            String who = m.kind == Bubble.Kind.USER ? "YOU" : m.kind == Bubble.Kind.BUDDY ? "NEAUX" : "SYS";
            int color = m.kind == Bubble.Kind.USER ? NeauxTheme.SECONDARY
                    : m.kind == Bubble.Kind.ERROR ? NeauxTheme.DANGER : NeauxTheme.TEXT;
            TextView line = NeauxTheme.mono(this, who + " // " + m.label(), 9, color);
            line.setMaxLines(3);
            line.setEllipsize(TextUtils.TruncateAt.END);
            line.setPaddingRelative(dp(this, 3), dp(this, 2), dp(this, 3), dp(this, 2));
            assistantMessages.addView(line, full());
            View div = new View(this);
            div.setBackgroundColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 35));
            assistantMessages.addView(div, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 1)));
        }
    }

    private void sendAssistant() {
        if (assistantInput == null) return;
        String text = assistantInput.getText().toString().trim();
        if (text.isEmpty()) return;
        Sessions.Session s = hub.sessions.current;
        if (s == null) s = hub.create(Prefs.backend(this), true);
        if (s.running) {
            Toast.makeText(this, "Agent is working. Stop it first or wait.", Toast.LENGTH_SHORT).show();
            return;
        }
        String err = hub.send(s, text);
        if (err != null) {
            Toast.makeText(this, err, Toast.LENGTH_LONG).show();
            NeauxStore.log(this, "error", "assistant", err);
            return;
        }
        assistantInput.setText("");
        renderAssistant();
        renderBottom();
    }

    private void stopAssistant() {
        Sessions.Session s = hub.sessions.current;
        if (s != null) hub.stop(s);
        renderAssistant();
        renderBottom();
    }

    private void openChat() {
        Sessions.Session s = hub.sessions.current;
        if (s == null) {
            Toast.makeText(this, "No chat yet. Send a message first.", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, ChatActivity.class).putExtra("id", s.id));
    }

    private void runTerminal() {
        if (terminalInput == null) return;
        String cmd = terminalInput.getText().toString().trim();
        if (cmd.isEmpty()) return;
        terminalHistory.add(cmd);
        if (terminalHistory.size() > 40) terminalHistory.remove(0);
        terminalInput.setText("");
        appendTerminal("\n$ " + cmd + "\n");
        if (!Linux.installed(this)) {
            appendTerminal("[alpine linux is not installed; open Setup to install it]\n");
            return;
        }
        final Context app = getApplicationContext();
        new Thread(() -> {
            String out;
            try {
                out = Linux.exec(app, cmd, 60);
            } catch (Exception e) {
                out = "[error] " + e.getMessage();
            }
            final String result = out;
            main.post(() -> appendTerminal(result + "\n"));
        }, "neaux-terminal").start();
    }

    private void appendTerminal(String s) {
        terminalText.append(s);
        if (terminalText.length() > 60000) terminalText.delete(0, terminalText.length() - 50000);
        if (terminalOutput != null) terminalOutput.setText(terminalText.toString());
        if (terminalScroll != null) terminalScroll.post(() -> terminalScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void renderAgents() {
        if (agentsBody == null) return;
        agentsBody.removeAllViews();
        for (Account a : Account.ALL) {
            LinearLayout r = row(this);
            r.setPaddingRelative(dp(this, 4), dp(this, 3), dp(this, 4), dp(this, 3));
            r.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
            String status;
            int color;
            switch (a.step) {
                case SIGNED_IN:
                    status = "● READY";
                    color = NeauxTheme.PRIMARY;
                    break;
                case NEED_INSTALL:
                    status = "○ INSTALL";
                    color = NeauxTheme.WARN;
                    break;
                case INSTALLING:
                    status = "◌ INSTALLING";
                    color = NeauxTheme.SECONDARY;
                    break;
                case WAITING_BROWSER:
                    status = "◌ SIGN IN";
                    color = NeauxTheme.SECONDARY;
                    break;
                case SIGNED_OUT:
                    status = "○ SIGN IN";
                    color = NeauxTheme.TEXT2;
                    break;
                case ERROR:
                    status = "! ERROR";
                    color = NeauxTheme.DANGER;
                    break;
                default:
                    status = "… CHECK";
                    color = NeauxTheme.MUTED;
                    break;
            }
            TextView dot = NeauxTheme.mono(this, status, 8, color);
            r.addView(dot);
            LinearLayout t = column(this);
            t.setPaddingRelative(dp(this, 6), 0, 0, 0);
            t.addView(NeauxTheme.mono(this, a.name(), 10, NeauxTheme.TEXT));
            t.addView(NeauxTheme.mono(this, a.version == null || a.version.isEmpty() ? "tap to install or sign in" : "v" + a.version,
                    8, NeauxTheme.MUTED));
            r.addView(t, weight1());
            r.setOnClickListener(v -> openPage("agents"));
            agentsBody.addView(r, gap(2));
        }
    }

    private void renderMcp() {
        if (mcpBody == null) return;
        mcpBody.removeAllViews();
        List<McpServers.S> all = McpServers.all();
        if (mcpStatus != null) mcpStatus.setText(all.size() + " SERVERS · " + (all.isEmpty() ? "NONE" : "CONFIGURED"));
        if (all.isEmpty()) {
            mcpBody.addView(NeauxTheme.mono(this,
                    "No MCP servers. Add a remote endpoint or browse the marketplace.", 10, NeauxTheme.MUTED));
            return;
        }
        for (McpServers.S s : all) {
            LinearLayout r = row(this);
            r.setPaddingRelative(dp(this, 4), dp(this, 3), dp(this, 4), dp(this, 3));
            r.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
            TextView dot = NeauxTheme.mono(this, s.on ? "●" : "○", 11, s.on ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
            r.addView(dot);
            LinearLayout t = column(this);
            t.setPaddingRelative(dp(this, 5), 0, 0, 0);
            t.addView(NeauxTheme.mono(this, s.id, 10, NeauxTheme.TEXT));
            t.addView(NeauxTheme.mono(this, (s.host().isEmpty() ? "remote" : s.host()) + " · "
                    + (s.on ? "ONLINE" : "OFF") + " · " + s.tools.length() + " tools", 8, NeauxTheme.MUTED));
            r.addView(t, weight1());
            r.setOnClickListener(v -> open(McpServersActivity.class));
            mcpBody.addView(r, gap(2));
        }
    }

    private void renderMonitor() {
        if (monitorBody == null) return;
        monitorBody.removeAllViews();
        ActivityManager am = getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(mi);
        long free = 0;
        try {
            StatFs sf = new StatFs(getFilesDir().getAbsolutePath());
            free = sf.getAvailableBytes();
        } catch (Exception ignored) {
        }
        metric("RAM", DeviceProfile.bytes(mi.availMem) + " / " + DeviceProfile.bytes(mi.totalMem),
                pct(mi.totalMem - mi.availMem, mi.totalMem), NeauxTheme.PRIMARY);
        metric("STORAGE", DeviceProfile.bytes(free) + " free", -1, NeauxTheme.SECONDARY);
        metric("CPU", Runtime.getRuntime().availableProcessors() + " cores · " + Build.SUPPORTED_ABIS[0],
                -1, NeauxTheme.TEXT2);
        int battery = -1;
        android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);
        if (bm != null) battery = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        metric("BATTERY", battery >= 0 ? battery + "%" : "unknown", battery >= 0 ? battery : -1,
                battery >= 20 ? NeauxTheme.PRIMARY : NeauxTheme.WARN);
        metric("NETWORK", network(), -1, NeauxTheme.SECONDARY);
        metric("AGENT", NeauxService.get() != null ? "ONLINE / ACCESS ON" : "OFFLINE / ACCESS OFF", -1,
                NeauxService.get() != null ? NeauxTheme.PRIMARY : NeauxTheme.DANGER);
        metric("TASK", hub.runningCount() + " running · " + OnPhone.downloaded(this).size() + " local model(s)", -1,
                hub.runningCount() > 0 ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
        metric("DGAF", DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "PAUSED" : "ACTIVE") : "SAFE",
                -1, DgafManager.isActive(this) ? NeauxTheme.DANGER : NeauxTheme.MUTED);
    }

    private void metric(String label, String value, int percent, int color) {
        LinearLayout r = column(this);
        r.setPaddingRelative(dp(this, 2), dp(this, 2), dp(this, 2), dp(this, 2));
        LinearLayout line = row(this);
        TextView l = NeauxTheme.mono(this, label, 9, NeauxTheme.MUTED);
        line.addView(l);
        TextView v = NeauxTheme.mono(this, value, 9, color);
        v.setGravity(Gravity.END);
        line.addView(v, weight1());
        r.addView(line);
        if (percent >= 0) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(Math.max(0, Math.min(100, percent)));
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 3));
            bp.topMargin = dp(this, 2);
            r.addView(bar, bp);
        }
        monitorBody.addView(r, gap(1));
    }

    private void renderLog() {
        if (logBody == null) return;
        logBody.removeAllViews();
        List<String> lines = NeauxStore.tailLog(this, 30);
        if (lines.isEmpty()) {
            logBody.addView(NeauxTheme.mono(this, "No events yet.", 9, NeauxTheme.MUTED));
            return;
        }
        for (String line : lines) {
            int color = line.contains(" ERROR ") ? NeauxTheme.DANGER
                    : line.contains(" WARN ") ? NeauxTheme.WARN : NeauxTheme.TEXT2;
            TextView t = NeauxTheme.mono(this, line, 8, color);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            logBody.addView(t, full());
        }
        if (logScroll != null) logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void renderBottom() {
        if (bottomAgent == null) return;
        boolean access = NeauxService.get() != null;
        int running = hub.runningCount();
        bottomAgent.setText(running > 0 ? "WORKING " + running : access ? "ONLINE" : "OFFLINE");
        bottomAgent.setTextColor(running > 0 || access ? NeauxTheme.PRIMARY : NeauxTheme.DANGER);
        bottomAndroid.setText(access ? "ACCESS ON" : "ACCESS OFF");
        bottomAndroid.setTextColor(access ? NeauxTheme.PRIMARY : NeauxTheme.WARN);
        Sessions.Session s = hub.sessions.current;
        bottomTask.setText(s == null ? "NO TASK" : s.running ? "RUNNING" : "IDLE");
        bottomTask.setTextColor(s != null && s.running ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
        bottomNet.setText(network());
        bottomNet.setTextColor(NeauxTheme.SECONDARY);
    }

    private String network() {
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        if (cm == null) return "NO NET";
        Network n = cm.getActiveNetwork();
        NetworkCapabilities cap = n == null ? null : cm.getNetworkCapabilities(n);
        if (cap == null || !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return "OFFLINE";
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "WIFI";
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "CELL";
        if (cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ETHERNET";
        return "ONLINE";
    }

    private int pct(long part, long whole) {
        return whole <= 0 ? -1 : (int) Math.max(0, Math.min(100, Math.round(part * 100.0 / whole)));
    }

    // ------------------------------------------------------------------ dropdown menus

    private void showMenu(int which, View anchor) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 10), dp(this, 10), dp(this, 10), dp(this, 10));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        String title;
        switch (which) {
            case 0:
                title = "SYS // SYSTEM";
                c.addView(action("System information", "device, build, RAM, storage", this::showSystemInfo));
                c.addView(action("Permissions", "Android app permissions", () -> open(AppPermissionsActivity.class)));
                c.addView(action("Preferences", "agents, bubble, voice, appearance", () -> open(SetupActivity.class)));
                c.addView(action("Diagnostics", "self-check and safe repair", () -> open(NeauxDiagnosticsActivity.class)));
                break;
            case 1:
                title = "TOOLS // EXECUTION";
                c.addView(action("Installed tools", "phone tools and Linux helpers", () -> open(ToolsActivity.class)));
                c.addView(action("Device actions", "phone tools and automation", () -> open(PhoneToolActivity.class)));
                c.addView(action("CLI tools", "full Alpine terminal", () -> open(TerminalActivity.class)));
                c.addView(action("Tool configuration", "permissions and tool switches", () -> openPage("tools")));
                break;
            case 2:
                title = "MCP // SERVERS";
                c.addView(action("Connected servers", "your configured endpoints", () -> open(McpServersActivity.class)));
                c.addView(action("Server marketplace", "featured remote MCP servers", () -> open(NeauxMcpActivity.class)));
                c.addView(action("Server configuration", "add, edit, keys, tools", () -> open(McpServersActivity.class)));
                c.addView(action("Connection status", "last known server state", this::showMcpStatus));
                break;
            case 3:
                title = "VIEW // WORKSPACE";
                c.addView(action("Workspace layouts", "auto, stacked or two-column", this::layoutSheet));
                c.addView(action("Panel visibility", "show or hide workspace panels", this::visibilitySheet));
                c.addView(action("Display preferences", "appearance and theme", () -> openPage("appearance")));
                break;
            default:
                title = "HELP // NEAUX";
                c.addView(action("Documentation", "Neaux docs and attribution", () -> openUrl(
                        "https://github.com/ones-is-lord/neaux/tree/main/docs/neaux")));
                c.addView(action("About NEAUX", "version, license, attribution", this::about));
                c.addView(action("Diagnostics", "self-check and safe repair", () -> open(NeauxDiagnosticsActivity.class)));
                break;
        }
        TextView t = NeauxTheme.label(this, title, 11, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 4), 0, 0, dp(this, 6));
        c.addView(t, 0);
        if (menuPopup != null && menuPopup.isShowing()) menuPopup.dismiss();
        PopupWindow pw = new PopupWindow(c, dp(this, 300), LinearLayout.LayoutParams.WRAP_CONTENT, true);
        pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        pw.setOutsideTouchable(true);
        pw.setElevation(dp(this, 12));
        pw.showAsDropDown(anchor, 0, dp(this, 4));
        menuPopup = pw;
    }

    private View action(String label, String sub, Runnable r) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 8), dp(this, 7), dp(this, 8), dp(this, 7));
        c.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
        c.addView(NeauxTheme.mono(this, "› " + label, 11, NeauxTheme.TEXT));
        c.addView(NeauxTheme.mono(this, sub, 8, NeauxTheme.MUTED));
        c.setOnClickListener(v -> {
            if (menuPopup != null && menuPopup.isShowing()) menuPopup.dismiss();
            r.run();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, 4);
        c.setLayoutParams(lp);
        return c;
    }

    private void layoutSheet() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        c.addView(NeauxTheme.label(this, "WORKSPACE LAYOUT", 14, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "AUTO follows the screen: one stack on a phone, two columns on a tablet.", 10,
                NeauxTheme.MUTED), gap(4));
        String[] modes = {"auto", "stack", "grid"};
        String[] names = {"AUTO", "STACKED", "TWO COLUMN"};
        for (int i = 0; i < modes.length; i++) {
            final String mode = modes[i];
            Button b = outlinedButton(this, names[i] + (workspace.getString("layout", "auto").equals(mode) ? "  ✓" : ""),
                    NeauxTheme.PRIMARY);
            b.setOnClickListener(v -> {
                workspace.edit().putString("layout", mode).apply();
                dismiss(c);
                render();
            });
            c.addView(b, gap(6));
        }
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.MUTED);
        close.setOnClickListener(v -> dismiss(c));
        c.addView(close, gap(8));
        Dialog d = dialog(c);
        c.setTag(d);
        d.show();
    }

    private void visibilitySheet() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        c.addView(NeauxTheme.label(this, "PANEL VISIBILITY", 14, NeauxTheme.PRIMARY));
        String[][] panels = {{"assistant", "NEAUX ASSISTANT"}, {"terminal", "TERMINAL"}, {"agents", "CODING AGENTS"},
                {"mcp", "MCP SERVERS"}, {"monitor", "SYSTEM MONITOR"}, {"map", "NETWORK MAP"}, {"log", "ACTIVITY LOG"}};
        for (String[] p : panels) {
            CheckBox cb = new CheckBox(this);
            cb.setText(p[1]);
            cb.setTextColor(NeauxTheme.TEXT);
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(NeauxTheme.PRIMARY));
            cb.setChecked(visible(p[0]));
            cb.setOnCheckedChangeListener((v, on) -> setVisible(p[0], on));
            c.addView(cb);
        }
        Button close = outlinedButton(this, "APPLY / CLOSE", NeauxTheme.PRIMARY);
        close.setOnClickListener(v -> {
            dismiss(c);
            render();
        });
        c.addView(close, gap(8));
        Dialog d = dialog(c);
        c.setTag(d);
        d.show();
    }

    private void showSystemInfo() {
        DeviceProfile d = DeviceProfile.of(this);
        String text = "DEVICE  " + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "CHIPSET " + d.chipset + "\n"
                + "CPU     " + d.cpu + " · " + d.cores + " cores\n"
                + "ANDROID " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")\n"
                + "RAM     " + DeviceProfile.bytes(d.totalRam) + " total · " + DeviceProfile.bytes(d.availableRam) + " available\n"
                + "STORAGE " + DeviceProfile.bytes(d.freeStorage) + " free\n"
                + "ACCEL   " + d.accelerator() + "\n"
                + "BUDGET  " + DeviceProfile.bytes(d.budgetBytes) + " · " + d.recommendation() + "\n\n"
                + "NEAUX " + BuildInfo.VERSION + " · " + BuildInfo.VERSION_CODE + "\n"
                + "PACKAGE app.neaux.assistant";
        showText("SYSTEM INFORMATION", text);
    }

    private void showMcpStatus() {
        StringBuilder b = new StringBuilder();
        List<McpServers.S> all = McpServers.all();
        if (all.isEmpty()) b.append("No MCP servers configured.");
        for (McpServers.S s : all) {
            b.append(s.on ? "● " : "○ ").append(s.id).append("  ").append(s.host())
                    .append("\n  ").append(s.tools.length()).append(" tools known\n");
        }
        showText("MCP CONNECTION STATUS", b.toString());
    }

    private void about() {
        showText("ABOUT NEAUX",
                "Neaux " + BuildInfo.VERSION + " · Android AI workstation\n"
                        + "Based on Buddy Android by ghorbelhamdi (Apache-2.0).\n"
                        + "Neaux modifications Copyright 2026 Neaux contributors.\n\n"
                        + "DGAF is experimental and explicit opt-in. Android never lets an app grant itself special access.\n\n"
                        + "Docs: docs/neaux/ · License: Apache-2.0");
    }

    private void showText(String title, String text) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        c.addView(NeauxTheme.label(this, title, 14, NeauxTheme.PRIMARY));
        TextView t = NeauxTheme.mono(this, text, 10, NeauxTheme.TEXT2);
        t.setTextIsSelectable(true);
        c.addView(t, gap(8));
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.MUTED);
        close.setOnClickListener(v -> dismiss(c));
        c.addView(close, gap(8));
        Dialog d = dialog(c);
        c.setTag(d);
        d.show();
    }

    private Dialog dialog(View content) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(content);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.8f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private void dismiss(View content) {
        Object tag = content.getTag();
        if (tag instanceof Dialog) ((Dialog) tag).dismiss();
    }

    private void openPage(String page) {
        startActivity(new Intent(this, SetupActivity.class).putExtra("page", page));
    }

    private void open(Class<? extends Activity> cls) {
        try {
            startActivity(new Intent(this, cls));
        } catch (Exception e) {
            NeauxStore.log(this, "error", "workstation", "cannot open " + cls.getSimpleName() + ": " + e.getMessage());
            Toast.makeText(this, "Cannot open " + cls.getSimpleName(), Toast.LENGTH_SHORT).show();
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "No browser available", Toast.LENGTH_SHORT).show();
        }
    }

    private void addPhone(String id) {
        View v = panelViews.get(id);
        if (v != null) content.addView(v, gap(6));
    }

    private void scrollToPanel(String id) {
        View v = panelViews.get(id);
        if (v == null || contentScroll == null) return;
        contentScroll.post(() -> contentScroll.smoothScrollTo(0, v.getTop()));
    }

    private boolean visible(String id) {
        return workspace.getBoolean("show_" + id, true);
    }

    private void setVisible(String id, boolean on) {
        workspace.edit().putBoolean("show_" + id, on).apply();
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
