package app.neaux.assistant;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.models.DeviceProfile;
import app.neaux.ui.NeauxTheme;

import static app.neaux.assistant.Ui.*;

/**
 * First-run guide: one step per screen. Steps that happen elsewhere (Android settings, the browser for
 * sign-in) are detected when the user comes back.
 */
public class OnboardingActivity extends Screen implements Account.Listener {
    static final int WELCOME = 0, PERMISSIONS = 1, BACKEND = 2, LINK = 3, BRAIN = 4, AGENTS = 5,
            BACKGROUND = 6, SAFETY = 7, TRY = 8;
    private static final int LAST = TRY;
    private static final int REQ_PERMISSIONS = 21;

    private ScrollView scroll;
    private LinearLayout body, bottom;
    private TextView progress;
    private int step;
    private int accessTries;
    private boolean stuckOpen;
    private boolean backendBusy, backendStarted;
    private boolean phoneBusy;
    private String backendError = "";
    /** After Back, stay on the (possibly done) step until the user moves on themselves. */
    private boolean noAutoAdvance;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Prefs.onboardVersion(this) < 3) {
            // Older builds numbered the steps differently and had no permissions/backend/link steps. Anyone part-way
            // through starts at permissions; the rest of the guide follows from there.
            int old = Prefs.onboardStep(this);
            if (old > 0 && old < 6) Prefs.setOnboardStep(this, PERMISSIONS);
            Prefs.setOnboardVersion(this, 3);
        }
        step = Math.min(Prefs.onboardStep(this), LAST);
        // opened again from Settings after setup was done: from the choice of agent, not the last step
        if (state == null && getIntent().getBooleanExtra("again", false)) {
            step = BRAIN;
            Prefs.setOnboardStep(this, BRAIN);
            noAutoAdvance = true; // a step that's done already waits for Continue the first time
        }
        if (state == null && getIntent().hasExtra("step")) {
            step = Math.max(WELCOME, Math.min(LAST, getIntent().getIntExtra("step", step)));
            Prefs.setOnboardStep(this, step);
        }

        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.setFitsSystemWindows(true);

        LinearLayout top = row(this);
        top.setPaddingRelative(dp(this, 20), dp(this, 12), dp(this, 8), dp(this, 4));
        progress = monoText(this, "", 12, MUTED);
        top.addView(progress, weight1());
        Button skip = button(this, getString(R.string.onboarding_skip_setup), false);
        skip.setBackgroundResource(ripple(this, false));
        skip.setTextColor(MUTED);
        skip.setOnClickListener(v -> confirmSheet(this, getString(R.string.onboarding_skip_title),
                getString(R.string.onboarding_skip_text), getString(R.string.onboarding_skip_action), false, this::finishGuide));
        top.addView(skip);
        root.addView(top, full());

        scroll = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 24), dp(this, 16), dp(this, 24), dp(this, 24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        bottom = column(this);
        bottom.setPaddingRelative(dp(this, 20), dp(this, 8), dp(this, 20), dp(this, 16));
        root.addView(bottom, full());
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        Account.addListener(this);
        GitHub.setListener(this::render);
        if (Linux.installed(this) && GitHub.login == null) GitHub.refresh(this);
        for (String a : wanted(this)) Account.of(a).refresh(this);
        render();
        checkAdvance();
    }

    @Override
    protected void onPause() {
        Account.removeListener(this);
        GitHub.setListener(null);
        super.onPause();
    }

    @Override
    public void onAccountChanged() {
        if (isFinishing() || isDestroyed()) return;
        render();
        checkAdvance();
    }

    @Override
    @android.annotation.SuppressLint("GestureBackNavigation") // handled by OnBackInvoked where available
    public void onBackPressed() {
        if (step > WELCOME) {
            noAutoAdvance = true;
            go(step - 1);
        } else {
            super.onBackPressed();
        }
    }

    // ------------------------------------------------------------- state

    static boolean done(Context c, int step) {
        switch (step) {
            case PERMISSIONS:
                return false; // the user taps Continue after reviewing the whole matrix
            case BACKEND:
                return Linux.installed(c);
            case AGENTS:
                for (String a : wanted(c)) if (!SetupState.signedIn(c, a)) return false;
                return !Prefs.localSetup(c) || localServer() != null; // "Local model": its server too
            case BACKGROUND:
                return SetupState.batteryOk(c);
            default:
                return false;
        }
    }

    /** The user's own model server that OpenCode can use (the first one), or null. */
    static Providers.P localServer() {
        for (Providers.P p : Providers.forAgent("opencode")) if (p.local()) return p;
        return null;
    }

    static String[] wanted(Context c) {
        String a = Prefs.agents(c);
        if ("both".equals(a)) return new String[]{"claude", "codex"};
        return new String[]{Account.known(a) ? a : "claude"};
    }

    private void go(int s) {
        if (s > step) noAutoAdvance = false;
        step = Math.max(WELCOME, Math.min(LAST, s));
        Prefs.setOnboardStep(this, step);
        stuckOpen = false;
        render();
        scroll.scrollTo(0, 0);
        checkAdvance();
    }

    /** If the current step is already done, show the check briefly and move on. */
    private void checkAdvance() {
        if (noAutoAdvance || !done(this, step)) return;
        final int at = step;
        body.postDelayed(() -> {
            if (step == at && done(this, at) && !isFinishing()) go(at + 1);
        }, 900);
    }

    private void finishGuide() {
        Prefs.setOnboarded(this, true);
        Dependencies.ensureAll(this);
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        finish();
    }

    // ------------------------------------------------------------ render

    private void render() {
        body.removeAllViews();
        bottom.removeAllViews();
        progress.setText(step == WELCOME ? "" : getString(R.string.onboarding_progress, step, LAST));
        boolean ok = done(this, step);
        switch (step) {
            case WELCOME:
                welcome();
                break;
            case PERMISSIONS:
                permissions();
                break;
            case BACKEND:
                backend();
                break;
            case LINK:
                link();
                break;
            case BRAIN:
                brain();
                break;
            case AGENTS:
                agents(ok);
                break;
            case BACKGROUND:
                background(ok);
                break;
            case SAFETY:
                safety();
                break;
            case TRY:
                tryIt();
                break;
            default:
                break;
        }
        if (ok && step != WELCOME && step != BRAIN && step != TRY && step != PERMISSIONS && step != LINK && step != BACKEND) {
            Button next = button(this, getString(R.string.onboarding_continue), true);
            next.setOnClickListener(v -> {
                noAutoAdvance = false;
                go(step + 1);
            });
            bottom.addView(next, bigButton());
        }
    }

    private void welcome() {
        LinearLayout c = column(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPaddingRelative(0, dp(this, 40), 0, 0);
        TextView tile = monoText(this, "+----------+\n|  NEAUX   |\n|  0x00    |\n|  CORE    |\n+----------+",
                12, ACCENT_TEXT);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(outlined(this, CARD, 10, ACCENT, 1));
        c.addView(tile, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView t = title(this, getString(R.string.onboarding_welcome_title), 28);
        t.setGravity(Gravity.CENTER);
        t.setPaddingRelative(0, dp(this, 20), 0, dp(this, 6));
        c.addView(t);
        TextView s = text(this, getString(R.string.onboarding_welcome_text), 16, MUTED);
        s.setGravity(Gravity.CENTER);
        c.addView(s);
        body.addView(c, full());
        LinearLayout list = column(this);
        list.setPaddingRelative(0, dp(this, 28), 0, 0);
        bullet(list, R.drawable.ms_chat_bubble, getString(R.string.onboarding_welcome_ask_title),
                getString(R.string.onboarding_welcome_ask_text));
        bullet(list, R.drawable.ms_shield_person, getString(R.string.onboarding_welcome_plan_title),
                getString(R.string.onboarding_welcome_plan_text));
        bullet(list, R.drawable.ms_check, getString(R.string.onboarding_welcome_control_title),
                getString(R.string.onboarding_welcome_control_text));
        body.addView(list, full());
        TextView time = monoText(this, getString(R.string.onboarding_welcome_time), 12, MUTED);
        time.setGravity(Gravity.CENTER);
        time.setPaddingRelative(0, dp(this, 20), 0, 0);
        body.addView(time, full());
        primary(getString(R.string.onboarding_get_started), v -> go(PERMISSIONS));
    }

    // ------------------------------------------------------- permissions

    /** Accessibility, overlay, notifications and battery: without these Neaux can't show or run anything. */
    private static boolean corePermissions(Context c) {
        boolean notify = Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        return SetupState.accessibilityEnabled(c) && Settings.canDrawOverlays(c) && notify && SetupState.batteryOk(c);
    }

    private boolean granted(String permission) {
        return Build.VERSION.SDK_INT < 23 || checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean allFiles() {
        return Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager();
    }

    private boolean installApps() {
        return getPackageManager().canRequestPackageInstalls();
    }

    private boolean usageAccess() {
        AppOpsManager ops = getSystemService(AppOpsManager.class);
        if (ops == null) return false;
        return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(),
                getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    private void permissions() {
        boolean core = corePermissions(this);
        header(R.drawable.ms_shield_person, "Permissions first",
                "Neaux asks now, before it downloads anything. These are Android's own switches; Neaux never grants "
                        + "special access to itself.", core);
        note("CORE: accessibility, draw over other apps, notifications and battery. The rest are optional but make "
                + "screen reading, voice, messages, files, updates and scheduled tasks work properly.");

        permissionRow("Accessibility service", "Reads the screen, taps and types only when you ask.",
                SetupState.accessibilityEnabled(this), () -> {
                    accessTries++;
                    openAccessibilitySettings(this);
                });
        permissionRow("Draw over other apps", "The floating Neaux bubble and live task view.",
                Settings.canDrawOverlays(this), () -> startActivity(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        permissionRow("Notifications", "Task progress, replies and alerts.",
                Build.VERSION.SDK_INT < 33 || granted(android.Manifest.permission.POST_NOTIFICATIONS),
                () -> requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMISSIONS));
        permissionRow("Battery unrestricted", "Keeps long agent runs alive when the screen is off.",
                SetupState.batteryOk(this), () -> startActivity(new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
        permissionRow("Notification access", "Notification rules and pausing media while Neaux reads aloud.",
                NotificationWatcher.enabled(this), () -> startActivity(new Intent(
                        Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        permissionRow("Usage access", "Lets scheduled tasks see which app is in front.",
                usageAccess(), () -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        permissionRow("Install unknown apps", "Lets Neaux install its own updates and APKs an agent builds.",
                installApps(), () -> startActivity(new Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()))));
        permissionRow("All files access", "Lets agents read and write shared storage when you ask.",
                allFiles(), () -> startActivity(new Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()))));
        permissionRow("Exact alarms", "Runs scheduled tasks at the time you set.",
                Build.VERSION.SDK_INT < 31 || Schedules.exact(this), () -> startActivity(new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()))));
        permissionRow("Camera", "Only when a task needs a photo or video.",
                granted(android.Manifest.permission.CAMERA),
                () -> requestPermissions(new String[]{android.Manifest.permission.CAMERA}, REQ_PERMISSIONS));
        permissionRow("Microphone", "Voice input and live voice.",
                granted(android.Manifest.permission.RECORD_AUDIO),
                () -> requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, REQ_PERMISSIONS));
        permissionRow("Contacts", "Only when a task names someone.",
                granted(android.Manifest.permission.READ_CONTACTS),
                () -> requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, REQ_PERMISSIONS));
        permissionRow("Calendar", "Only when a task reads or creates events.",
                granted(android.Manifest.permission.READ_CALENDAR),
                () -> requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, REQ_PERMISSIONS));
        permissionRow("SMS", "Only when a task reads a verification code or message you ask about.",
                granted(android.Manifest.permission.READ_SMS),
                () -> requestPermissions(new String[]{android.Manifest.permission.READ_SMS}, REQ_PERMISSIONS));
        permissionRow("Nearby devices", "Schedules that start when a Bluetooth device connects.",
                Build.VERSION.SDK_INT < 31 || Events.bluetoothAllowed(this),
                () -> requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT}, REQ_PERMISSIONS));
        permissionRow("Location", "Schedules that start on a named Wi-Fi network.",
                Events.locationAllowed(this), () -> requestPermissions(new String[]{
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_PERMISSIONS));

        primary(core ? "CONTINUE TO BACKEND" : "OPEN FIRST MISSING PERMISSION", v -> {
            if (corePermissions(this)) {
                noAutoAdvance = false;
                go(BACKEND);
            } else {
                openFirstMissing();
            }
        });
        secondary("SKIP FOR NOW", v -> go(BACKEND));
    }

    private void permissionRow(String name, String detail, boolean granted, Runnable action) {
        LinearLayout r = row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPaddingRelative(dp(this, 12), dp(this, 9), dp(this, 8), dp(this, 9));
        r.setBackground(outlined(this, CARD, 12, granted ? OK : OUTLINE, 1));
        LinearLayout t = column(this);
        t.addView(title(this, name, 14));
        t.addView(single(monoText(this, detail, 10, MUTED)));
        r.addView(t, weight1());
        TextView state = monoText(this, granted ? "● ON" : "○ NEEDED", 9, granted ? OK : NeauxTheme.WARN);
        state.setPaddingRelative(dp(this, 6), 0, dp(this, 6), 0);
        r.addView(state);
        if (!granted) {
            Button b = outlinedButton(this, "ALLOW", ACCENT_TEXT);
            b.setOnClickListener(v -> action.run());
            r.addView(b, new LinearLayout.LayoutParams(dp(this, 82), dp(this, 38)));
        }
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 6);
        body.addView(r, p);
    }

    private void openFirstMissing() {
        if (!SetupState.accessibilityEnabled(this)) {
            accessTries++;
            openAccessibilitySettings(this);
        } else if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } else if (Build.VERSION.SDK_INT >= 33
                && !granted(android.Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMISSIONS);
        } else if (!SetupState.batteryOk(this)) {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } else {
            Toast.makeText(this, "Core permissions are on. Continuing.", Toast.LENGTH_SHORT).show();
            go(BACKEND);
        }
    }

    // ------------------------------------------------------------ backend

    private void backend() {
        boolean installed = Linux.installed(this);
        header(R.drawable.ms_terminal, installed ? "Backend ready" : "Download the backend",
                installed ? "Alpine Linux and the helper are in Neaux's private storage."
                        : "Neaux runs its agents inside a small Linux system. Download it once, then the agents can "
                        + "install and sign in.", installed);
        note("This is the first real download. It is about 3 MB for Alpine, then agents add Node.js and their own "
                + "packages. Keep Neaux open and use Wi-Fi if you can.");

        long free = Storage.freeBytes(this);
        TextView storage = monoText(this, "STORAGE // " + DeviceProfile.bytes(free) + " free", 11,
                free < 300L << 20 ? NeauxTheme.WARN : MUTED);
        LinearLayout.LayoutParams sp = full();
        sp.topMargin = dp(this, 12);
        body.addView(storage, sp);

        if (installed) {
            body.addView(monoText(this, "✔ /root/etc/alpine-release present", 11, OK), sp);
            primary("CONTINUE TO LINKING", v -> {
                noAutoAdvance = false;
                go(LINK);
            });
            return;
        }
        if (backendBusy) {
            LinearLayout spin = row(this);
            spin.setGravity(Gravity.CENTER_VERTICAL);
            spin.addView(spinner(this, 22));
            TextView t = text(this, "Downloading and unpacking Alpine…", 14, TEXT);
            t.setPaddingRelative(dp(this, 12), 0, 0, 0);
            spin.addView(t, weight1());
            body.addView(spin, sp);
            return;
        }
        if (!backendError.isEmpty()) {
            body.addView(monoText(this, "✖ " + backendError, 11, ERR), sp);
        }
        if (!backendStarted) {
            startBackend(); // posts a render that shows the busy row instead of the button
            return;
        }
        primary(backendError.isEmpty() ? "START BACKEND DOWNLOAD" : "RETRY BACKEND DOWNLOAD", v -> {
            backendStarted = false;
            backendError = "";
            startBackend();
        });
        secondary("BACK TO PERMISSIONS", v -> go(PERMISSIONS));
    }

    private void startBackend() {
        if (backendBusy || Linux.installed(this)) return;
        backendBusy = true;
        backendStarted = true;
        backendError = "";
        final Context app = getApplicationContext();
        new Thread(() -> {
            String err = null;
            try {
                Linux.install(app);
            } catch (Exception e) {
                err = String.valueOf(e.getMessage());
            }
            final String error = err;
            runOnUiThread(() -> {
                backendBusy = false;
                backendError = error == null ? "" : error;
                render();
                if (error == null) checkAdvance();
            });
        }, "neaux-backend").start();
        body.post(this::render);
    }

    // ------------------------------------------------------------- linking

    private void link() {
        header(R.drawable.ms_forum, "Link your accounts",
                "Sign in once in the browser. Tokens stay in Android's encrypted storage; Neaux never puts them in "
                        + "the Linux sandbox.", false);
        note("GitHub is needed for code and gists. Hugging Face is optional: public GGUF model cards download "
                + "without a token; an HF PAT is only for uploads, gated/private downloads and repo work. OpenHands, "
                + "OpenCode and Antigravity are optional agent brains. You can change all of this later in Settings.");

        githubCard();
        serviceCard("HUGGING FACE", NeauxLinks.hasHf(this) ? "● TOKEN SAVED" : "○ NOT LINKED (OPTIONAL)",
                "Public model cards download without a token. PAT: uploads, gated/private downloads and repo work.",
                NeauxLinks.hasHf(this),
                "OPEN TOKEN PAGE", () -> NeauxLinks.open(this, NeauxLinks.HF_TOKENS_PAGE),
                "PASTE TOKEN", () -> tokenSheet(true));
        serviceCard("OPENHANDS", NeauxLinks.hasOpenHands(this) ? "● API KEY SAVED" : "○ NOT LINKED",
                "OpenHands Cloud API key for remote agent conversations.", NeauxLinks.hasOpenHands(this),
                "OPEN API KEYS", () -> NeauxLinks.open(this, NeauxLinks.OPENHANDS_KEYS_PAGE),
                "PASTE API KEY", () -> tokenSheet(false));
        agentCard("opencode");
        agentCard("agy");

        primary("CONTINUE TO AGENT", v -> {
            noAutoAdvance = false;
            go(BRAIN);
        });
        secondary("SKIP LINKS FOR NOW", v -> go(BRAIN));
    }

    private void githubCard() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
        c.setBackground(outlined(this, CARD, 12, GitHub.login != null && !GitHub.login.isEmpty() ? OK : OUTLINE, 1));
        elevate(c, 2);
        LinearLayout head = row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title(this, "GITHUB", 14), weight1());
        String status = GitHub.login == null ? "○ CHECKING"
                : GitHub.login.isEmpty() ? "○ NOT LINKED" : "● @" + GitHub.login;
        head.addView(monoText(this, status, 10, GitHub.login != null && !GitHub.login.isEmpty() ? OK : NeauxTheme.WARN));
        c.addView(head, full());
        c.addView(single(monoText(this, "Git clone, push and pull requests from the Linux sandbox.",
                10, MUTED)));
        if (GitHub.step == GitHub.Step.WAITING) {
            TextView code = monoText(this, GitHub.code, 28, ACCENT_TEXT);
            code.setGravity(Gravity.CENTER);
            code.setTextIsSelectable(true);
            c.addView(code, full());
            Button open = outlinedButton(this, "OPEN GITHUB + COPY CODE", ACCENT_TEXT);
            open.setOnClickListener(v -> openGitHub());
            c.addView(open, full());
        } else if (GitHub.step == GitHub.Step.INSTALLING || GitHub.step == GitHub.Step.FINISHING) {
            LinearLayout spin = row(this);
            spin.addView(spinner(this, 20));
            TextView t = text(this, GitHub.step == GitHub.Step.INSTALLING
                    ? "Installing git and GitHub CLI…" : "Finishing sign-in…", 13, TEXT);
            t.setPaddingRelative(dp(this, 10), 0, 0, 0);
            spin.addView(t, weight1());
            c.addView(spin, full());
        } else if (GitHub.login == null || GitHub.login.isEmpty()) {
            Button b = outlinedButton(this, "LINK GITHUB IN BROWSER", ACCENT_TEXT);
            b.setOnClickListener(v -> {
                if (!Linux.installed(this)) {
                    Toast.makeText(this, "Download the backend first.", Toast.LENGTH_SHORT).show();
                    go(BACKEND);
                    return;
                }
                GitHub.signIn(this);
                render();
            });
            c.addView(b, full());
        } else {
            Button b = outlinedButton(this, "OPEN GITHUB SETTINGS", MUTED);
            b.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
            c.addView(b, full());
        }
        if (GitHub.step == GitHub.Step.ERROR) {
            c.addView(monoText(this, "✖ " + GitHub.error, 10, ERR));
        }
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 10);
        body.addView(c, p);
    }

    private void serviceCard(String name, String status, String detail, boolean linked,
                             String openLabel, Runnable open, String pasteLabel, Runnable paste) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
        c.setBackground(outlined(this, CARD, 12, linked ? OK : OUTLINE, 1));
        elevate(c, 2);
        LinearLayout head = row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title(this, name, 14), weight1());
        head.addView(monoText(this, status, 10, linked ? OK : NeauxTheme.WARN));
        c.addView(head, full());
        c.addView(single(monoText(this, detail, 10, MUTED)));
        LinearLayout actions = row(this);
        Button o = outlinedButton(this, openLabel, ACCENT_TEXT);
        o.setOnClickListener(v -> open.run());
        actions.addView(o, new LinearLayout.LayoutParams(0, dp(this, 40), 1));
        Button p = outlinedButton(this, pasteLabel, linked ? MUTED : ACCENT_TEXT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 40), 1);
        lp.setMarginStart(dp(this, 6));
        p.setOnClickListener(v -> paste.run());
        actions.addView(p, lp);
        c.addView(actions, full());
        LinearLayout.LayoutParams outer = full();
        outer.topMargin = dp(this, 10);
        body.addView(c, outer);
    }

    private void agentCard(String agent) {
        Account a = Account.of(agent);
        boolean ready = a.ready();
        String name = a.name();
        String detail = agent.equals("opencode")
                ? "Free models, no account required. Connects providers in its own screen."
                : "Google account and optional AI Pro/Ultra plan.";
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
        c.setBackground(outlined(this, CARD, 12, ready ? OK : OUTLINE, 1));
        elevate(c, 2);
        LinearLayout head = row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(title(this, name.toUpperCase(), 14), weight1());
        head.addView(monoText(this, ready ? "● READY" : "○ " + a.step.name().replace('_', ' '), 9,
                ready ? OK : MUTED));
        c.addView(head, full());
        c.addView(single(monoText(this, detail, 10, MUTED)));
        Button b = outlinedButton(this, ready ? "OPEN " + name.toUpperCase() : "INSTALL / SIGN IN",
                ready ? MUTED : ACCENT_TEXT);
        b.setOnClickListener(v -> startActivity(new Intent(this, SignInActivity.class).putExtra("agent", agent)));
        c.addView(b, full());
        LinearLayout.LayoutParams outer = full();
        outer.topMargin = dp(this, 10);
        body.addView(c, outer);
    }

    private void openGitHub() {
        try {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("GitHub code", GitHub.code));
            Toast.makeText(this, "Code copied. Paste it on GitHub's page.", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
        }
        openUrl("https://github.com/login/device");
    }

    private void tokenSheet(boolean huggingFace) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint(huggingFace ? "hf_…" : "OpenHands API key");
        field.setTextColor(TEXT);
        field.setHintTextColor(MUTED);
        field.setTypeface(android.graphics.Typeface.MONOSPACE);
        field.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(huggingFace ? "Hugging Face token" : "OpenHands API key")
                .setMessage(huggingFace
                        ? "Optional. Paste a Hugging Face PAT for uploads, gated/private downloads and repo work. Public model cards download without it. It is stored encrypted on this phone."
                        : "Create an API key in OpenHands Cloud, copy it, and paste it here. It is stored encrypted on this phone.")
                .setView(field)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("VERIFY + SAVE", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String token = field.getText().toString().trim();
            if (token.isEmpty()) {
                field.setError("Paste a token");
                return;
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            final Context app = getApplicationContext();
            new Thread(() -> {
                String who = null, err = null;
                try {
                    if (huggingFace) NeauxLinks.saveHf(app, token);
                    else NeauxLinks.saveOpenHands(app, token);
                    who = huggingFace ? NeauxLinks.verifyHf(token) : NeauxLinks.verifyOpenHands(token);
                } catch (Exception e) {
                    err = String.valueOf(e.getMessage());
                }
                final String name = who, error = err;
                runOnUiThread(() -> {
                    dialog.dismiss();
                    if (error != null) {
                        Toast.makeText(this, "Saved, but verification failed: " + error, Toast.LENGTH_LONG).show();
                        render();
                    } else {
                        Toast.makeText(this, (huggingFace ? "Hugging Face" : "OpenHands") + " linked"
                                + (name == null || name.isEmpty() ? "" : " as " + name), Toast.LENGTH_LONG).show();
                        render();
                    }
                });
            }, "neaux-link").start();
        }));
        dialog.show();
    }




    private void brain() {
        header(R.drawable.ms_forum, getString(R.string.onboarding_brain_title), getString(R.string.onboarding_brain_text), false);
        String cur = Prefs.agents(this);
        boolean localMode = Prefs.localSetup(this);
        LinearLayout mode = row(this);
        mode.setPaddingRelative(0, dp(this, 18), 0, dp(this, 4));
        Button localBtn = outlinedButton(this, getString(R.string.onboarding_brain_local_title),
                localMode ? ACCENT_TEXT : MUTED);
        localBtn.setOnClickListener(v -> {
            Prefs.setLocalSetup(this, true);
            Prefs.setAgents(this, "opencode");
            Prefs.setBackend(this, "opencode");
            render();
        });
        mode.addView(localBtn, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
        Button cloud = outlinedButton(this, "CLOUD", localMode ? MUTED : ACCENT_TEXT);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(this, 46), 1);
        cp.setMarginStart(dp(this, 8));
        cloud.setOnClickListener(v -> {
            Prefs.setLocalSetup(this, false);
            if ("opencode".equals(Prefs.agents(this))) {
                Prefs.setAgents(this, "claude");
                Prefs.setBackend(this, "claude");
            }
            render();
        });
        mode.addView(cloud, cp);
        body.addView(mode, full());
        TextView modeHint = text(this, localMode
                ? "LOCAL: llama.cpp runs a GGUF model on this phone. No account is needed for inference."
                : "CLOUD: an agent answers with your plan or API connection. Add a connection in Settings.",
                13, MUTED);
        modeHint.setPaddingRelative(0, dp(this, 8), 0, 0);
        body.addView(modeHint, full());
        String[][] opts = {
                {"claude", "Claude Code", getString(R.string.onboarding_brain_claude)},
                {"codex", "Codex", getString(R.string.onboarding_brain_codex)},
                {"opencode", "OpenCode", getString(R.string.onboarding_brain_opencode)},
                {"agy", "Antigravity", getString(R.string.onboarding_brain_agy)},
                {"grok", "Grok", getString(R.string.onboarding_brain_grok)},
                {"copilot", "Copilot", getString(R.string.onboarding_brain_copilot)},
                {"pi", "Pi", getString(R.string.onboarding_brain_pi)},
                {"both", "Claude Code + Codex", getString(R.string.onboarding_brain_both)},
                // a model server of your own, driven by OpenCode (it needs no account)
                {"local", getString(R.string.onboarding_brain_local_title), getString(R.string.onboarding_brain_local)},
        };
        final boolean localNow = Prefs.localSetup(this) && "opencode".equals(cur);
        for (String[] o : opts) {
            final boolean local = "local".equals(o[0]);
            boolean on = local ? localNow : o[0].equals(cur) && !("opencode".equals(o[0]) && localNow);
            LinearLayout r = row(this);
            r.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
            r.setBackground(outlined(this, CARD, 16, on ? ACCENT : OUTLINE, on ? 2 : 1));
            elevate(r, on ? 3 : 1);
            if ("both".equals(o[0])) {
                LinearLayout two = row(this);
                TextView a = agentTile(this, "claude");
                a.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 28), dp(this, 40)));
                two.addView(a);
                TextView b = agentTile(this, "codex");
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(this, 28), dp(this, 40));
                bp.setMarginStart(dp(this, 2));
                two.addView(b, bp);
                r.addView(two);
            } else if (local) {
                r.addView(icon(this, R.drawable.ms_terminal, ACCENT_TEXT, 28),
                        new LinearLayout.LayoutParams(dp(this, 40), dp(this, 40)));
            } else {
                r.addView(agentTile(this, o[0]));
            }
            LinearLayout t = column(this);
            t.setPaddingRelative(dp(this, 14), 0, dp(this, 8), 0);
            LinearLayout tr = row(this);
            tr.addView(title(this, o[1], 16));
            if ("claude".equals(o[0])) {
                TextView tag = monoText(this, getString(R.string.onboarding_recommended), 11, ACCENT_TEXT);
                tag.setPaddingRelative(dp(this, 6), dp(this, 1), dp(this, 6), dp(this, 1));
                tag.setBackground(rounded(this, ACCENT_SOFT, 6));
                LinearLayout.LayoutParams tp = wrap();
                tp.setMarginStart(dp(this, 8));
                tr.addView(tag, tp);
            }
            if (Account.known(o[0]) && Account.of(o[0]).freeTier()) {
                LinearLayout.LayoutParams tp = wrap();
                tp.setMarginStart(dp(this, 8));
                tr.addView(freeTag(this), tp);
            }
            t.addView(tr);
            t.addView(text(this, o[2], 13, MUTED));
            r.addView(t, weight1());
            r.addView(radio(on));
            r.setOnClickListener(v -> {
                Prefs.setLocalSetup(this, local);
                Prefs.setAgents(this, local ? "opencode" : o[0]);
                Prefs.setBackend(this, local ? "opencode" : Account.known(o[0]) ? o[0] : "claude");
                render();
            });
            LinearLayout.LayoutParams p = full();
            p.topMargin = dp(this, 10);
            body.addView(r, p);
        }
        primary(getString(R.string.onboarding_continue), v -> go(AGENTS));
    }

    private void agents(boolean ok) {
        header(R.drawable.ms_terminal, getString(ok ? R.string.onboarding_agents_done_title : R.string.onboarding_agents_title),
                ok && "both".equals(Prefs.agents(this)) ? getString(R.string.onboarding_agents_done_both)
                        : getString(ok ? R.string.onboarding_agents_done : R.string.onboarding_agents_text, agentNames()), ok);
        boolean first = true;
        for (String a : wanted(this)) {
            Account acc = Account.of(a);
            boolean installed = SetupState.installed(this, a), signed = SetupState.signedIn(this, a);
            boolean installing = acc.step == Account.Step.INSTALLING;
            LinearLayout card = column(this);
            card.setPaddingRelative(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
            card.setBackground(rounded(this, CARD, 16));
            elevate(card, 2);
            LinearLayout r = row(this);
            r.addView(agentTile(this, a));
            LinearLayout t = column(this);
            t.setPaddingRelative(dp(this, 12), 0, 0, 0);
            t.addView(title(this, acc.name(), 15));
            t.addView(single(monoText(this, signed ? (acc.connectsInTerminal() ? getString(R.string.onboarding_agent_ready,
                    acc.plan.isEmpty() ? getString(R.string.onboarding_agent_free_models) : acc.planLabel())
                    : acc.email.isEmpty() ? getString(R.string.onboarding_agent_signed_in)
                    : getString(R.string.onboarding_agent_signed_in_as, acc.email))
                    : getString(installing ? R.string.onboarding_agent_installing : installed
                    ? R.string.onboarding_agent_installed : R.string.onboarding_agent_not_installed), 12,
                    signed ? OK : MUTED)));
            r.addView(t, weight1());
            if (signed) r.addView(icon(this, R.drawable.ms_check, OK, 22));
            else if (installing) r.addView(spinner(this, 20));
            card.addView(r, full());
            if (!signed) {
                TextView how = text(this, installing ? acc.detail
                        : acc.step == Account.Step.ERROR ? acc.detail
                        : installed ? getString(acc.claude() ? R.string.onboarding_agent_sign_in_claude : acc.opencode()
                        ? R.string.onboarding_agent_checking_opencode : acc.agy() ? R.string.onboarding_agent_sign_in_agy
                        : acc.grok() ? R.string.onboarding_agent_sign_in_grok
                        : acc.copilot() ? R.string.onboarding_agent_sign_in_copilot
                        : acc.pi() ? R.string.onboarding_agent_sign_in_pi : R.string.onboarding_agent_sign_in_codex)
                        : Ui.downloadNote(this, getString(acc.claude() ? R.string.onboarding_agent_download_claude
                        : acc.opencode() ? R.string.onboarding_agent_download_opencode
                        : acc.agy() ? R.string.onboarding_agent_download_agy
                        : acc.grok() ? R.string.onboarding_agent_download_grok
                        : acc.copilot() ? R.string.onboarding_agent_download_copilot
                        : acc.pi() ? R.string.onboarding_agent_download_pi
                        : R.string.onboarding_agent_download_codex)), 14,
                        acc.step == Account.Step.ERROR ? ERR : MUTED);
                how.setPaddingRelative(0, dp(this, 10), 0, installing ? 0 : dp(this, 10));
                card.addView(how);
                if (!installing && !(installed && acc.opencode())) {
                    Button b = button(this, installed ? getString(acc.claude() ? R.string.onboarding_sign_in_claude
                            : acc.agy() ? R.string.onboarding_sign_in_google : acc.grok() ? R.string.onboarding_sign_in_grok
                            : acc.copilot() ? R.string.signin_with_github : acc.pi() ? R.string.signin_connect_provider
                            : R.string.onboarding_sign_in_chatgpt)
                            : getString(R.string.onboarding_install_agent, acc.name()), first);
                    b.setOnClickListener(v -> {
                        if (installed) startActivity(new Intent(this, SignInActivity.class).putExtra("agent", a));
                        else acc.install(this);
                    });
                    card.addView(b, wrap());
                    first = false;
                }
            }
            LinearLayout.LayoutParams p = full();
            p.topMargin = dp(this, 12);
            body.addView(card, p);
        }
        if (Prefs.localSetup(this)) {
            onPhoneCard();
            localServerCard();
        }
        if (!ok) {
            note(getString(R.string.onboarding_agents_wifi));
            stuck(getString(R.string.onboarding_stuck_sign_in_q), getString(R.string.onboarding_stuck_sign_in_a),
                    getString(R.string.onboarding_stuck_install_q), getString(R.string.onboarding_stuck_install_a));
        }
    }

    /** The fast default: Qwen 0.5B and llama.cpp download together, no Linux needed. */
    private void onPhoneCard() {
        OnPhone.Model m = OnPhone.defaultModel(this);
        boolean have = OnPhone.downloaded(this, m), engine = OnPhone.engineReady(this);
        LinearLayout card = column(this);
        card.setPaddingRelative(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
        card.setBackground(outlined(this, CARD, 16, ACCENT, 2));
        elevate(card, 3);
        LinearLayout r = row(this);
        r.addView(icon(this, R.drawable.ms_terminal, ACCENT_TEXT, 28),
                new LinearLayout.LayoutParams(dp(this, 40), dp(this, 40)));
        LinearLayout t = column(this);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        t.addView(title(this, "ON-DEVICE DEFAULT", 15));
        t.addView(single(monoText(this, m.name + " + LLAMA.CPP  ·  " + DeviceProfile.bytes(m.size)
                + " model", 11, MUTED)));
        r.addView(t, weight1());
        if (have && engine) r.addView(icon(this, R.drawable.ms_check, OK, 22));
        card.addView(r, full());
        card.addView(text(this, "Small, fast and under 1.5 GB. The engine and model download in parallel, "
                + "with resume; no Linux is needed to run it.", 13, MUTED));
        if (phoneBusy) {
            LinearLayout spin = row(this);
            spin.setPaddingRelative(0, dp(this, 10), 0, 0);
            spin.addView(spinner(this, 20));
            TextView s = text(this, "Downloading engine + model…", 13, TEXT);
            s.setPaddingRelative(dp(this, 10), 0, 0, 0);
            spin.addView(s, weight1());
            card.addView(spin, full());
        } else if (!(have && engine)) {
            Button b = button(this, "FAST TRACK DOWNLOAD", true);
            b.setOnClickListener(v -> {
                phoneBusy = true;
                render();
                final Context app = getApplicationContext();
                new Thread(() -> {
                    OnPhone.cancelled = false;
                    OnPhone.download(app, m);
                    runOnUiThread(() -> {
                        phoneBusy = false;
                        render();
                        checkAdvance();
                    });
                }, "neaux-onphone").start();
            });
            card.addView(b, wrap());
        }
        LinearLayout.LayoutParams lp = full();
        lp.topMargin = dp(this, 12);
        body.addView(card, lp);
    }

    /** "Local model": the user's own server, added in the sheet every service is (the guide goes on once it's saved). */
    private void localServerCard() {
        Providers.P p = localServer();
        // a server saved before "Local model" was picked: OpenCode's chats use it from now on, unless the user
        // chose another default for OpenCode themselves
        if (p != null && Prefs.agentDefault(this, "opencode").isEmpty()) {
            Prefs.setAgentDefault(this, "opencode", Providers.ref(p, p.defaultModel()));
            ChatHub.get(this).changed();
        }
        LinearLayout card = column(this);
        card.setPaddingRelative(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
        card.setBackground(rounded(this, CARD, 16));
        elevate(card, 2);
        LinearLayout r = row(this);
        r.addView(icon(this, R.drawable.ms_terminal, ACCENT_TEXT, 28), new LinearLayout.LayoutParams(dp(this, 40), dp(this, 40)));
        LinearLayout t = column(this);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        t.addView(title(this, getString(R.string.onboarding_local_server_title), 15));
        t.addView(single(monoText(this, p == null ? getString(R.string.onboarding_local_server_none)
                : getString(R.string.onboarding_local_server_added, p.name), 12, p == null ? MUTED : OK)));
        r.addView(t, weight1());
        if (p != null) r.addView(icon(this, R.drawable.ms_check, OK, 22));
        card.addView(r, full());
        if (p == null) {
            TextView how = text(this, getString(R.string.onboarding_local_server_text), 14, MUTED);
            how.setPaddingRelative(0, dp(this, 10), 0, dp(this, 10));
            card.addView(how);
            Button b = button(this, getString(R.string.onboarding_local_server_add), SetupState.signedIn(this, "opencode"));
            b.setOnClickListener(v -> ServiceEditor.add(this, "Ollama", saved -> {
                render();
                checkAdvance();
            }));
            card.addView(b, wrap());
        }
        LinearLayout.LayoutParams lp = full();
        lp.topMargin = dp(this, 12);
        body.addView(card, lp);
    }

    private void background(boolean ok) {
        header(R.drawable.ms_build_circle, getString(R.string.onboarding_background_title),
                getString(ok ? R.string.onboarding_background_done : R.string.onboarding_background_text), ok);
        if (!ok) {
            primary(getString(R.string.onboarding_allow), v -> startActivity(new Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
            secondary(getString(R.string.onboarding_skip_for_now), v -> go(SAFETY));
        }
    }

    private void safety() {
        header(R.drawable.ms_shield_person, getString(R.string.onboarding_safety_title),
                getString(R.string.onboarding_safety_text), false);
        boolean auto = Prefs.autonomousDefault(this);
        String[][] opts = {
                {"ask", getString(R.string.onboarding_safety_ask_title), getString(R.string.onboarding_safety_ask_text)},
                {"auto", getString(R.string.onboarding_safety_auto_title), getString(R.string.onboarding_safety_auto_text)},
        };
        for (String[] o : opts) {
            boolean on = "auto".equals(o[0]) == auto;
            LinearLayout r = row(this);
            r.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
            r.setBackground(outlined(this, CARD, 16, on ? ACCENT : OUTLINE, on ? 2 : 1));
            LinearLayout t = column(this);
            t.setPaddingRelative(0, 0, dp(this, 8), 0);
            t.addView(title(this, o[1], 16));
            t.addView(text(this, o[2], 13, MUTED));
            r.addView(t, weight1());
            r.addView(radio(on));
            r.setOnClickListener(v -> {
                Prefs.setAutonomousDefault(this, "auto".equals(o[0]));
                render();
            });
            LinearLayout.LayoutParams p = full();
            p.topMargin = dp(this, 10);
            body.addView(r, p);
        }
        note(getString(R.string.onboarding_safety_note));
        primary(getString(R.string.onboarding_continue), v -> go(TRY));
    }

    private void tryIt() {
        header(R.drawable.ms_check, getString(R.string.onboarding_try_title), getString(R.string.onboarding_try_text), true);
        String prompt = getString(R.string.onboarding_try_prompt);
        TextView ex = monoText(this, getString(R.string.onboarding_try_prompt_quoted, prompt), 13, TEXT);
        ex.setPaddingRelative(dp(this, 14), dp(this, 12), dp(this, 14), dp(this, 12));
        ex.setBackground(rounded(this, CARD, 12));
        LinearLayout.LayoutParams ep = full();
        ep.topMargin = dp(this, 16);
        body.addView(ex, ep);
        note(getString(R.string.onboarding_try_tip));
        primary(getString(R.string.onboarding_try_now), v -> {
            Prefs.setOnboarded(this, true);
            Dependencies.ensureAll(this);
            ChatHub hub = ChatHub.get(this);
            Sessions.Session s = hub.create(Prefs.backend(this));
            hub.select(s);
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
            startActivity(new Intent(this, ChatActivity.class).putExtra("id", s.id)
                    .putExtra("draft", prompt));
            finish();
        });
        secondary(getString(R.string.onboarding_go_to_chats), v -> finishGuide());
    }

    // ------------------------------------------------------------ pieces

    private void header(int iconRes, String title, String sub, boolean ok) {
        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(oval(ok ? Theme.withAlpha(OK, 0x2E) : ACCENT_SOFT));
        ic.addView(icon(this, ok ? R.drawable.ms_check : iconRes, ok ? OK : ACCENT_TEXT, 28),
                new FrameLayout.LayoutParams(dp(this, 28), dp(this, 28), Gravity.CENTER));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(this, 56), dp(this, 56));
        ip.topMargin = dp(this, 8);
        body.addView(ic, ip);
        TextView t = title(this, title, 26);
        t.setPaddingRelative(0, dp(this, 18), 0, dp(this, 6));
        body.addView(t);
        body.addView(text(this, sub, 16, MUTED));
    }

    private void note(String s) {
        TextView t = text(this, s, 14, MUTED);
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 14);
        body.addView(t, p);
    }

    private void numbered(String[] lines) {
        LinearLayout box = column(this);
        box.setPaddingRelative(dp(this, 16), dp(this, 6), dp(this, 16), dp(this, 14));
        box.setBackground(rounded(this, CARD, 16));
        for (int i = 0; i < lines.length; i++) {
            LinearLayout r = row(this);
            r.setGravity(Gravity.TOP);
            r.setPaddingRelative(0, dp(this, 10), 0, 0);
            TextView n = monoText(this, String.valueOf(i + 1), 12, ACCENT_TEXT);
            n.setTypeface(mono(this, 600));
            n.setGravity(Gravity.CENTER);
            n.setBackground(outlined(this, 0x00000000, 11, ACCENT, 2));
            r.addView(n, new LinearLayout.LayoutParams(dp(this, 22), dp(this, 22)));
            TextView t = text(this, lines[i], 15, TEXT);
            t.setPaddingRelative(dp(this, 12), dp(this, 1), 0, 0);
            r.addView(t, weight1());
            box.addView(r, full());
        }
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 18);
        body.addView(box, p);
    }

    private void bullet(LinearLayout list, int iconRes, String title, String sub) {
        LinearLayout r = row(this);
        r.setGravity(Gravity.TOP);
        r.setPaddingRelative(0, dp(this, 10), 0, dp(this, 10));
        r.addView(icon(this, iconRes, ACCENT_TEXT, 22));
        LinearLayout t = column(this);
        t.setPaddingRelative(dp(this, 14), 0, 0, 0);
        t.addView(title(this, title, 15));
        t.addView(text(this, sub, 14, MUTED));
        r.addView(t, weight1());
        list.addView(r, full());
    }

    private void statusLine(String what, boolean on) {
        LinearLayout r = row(this);
        r.setPaddingRelative(0, dp(this, 14), 0, 0);
        r.addView(dot(this, on ? OK : CARD2, 10));
        TextView t = text(this, what + (on ? ": allowed" : ": not yet"), 15, on ? TEXT : MUTED);
        t.setPaddingRelative(dp(this, 10), 0, 0, 0);
        r.addView(t);
        body.addView(r, full());
    }

    /** Shown after a first try at the accessibility switch on Android 13+. */
    private void restrictedHelp() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 16), dp(this, 14), dp(this, 16), dp(this, 14));
        c.setBackground(outlined(this, CARD, 16, Theme.withAlpha(ACCENT, 0x59), 1));
        c.addView(title(this, getString(R.string.onboarding_access_greyed_title), 15));
        TextView t = text(this, getString(R.string.onboarding_access_restricted_steps), 14, MUTED);
        t.setLineSpacing(0, 1.2f);
        t.setPaddingRelative(0, dp(this, 6), 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 16);
        body.addView(c, p);
    }

    private void stuck(String q1, String a1, String q2, String a2) {
        LinearLayout c = column(this);
        LinearLayout head = row(this);
        head.setPaddingRelative(0, dp(this, 10), 0, dp(this, 10));
        head.setBackgroundResource(ripple(this, false));
        TextView h = title(this, getString(R.string.onboarding_stuck), 14);
        h.setTextColor(ACCENT_TEXT);
        head.addView(h, weight1());
        head.addView(icon(this, stuckOpen ? R.drawable.ms_expand_less : R.drawable.ms_expand_more, ACCENT_TEXT, 20));
        head.setOnClickListener(v -> {
            stuckOpen = !stuckOpen;
            render();
        });
        c.addView(head, full());
        if (stuckOpen) {
            qa(c, q1, a1);
            if (q2 != null) qa(c, q2, a2);
        }
        LinearLayout.LayoutParams p = full();
        p.topMargin = dp(this, 18);
        body.addView(c, p);
    }

    private void qa(LinearLayout c, String q, String a) {
        TextView qt = title(this, q, 14);
        qt.setPaddingRelative(0, dp(this, 6), 0, dp(this, 2));
        c.addView(qt);
        c.addView(text(this, a, 14, MUTED));
    }

    private View radio(boolean on) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(outlined(this, 0x00000000, 11, on ? ACCENT : MUTED, 2));
        if (on) {
            View in = new View(this);
            in.setBackground(oval(ACCENT));
            f.addView(in, new FrameLayout.LayoutParams(dp(this, 10), dp(this, 10), Gravity.CENTER));
        }
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(this, 22), dp(this, 22)));
        return f;
    }

    private void primary(String label, View.OnClickListener l) {
        Button b = button(this, label, true);
        b.setOnClickListener(l);
        bottom.addView(b, bigButton());
    }

    private void secondary(String label, View.OnClickListener l) {
        Button b = button(this, label, false);
        b.setBackgroundResource(ripple(this, false));
        b.setTextColor(TEXT);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = bigButton();
        p.topMargin = dp(this, 4);
        bottom.addView(b, p);
    }

    private LinearLayout.LayoutParams bigButton() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 52));
    }

    private String agentNames() {
        String a = Prefs.agents(this);
        return "both".equals(a) ? getString(R.string.onboarding_agent_names_both) : Account.nameOf(a);
    }

    private void openAppInfo(String pkg) {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
    }

    private void openUrl(String url) {
        Ui.openLink(this, url);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        render();
        checkAdvance();
    }
}
