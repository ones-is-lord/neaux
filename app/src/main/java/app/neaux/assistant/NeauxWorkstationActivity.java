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
import android.net.TrafficStats;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.os.SystemClock;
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
import android.widget.FrameLayout;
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
import app.neaux.ui.NeauxHeroView;
import app.neaux.ui.NeauxMapView;
import app.neaux.ui.NeauxSparklineView;
import app.neaux.ui.NeauxTheme;
import app.neaux.ui.NeauxWordmarkView;

import java.io.BufferedReader;
import java.io.FileReader;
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
    private final List<View> railItems = new ArrayList<>();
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
    private TextView bottomAgent, bottomAndroid, bottomTask;
    private final float[] cpuHistory = new float[24];
    private final float[] memHistory = new float[24];
    private final float[] netHistory = new float[24];
    private boolean monitorSeeded;
    private long lastNetBytes, lastNetAt;
    private boolean firstResume = true;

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
        boolean first = firstResume;
        firstResume = false;
        if (GitHub.login == null && Linux.installed(this)) GitHub.refresh(this);
        if (!first) {
            // onCreate already built the full workstation; rebuilding it a second time in the first
            // onResume doubled every cold start and could delay focus past Android's 5s ANR limit.
            OnPhone.sync(this);
            render();
        }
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
        return dp(this, isTablet() ? 78 : 64);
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
        LinearLayout h = row(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        // Keep header content out of the frame's clipped corners (cut = 14dp).
        h.setPaddingRelative(dp(this, 22), dp(this, 6), dp(this, 22), dp(this, 6));
        elevate(h, 3);

        LinearLayout brand = column(this);
        brand.setGravity(Gravity.TOP);
        TextView os = NeauxTheme.mono(this, "NEAUX-OS v" + BuildInfo.VERSION + "  //  ASCII TERMINAL", 7,
                NeauxTheme.MUTED);
        os.setLetterSpacing(0.12f);
        brand.addView(os, full());
        NeauxWordmarkView word = new NeauxWordmarkView(this);
        word.setWord("NEAUX");
        brand.addView(word, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                dp(this, isTablet() ? 104 : 82)));
        h.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.62f));

        LinearLayout right = column(this);
        right.setGravity(Gravity.CENTER_VERTICAL);
        right.setPaddingRelative(dp(this, 4), 0, 0, 0);

        LinearLayout status = row(this);
        status.setGravity(Gravity.END);
        TextView wifi = NeauxTheme.mono(this, "≋ " + network(), 8, NeauxTheme.SECONDARY);
        status.addView(wifi);
        int battery = -1;
        android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);
        if (bm != null) battery = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        TextView batt = NeauxTheme.mono(this, (battery >= 0 ? battery + "%" : "?") + " ▮", 8,
                battery >= 20 ? NeauxTheme.PRIMARY : NeauxTheme.WARN);
        batt.setPaddingRelative(dp(this, 6), 0, dp(this, 6), 0);
        status.addView(batt);
        String clock = new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date());
        status.addView(NeauxTheme.mono(this, clock, 9, NeauxTheme.TEXT));
        right.addView(status, full());

        TextView line1 = NeauxTheme.label(this, "AN AGENT FOR ANDROID", 9, NeauxTheme.TEXT);
        line1.setSingleLine(true);
        line1.setEllipsize(TextUtils.TruncateAt.END);
        right.addView(line1, full());
        TextView line2 = NeauxTheme.label(this, "WITH ALL THE POWER OF THE ONE!", 7, NeauxTheme.PRIMARY);
        line2.setSingleLine(true);
        line2.setEllipsize(TextUtils.TruncateAt.END);
        right.addView(line2, full());

        String login = GitHub.login;
        String state = login == null || login.isEmpty() ? "○ LINK GITHUB" : "● @" + login;
        String dgaf = DgafManager.isEnabled(this) ? (DgafManager.isPaused(this) ? "DGAF PAUSED" : "DGAF ACTIVE") : "SAFE MODE";
        TextView tag = NeauxTheme.mono(this, state + " // " + dgaf, 7, NeauxTheme.MUTED);
        tag.setSingleLine(true);
        tag.setEllipsize(TextUtils.TruncateAt.END);
        tag.setOnClickListener(v -> open(GitHubActivity.class));
        right.addView(tag, full());
        h.addView(right, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        return h;
    }

    private View navRow() {
        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true, false));
        // Clear the frame's clipped corners and hazard tabs so the first/last glyphs stay whole.
        bar.setPaddingRelative(dp(this, 22), dp(this, 4), dp(this, 22), dp(this, 4));
        elevate(bar, 2);

        ImageView home = icon(this, R.drawable.neaux_ic_home, NeauxTheme.PRIMARY, 21);
        home.setPadding(dp(this, 9), dp(this, 9), dp(this, 9), dp(this, 9));
        home.setOnClickListener(v -> {
            selectRail(0);
            if (contentScroll != null) contentScroll.smoothScrollTo(0, 0);
        });
        bar.addView(home, new LinearLayout.LayoutParams(dp(this, 42), dp(this, 42)));
        bar.addView(separator(), new LinearLayout.LayoutParams(dp(this, 1), dp(this, 26)));

        String[] labels = {"SYS", "TOOLS", "MCP", "VIEW", "HELP"};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            TextView t = NeauxTheme.label(this, labels[i] + "  ▾", 9, NeauxTheme.PRIMARY);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setPaddingRelative(dp(this, 2), dp(this, 9), dp(this, 2), dp(this, 9));
            t.setOnClickListener(v -> showMenu(which, t));
            bar.addView(t, new LinearLayout.LayoutParams(0, dp(this, 42), 1f));
            if (i < labels.length - 1) bar.addView(separator(), new LinearLayout.LayoutParams(dp(this, 1), dp(this, 26)));
        }
        ImageView more = icon(this, R.drawable.ms_more_vert, NeauxTheme.PRIMARY, 19);
        more.setPadding(dp(this, 6), dp(this, 6), dp(this, 6), dp(this, 6));
        more.setOnClickListener(v -> showMenu(3, more));
        bar.addView(more, new LinearLayout.LayoutParams(dp(this, 36), dp(this, 42)));
        return bar;
    }

    private View separator() {
        View v = new View(this);
        v.setBackgroundColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 70));
        return v;
    }

    private View rail() {
        LinearLayout rail = column(this);
        rail.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        rail.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false, false));
        rail.setPaddingRelative(dp(this, 3), dp(this, 6), dp(this, 3), dp(this, 4));
        elevate(rail, 1);
        railItems.clear();
        int[] icons = {R.drawable.neaux_ic_home, R.drawable.ms_chat_bubble, R.drawable.ms_terminal,
                R.drawable.ms_build_circle, R.drawable.ms_share, R.drawable.ms_smartphone, R.drawable.ms_tune};
        String[] labels = {"Home", "Assistant", "Terminal", "Tools", "MCP", "Device", "Settings"};
        for (int i = 0; i < icons.length; i++) {
            final int which = i;
            LinearLayout item = column(this);
            item.setGravity(Gravity.CENTER);
            item.setPaddingRelative(0, dp(this, 4), 0, dp(this, 3));
            FrameLayout box = new FrameLayout(this);
            box.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
            ImageView glyph = icon(this, icons[i], NeauxTheme.PRIMARY, isTablet() ? 24 : 21);
            box.addView(glyph, new FrameLayout.LayoutParams(dp(this, isTablet() ? 24 : 21),
                    dp(this, isTablet() ? 24 : 21), Gravity.CENTER));
            item.addView(box, new LinearLayout.LayoutParams(dp(this, isTablet() ? 46 : 36),
                    dp(this, isTablet() ? 46 : 36)));
            TextView label = NeauxTheme.mono(this, labels[i], 7, NeauxTheme.MUTED);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            item.addView(label, full());
            item.setOnClickListener(v -> railAction(which));
            railItems.add(item);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(this, isTablet() ? 68 : 54));
            lp.topMargin = dp(this, 4);
            rail.addView(item, lp);
        }
        selectRail(0);
        return rail;
    }

    private void selectRail(int which) {
        for (int i = 0; i < railItems.size(); i++) {
            railItems.get(i).setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, i == which));
        }
    }

    private void railAction(int which) {
        selectRail(which);
        switch (which) {
            case 0:
                if (contentScroll != null) contentScroll.smoothScrollTo(0, 0);
                break;
            case 1:
                scrollToPanel("assistant");
                break;
            case 2:
                scrollToPanel("terminal");
                break;
            case 3:
                open(ToolsActivity.class);
                break;
            case 4:
                scrollToPanel("mcp");
                break;
            case 5:
                open(NeauxDiagnosticsActivity.class);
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
        bottomAgent = segment(strip, "●", "Agent", "Online");
        strip.addView(separator(), new LinearLayout.LayoutParams(dp(this, 1), dp(this, 20)));
        bottomAndroid = segment(strip, "▣", "Connected", "Android " + Build.VERSION.RELEASE);
        strip.addView(separator(), new LinearLayout.LayoutParams(dp(this, 1), dp(this, 20)));
        bottomTask = segment(strip, "∿", "Active Task", "Idle");
        return strip;
    }

    private TextView segment(LinearLayout strip, String glyph, String label, String value) {
        LinearLayout c = row(this);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setPaddingRelative(dp(this, 4), 0, dp(this, 4), 0);
        c.addView(NeauxTheme.mono(this, glyph, 10, NeauxTheme.PRIMARY));
        TextView l = NeauxTheme.mono(this, label + ":", 7, NeauxTheme.MUTED);
        l.setPaddingRelative(dp(this, 4), 0, dp(this, 3), 0);
        c.addView(l);
        TextView v = NeauxTheme.mono(this, value, 8, NeauxTheme.PRIMARY);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(v, weight1());
        strip.addView(c, weight1());
        return v;
    }

    // ------------------------------------------------------------------ panels

    private void buildPanels() {
        content.removeAllViews();
        if (visible("assistant")) panel("assistant", "NEAUX ASSISTANT", assistantPanel(), 238);
        if (visible("terminal")) panel("terminal", "TERMINAL", terminalPanel(), 205);
        if (visible("agents")) panel("agents", "CODING AGENTS", agentsPanel(), 190);
        if (visible("mcp")) panel("mcp", "MCP SERVERS", mcpPanel(), 205);
        if (visible("monitor")) panel("monitor", "SYSTEM MONITOR", monitorPanel(), 205);
        if (visible("map")) panel("map", "NETWORK // GLOBAL", mapPanel(), 158);
        if (visible("log")) panel("log", "ACTIVITY LOG", logPanel(), 170);
        if (panelViews.isEmpty()) {
            content.addView(NeauxTheme.mono(this, "All panels are hidden. VIEW ▾ → Panel visibility.", 11, NeauxTheme.WARN));
            return;
        }
        if (!grid()) {
            addHero(content, 196);
            content.addView(asciiBlock("REGISTERS // 0x00", 132), gap(6));
            addPhone("assistant");
            addPhone("terminal");
            addPhone("mcp");
            addPhone("monitor");
            addPhone("log");
            addPhone("agents");
            addPhone("map");
            return;
        }

        LinearLayout main = row(this);
        main.setGravity(Gravity.TOP);
        LinearLayout left = column(this);
        LinearLayout right = column(this);
        addHero(left, 268);
        left.addView(asciiBlock("PACKET TRACE", 146), gap(6));
        addColumn(left, "terminal");
        addColumn(left, "monitor");
        addColumn(right, "assistant");
        right.addView(asciiBlock("THREAD DUMP", 120), gap(6));
        addColumn(right, "mcp");
        addColumn(right, "log");
        main.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.08f));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.92f);
        rp.setMarginStart(dp(this, 6));
        main.addView(right, rp);
        content.addView(main);
        if (panelViews.containsKey("agents")) content.addView(panelViews.get("agents"), gap(6));
        if (panelViews.containsKey("map")) content.addView(panelViews.get("map"), gap(6));
    }

    private void addHero(LinearLayout column, int height) {
        NeauxHeroView hero = new NeauxHeroView(this);
        column.addView(hero, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, height)));
    }

    private View asciiBlock(String title, int height) {
        LinearLayout c = column(this);
        c.setMinimumHeight(dp(this, height));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false));
        elevate(c, 2);
        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPaddingRelative(dp(this, 8), dp(this, 4), dp(this, 6), dp(this, 4));
        bar.setBackgroundColor(NeauxTheme.SURFACE2);
        bar.addView(NeauxTheme.label(this, "> " + title, 9, NeauxTheme.PRIMARY), weight1());
        bar.addView(NeauxTheme.mono(this, "LIVE", 7, NeauxTheme.SECONDARY));
        bar.addView(NeauxTheme.mono(this, "  ////", 7, NeauxTheme.PRIMARY_DIM));
        c.addView(bar);
        TextView dump = NeauxTheme.mono(this, asciiDump(title), 8, NeauxTheme.TEXT2);
        dump.setLineSpacing(0, 1.05f);
        dump.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 6));
        c.addView(dump);
        TextView foot = NeauxTheme.mono(this, "0x" + Integer.toHexString(title.hashCode()).toUpperCase(Locale.ROOT)
                + " // AUTO // LIVE", 7, NeauxTheme.alpha(NeauxTheme.MUTED, 190));
        foot.setPaddingRelative(dp(this, 8), 0, dp(this, 8), dp(this, 4));
        c.addView(foot);
        return c;
    }

    private String asciiDump(String title) {
        int seed = title.hashCode();
        String[] glyphs = {"#", "%", "|", "+", "-", "=", "/", "\\", "<", ">"};
        StringBuilder b = new StringBuilder();
        b.append("+-- ").append(title).append(" --").append("------------------").append("+\n");
        for (int i = 0; i < 5; i++) {
            seed = seed * 1103515245 + 12345;
            int a = Math.abs(seed);
            b.append(String.format(Locale.ROOT, "%08x  %s%s%s  %02x %02x  %s\n",
                    a, glyphs[a % glyphs.length], glyphs[(a >> 3) % glyphs.length],
                    glyphs[(a >> 6) % glyphs.length], (a >> 8) & 0xff, (a >> 16) & 0xff,
                    (a & 1) == 0 ? "OK" : "WAIT"));
        }
        b.append("+-- sys/neaux/").append(title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-"))
                .append(" --+");
        return b.toString();
    }

    private void addColumn(LinearLayout column, String id) {
        View v = panelViews.get(id);
        if (v != null) column.addView(v, gap(6));
    }

    private View panel(String id, String title, View body, int minHeight) {
        LinearLayout c = column(this);
        c.setMinimumHeight(dp(this, minHeight));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false));
        elevate(c, 2);
        LinearLayout bar = row(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 5), dp(this, 4));
        bar.setBackgroundColor(NeauxTheme.SURFACE2);
        TextView t = NeauxTheme.label(this, "> " + title, 10, NeauxTheme.PRIMARY);
        bar.addView(t, weight1());
        String serial = Integer.toHexString((title + id).hashCode()).toUpperCase(Locale.ROOT);
        TextView code = NeauxTheme.mono(this, "0x" + serial.substring(0, Math.min(4, serial.length())), 7,
                NeauxTheme.MUTED);
        code.setPaddingRelative(0, 0, dp(this, 6), 0);
        bar.addView(code);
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
        TextView foot = NeauxTheme.mono(this, "AUTO // " + id + " // 0x" + serial.substring(0,
                Math.min(4, serial.length())) + " // LIVE", 7, NeauxTheme.alpha(NeauxTheme.MUTED, 210));
        foot.setPaddingRelative(dp(this, 8), dp(this, 3), dp(this, 8), dp(this, 4));
        c.addView(foot);
        panelViews.put(id, c);
        return c;
    }

    private View assistantPanel() {
        LinearLayout c = column(this);
        c.setMinimumHeight(dp(this, 190));
        c.setPaddingRelative(dp(this, 8), dp(this, 6), dp(this, 8), dp(this, 8));
        LinearLayout status = row(this);
        status.setGravity(Gravity.CENTER_VERTICAL);
        assistantStatus = NeauxTheme.mono(this, "● READY", 9, NeauxTheme.PRIMARY);
        status.addView(assistantStatus, weight1());
        Button open = outlinedButton(this, "OPEN ↗", NeauxTheme.SECONDARY);
        open.setOnClickListener(v -> openChat());
        status.addView(open);
        assistantStop = outlinedButton(this, "■", NeauxTheme.DANGER);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(dp(this, 34), dp(this, 32));
        stp.setMarginStart(dp(this, 4));
        assistantStop.setOnClickListener(v -> stopAssistant());
        assistantStop.setVisibility(View.GONE);
        status.addView(assistantStop, stp);
        c.addView(status, full());

        assistantMessages = column(this);
        assistantMessages.setPaddingRelative(0, dp(this, 4), 0, dp(this, 4));
        c.addView(assistantMessages, gap(3));
        c.addView(new View(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout compose = row(this);
        compose.setGravity(Gravity.CENTER_VERTICAL);
        assistantInput = new EditText(this);
        assistantInput.setHint("Ask NEAUX anything...");
        assistantInput.setHintTextColor(NeauxTheme.MUTED);
        assistantInput.setTextColor(NeauxTheme.TEXT);
        assistantInput.setTypeface(android.graphics.Typeface.MONOSPACE);
        assistantInput.setTextSize(11);
        assistantInput.setMaxLines(3);
        assistantInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        assistantInput.setBackground(NeauxTheme.frame(this, NeauxTheme.BG, NeauxTheme.LINE, false, false));
        assistantInput.setPaddingRelative(dp(this, 9), dp(this, 6), dp(this, 9), dp(this, 6));
        compose.addView(assistantInput, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
        assistantSend = outlinedButton(this, "➤", NeauxTheme.PRIMARY);
        assistantSend.setTextSize(19);
        assistantSend.setPadding(0, 0, 0, 0);
        assistantSend.setMinWidth(0);
        assistantSend.setMinimumWidth(0);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(this, 50), dp(this, 46));
        sp.setMarginStart(dp(this, 4));
        assistantSend.setOnClickListener(v -> sendAssistant());
        compose.addView(assistantSend, sp);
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
        c.setMinimumHeight(dp(this, 160));
        c.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 7));
        mcpStatus = NeauxTheme.mono(this, "", 9, NeauxTheme.MUTED);
        c.addView(mcpStatus, full());
        mcpBody = column(this);
        c.addView(mcpBody, gap(3));
        c.addView(new View(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        Button manage = outlinedButton(this, "MANAGE MCP…  ›", NeauxTheme.PRIMARY);
        manage.setOnClickListener(v -> open(McpServersActivity.class));
        c.addView(manage, gap(6));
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
        logScroll = new ScrollView(this);
        logBody = column(this);
        logScroll.addView(logBody);
        c.addView(logScroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 106)));
        LinearLayout actions = row(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView console = NeauxTheme.mono(this, "CONSOLE ↗", 8, NeauxTheme.MUTED);
        console.setPaddingRelative(dp(this, 4), dp(this, 6), dp(this, 4), dp(this, 4));
        console.setOnClickListener(v -> open(NeauxConsoleActivity.class));
        actions.addView(console, weight1());
        Button clear = outlinedButton(this, "CLEAR LOG", NeauxTheme.PRIMARY);
        clear.setOnClickListener(v -> {
            NeauxStore.clearLog(this);
            renderLog();
        });
        actions.addView(clear);
        c.addView(actions, gap(4));
        return c;
    }

    // ------------------------------------------------------------------ live content

    private void renderAssistant() {
        if (assistantMessages == null) return;
        assistantMessages.removeAllViews();
        Sessions.Session s = hub.sessions.current;
        if (s == null) {
            assistantStatus.setText("● READY");
            assistantStatus.setTextColor(NeauxTheme.PRIMARY);
            assistantMessages.addView(NeauxTheme.mono(this, "> Ready. How can I help you today?", 10, NeauxTheme.TEXT));
            if (assistantStop != null) {
                assistantStop.setEnabled(false);
                assistantStop.setVisibility(View.GONE);
            }
            return;
        }
        assistantStatus.setText((s.running ? "● STREAMING" : "○ IDLE") + " · " + s.brainName()
                + (s.model == null || s.model.isEmpty() ? "" : " · " + s.model));
        assistantStatus.setTextColor(s.running ? NeauxTheme.PRIMARY : NeauxTheme.SECONDARY);
        if (assistantStop != null) {
            assistantStop.setEnabled(s.running);
            assistantStop.setVisibility(s.running ? View.VISIBLE : View.GONE);
        }
        if (s.messages.isEmpty()) {
            assistantMessages.addView(NeauxTheme.mono(this, "> Ready. How can I help you today?", 10, NeauxTheme.TEXT));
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
        int online = 0;
        for (McpServers.S s : all) if (s.on) online++;
        if (mcpStatus != null) mcpStatus.setText(all.size() + " SERVERS · " + online + " ONLINE");
        if (all.isEmpty()) {
            mcpBody.addView(NeauxTheme.mono(this,
                    "No MCP servers. Add a remote endpoint or browse the marketplace.", 10, NeauxTheme.MUTED));
            return;
        }
        for (McpServers.S s : all) {
            LinearLayout r = row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPaddingRelative(dp(this, 5), dp(this, 5), dp(this, 5), dp(this, 5));
            r.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
            TextView dot = NeauxTheme.mono(this, "●", 10, s.on ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
            r.addView(dot);
            TextView name = NeauxTheme.mono(this, s.id, 10, NeauxTheme.TEXT);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPaddingRelative(dp(this, 8), 0, dp(this, 4), 0);
            r.addView(name, weight1());
            TextView status = NeauxTheme.mono(this, s.on ? "Online" : "Offline", 9,
                    s.on ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
            r.addView(status);
            r.setOnClickListener(v -> open(McpServersActivity.class));
            mcpBody.addView(r, gap(2));
        }
    }

    private void renderMonitor() {
        if (monitorBody == null) return;
        monitorBody.removeAllViews();
        seedMonitor();
        ActivityManager am = getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(mi);
        int mem = mi.totalMem > 0 ? pct(mi.totalMem - mi.availMem, mi.totalMem) : 0;
        int cpu = cpuPercent();
        long net = networkKbps();
        int battery = -1;
        android.os.BatteryManager bm = getSystemService(android.os.BatteryManager.class);
        if (bm != null) battery = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
        push(cpuHistory, cpu / 100f);
        push(memHistory, mem / 100f);
        push(netHistory, Math.min(1f, net / 512f));
        metric("CPU", cpu + "%", -1, NeauxTheme.PRIMARY, cpuHistory, false);
        metric("MEM", mem + "%", -1, NeauxTheme.SECONDARY, memHistory, false);
        metric("NET", net + " KB/s", -1, NeauxTheme.SECONDARY, netHistory, false);
        metric("BAT", battery >= 0 ? battery + "%" : "?", battery >= 0 ? battery : -1,
                battery >= 20 ? NeauxTheme.PRIMARY : NeauxTheme.WARN, null, true);
    }

    private void seedMonitor() {
        if (monitorSeeded) return;
        monitorSeeded = true;
        for (int i = 0; i < cpuHistory.length; i++) {
            float t = i / (float) cpuHistory.length;
            cpuHistory[i] = 0.18f + 0.12f * (float) Math.sin(t * 19f) + 0.07f * (float) Math.sin(t * 47f);
            memHistory[i] = 0.48f + 0.10f * (float) Math.sin(t * 11f);
            netHistory[i] = 0.16f + 0.10f * (float) Math.abs(Math.sin(t * 31f));
        }
    }

    private void push(float[] values, float next) {
        System.arraycopy(values, 1, values, 0, values.length - 1);
        values[values.length - 1] = Math.max(0.03f, Math.min(1f, next));
    }

    private void metric(String label, String value, int percent, int color, float[] history, boolean bar) {
        LinearLayout r = row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPaddingRelative(dp(this, 2), dp(this, 3), dp(this, 2), dp(this, 3));
        TextView l = NeauxTheme.mono(this, label, 9, NeauxTheme.MUTED);
        r.addView(l, new LinearLayout.LayoutParams(dp(this, 34), LinearLayout.LayoutParams.WRAP_CONTENT));
        if (bar) {
            ProgressBar p = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            p.setMax(100);
            p.setProgress(Math.max(0, Math.min(100, percent)));
            p.setProgressTintList(android.content.res.ColorStateList.valueOf(color));
            p.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(NeauxTheme.alpha(NeauxTheme.PRIMARY, 35)));
            r.addView(p, new LinearLayout.LayoutParams(0, dp(this, 12), 1));
        } else {
            NeauxSparklineView spark = new NeauxSparklineView(this);
            spark.setValues(history);
            r.addView(spark, new LinearLayout.LayoutParams(0, dp(this, 22), 1));
        }
        TextView v = NeauxTheme.mono(this, value, 9, color);
        v.setGravity(Gravity.END);
        r.addView(v, new LinearLayout.LayoutParams(dp(this, 68), LinearLayout.LayoutParams.WRAP_CONTENT));
        monitorBody.addView(r, gap(1));
    }

    private int cpuPercent() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/loadavg"))) {
            String line = r.readLine();
            if (line != null) {
                String first = line.split(" ")[0];
                double load = Double.parseDouble(first);
                int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
                return (int) Math.max(0, Math.min(100, Math.round(load / cores * 100)));
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private long networkKbps() {
        long bytes = TrafficStats.getTotalRxBytes();
        long now = SystemClock.elapsedRealtime();
        long kbps = 0;
        if (bytes != TrafficStats.UNSUPPORTED && lastNetAt > 0 && now > lastNetAt && bytes >= lastNetBytes) {
            kbps = (bytes - lastNetBytes) / Math.max(1, now - lastNetAt);
        }
        lastNetBytes = bytes;
        lastNetAt = now;
        return Math.max(0, kbps);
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
            String time = "";
            String level = "";
            String message = line;
            if (line.startsWith("[")) {
                int close = line.indexOf("] ");
                if (close > 1) {
                    time = line.substring(1, close);
                    String rest = line.substring(close + 2).trim();
                    int sp = rest.indexOf(' ');
                    if (sp > 0) {
                        level = rest.substring(0, sp);
                        String body = rest.substring(sp + 1);
                        int colon = body.indexOf(':');
                        message = colon >= 0 ? body.substring(colon + 1).trim() : body;
                    }
                }
            }
            int color = "ERROR".equalsIgnoreCase(level) ? NeauxTheme.DANGER
                    : "WARN".equalsIgnoreCase(level) ? NeauxTheme.WARN : NeauxTheme.TEXT2;
            LinearLayout r = row(this);
            r.setGravity(Gravity.TOP);
            if (!time.isEmpty()) {
                TextView t = NeauxTheme.mono(this, "[" + time + "]", 8, NeauxTheme.PRIMARY_DIM);
                t.setPaddingRelative(0, 0, dp(this, 5), 0);
                r.addView(t);
            }
            TextView m = NeauxTheme.mono(this, message, 9, color);
            m.setMaxLines(2);
            m.setEllipsize(TextUtils.TruncateAt.END);
            r.addView(m, weight1());
            logBody.addView(r, full());
        }
        if (logScroll != null) logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void renderBottom() {
        if (bottomAgent == null) return;
        boolean access = NeauxService.get() != null;
        int running = hub.runningCount();
        bottomAgent.setText(running > 0 ? "Working (" + running + ")" : access ? "Online" : "Offline");
        bottomAgent.setTextColor(running > 0 || access ? NeauxTheme.PRIMARY : NeauxTheme.DANGER);
        bottomAndroid.setText("Android " + Build.VERSION.RELEASE);
        bottomAndroid.setTextColor(NeauxTheme.SECONDARY);
        Sessions.Session s = hub.sessions.current;
        bottomTask.setText(s == null ? "Idle" : s.running ? "Running" : "Idle");
        bottomTask.setTextColor(s != null && s.running ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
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
                c.addView(action("Skills catalog", "install, enable or build a skill", () -> open(NeauxSkillsActivity.class)));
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
