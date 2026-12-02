package app.neaux.assistant;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.models.DeviceProfile;
import app.neaux.ui.NeauxTheme;

import java.util.ArrayList;
import java.util.List;

import static app.neaux.assistant.Ui.*;

/** Self-check and safe repair for the local runtime, agent setup and phone integrations. */
public class NeauxDiagnosticsActivity extends Screen {
    private LinearLayout body;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean running;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.edgeToEdge(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.addView(topBar(), full());
        ScrollView sv = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 32));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(protect(insets(root)));
    }

    private View topBar() {
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NeauxTheme.BG);
        top.setPaddingRelative(dp(this, 8), dp(this, 8), dp(this, 8), dp(this, 8));
        Button back = outlinedButton(this, "‹ BACK", NeauxTheme.PRIMARY);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView title = NeauxTheme.label(this, "DIAGNOSTICS // REPAIR", 14, NeauxTheme.PRIMARY);
        title.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(title, weight1());
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        runChecks();
    }

    private void runChecks() {
        body.removeAllViews();
        body.addView(NeauxTheme.mono(this, running ? "SCANNING…" : "SELF-CHECK", 12, NeauxTheme.SECONDARY), gap(0));
        body.addView(NeauxTheme.mono(this, "Neaux can verify its own runtime and phone integrations. "
                + "Repair performs safe local actions only: it never grants Android permissions or downloads a model without you.",
                11, NeauxTheme.MUTED), gap(4));

        List<Check> checks = checks();
        int ok = 0;
        for (Check c : checks) if (c.ok) ok++;
        LinearLayout summary = panel("SUMMARY");
        summary.addView(NeauxTheme.label(this, ok + " / " + checks.size() + " CHECKS PASS", 14,
                ok == checks.size() ? NeauxTheme.PRIMARY : NeauxTheme.WARN));
        body.addView(summary, gap(8));

        for (Check c : checks) {
            LinearLayout row = panel(c.name);
            LinearLayout line = row(this);
            line.addView(NeauxTheme.mono(this, c.ok ? "● PASS" : "○ FAIL", 11,
                    c.ok ? NeauxTheme.PRIMARY : NeauxTheme.DANGER));
            TextView detail = NeauxTheme.mono(this, c.detail, 10, c.ok ? NeauxTheme.TEXT2 : NeauxTheme.WARN);
            detail.setPaddingRelative(dp(this, 8), 0, 0, 0);
            line.addView(detail, weight1());
            row.addView(line);
            if (!c.ok && c.fix != null) {
                Button fix = outlinedButton(this, c.fix, NeauxTheme.SECONDARY);
                fix.setOnClickListener(v -> {
                    if (c.action != null) c.action.run();
                });
                row.addView(fix, gap(6));
            }
            body.addView(row, gap(5));
        }

        Button repair = outlinedButton(this, "REPAIR SAFE ITEMS", NeauxTheme.PRIMARY);
        repair.setOnClickListener(v -> repair());
        body.addView(repair, gap(12));
        Button library = outlinedButton(this, "OPEN MODEL LIBRARY", NeauxTheme.SECONDARY);
        library.setOnClickListener(v -> startActivity(new Intent(this, NeauxModelLibraryActivity.class)));
        body.addView(library, gap(6));
        Button engine = outlinedButton(this, "ENGINE / MODEL SETUP", NeauxTheme.SECONDARY);
        engine.setOnClickListener(v -> startActivity(new Intent(this, NeauxModelLibraryActivity.class)));
        body.addView(engine, gap(6));
    }

    private List<Check> checks() {
        List<Check> out = new ArrayList<>();
        DeviceProfile d = DeviceProfile.of(this);
        out.add(new Check("LINUX HELPER", Linux.installed(this), Linux.installed(this)
                ? "Alpine rootfs present" : "Not installed. Run onboarding or open Setup.", "OPEN SETUP",
                () -> startActivity(new Intent(this, SetupActivity.class))));
        out.add(new Check("LOCAL ENGINE", OnPhone.engineReady(this), OnPhone.engineReady(this)
                ? "llama.cpp " + OnPhone.ENGINE : "Not installed. Download a model to fetch it.", "MODEL LIBRARY",
                () -> startActivity(new Intent(this, NeauxModelLibraryActivity.class))));
        int models = OnPhone.downloaded(this).size();
        out.add(new Check("LOCAL MODELS", models > 0, models > 0 ? models + " model(s) ready" : "No local GGUF downloaded",
                "MODEL LIBRARY", () -> startActivity(new Intent(this, NeauxModelLibraryActivity.class))));
        out.add(new Check("LOCAL SERVICE", Providers.find(OnPhone.ID) != null,
                Providers.find(OnPhone.ID) != null ? "On this phone is registered" : "Register a downloaded model",
                "SYNC", () -> {
                    OnPhone.sync(this);
                    runChecks();
                }));
        out.add(new Check("BACKEND", !Prefs.backend(this).isEmpty(), "Backend: " + Prefs.backend(this), "SETUP",
                () -> startActivity(new Intent(this, SetupActivity.class))));
        String login = GitHub.login;
        out.add(new Check("GITHUB PROFILE", login != null && !login.isEmpty(),
                login == null ? "Checking…" : login.isEmpty() ? "Not linked" : "@" + login, "LINK",
                () -> startActivity(new Intent(this, GitHubActivity.class))));
        out.add(new Check("MCP SERVERS", !McpServers.all().isEmpty(),
                McpServers.all().size() + " configured", "CONFIGURE",
                () -> startActivity(new Intent(this, McpServersActivity.class))));
        out.add(new Check("BUBBLE / ACCESS", NeauxService.get() != null,
                NeauxService.get() != null ? "Accessibility service connected" : "Bubble unavailable until access is on",
                "OPEN ACCESS", () -> openAccessibilitySettings(this)));
        out.add(new Check("OVERLAY", Settings.canDrawOverlays(this),
                Settings.canDrawOverlays(this) ? "Overlay allowed" : "Bubble overlay not allowed", "APP INFO",
                () -> openAppInfo(getPackageName())));
        out.add(new Check("STORAGE", d.freeStorage > 500L << 20,
                DeviceProfile.bytes(d.freeStorage) + " free", null, null));
        out.add(new Check("MEMORY", d.availableRam > 1L << 30 || d.totalRam > 4L << 30,
                DeviceProfile.bytes(d.availableRam) + " available / " + DeviceProfile.bytes(d.totalRam), null, null));
        ConnectivityManager cm = getSystemService(ConnectivityManager.class);
        boolean net = false;
        if (cm != null) {
            Network n = cm.getActiveNetwork();
            NetworkCapabilities cap = n == null ? null : cm.getNetworkCapabilities(n);
            net = cap != null && cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        }
        out.add(new Check("NETWORK", net, net ? "Internet reachable" : "No active internet connection", null, null));
        return out;
    }

    private void repair() {
        if (running) return;
        running = true;
        final Dialog d = progressDialog(this, "Repairing safe local items…");
        d.show();
        new Thread(() -> {
            StringBuilder done = new StringBuilder();
            try {
                if (Linux.installed(this)) {
                    Helper.sync(this);
                    done.append("helper files synced\n");
                }
                OnPhone.sync(this);
                done.append("local model registry synced\n");
                Providers.refresh(this);
                done.append("provider list refreshed\n");
                if (Linux.installed(this)) GitHub.refresh(this);
                done.append("GitHub state refreshed\n");
                NeauxService.restoreAccess(this);
                done.append("accessibility state checked\n");
                NeauxStore.log(this, "info", "diagnostics", "safe repair: " + done.toString().replace("\n", ", "));
            } catch (Exception e) {
                done.append("repair stopped: ").append(e.getMessage()).append("\n");
                NeauxStore.log(this, "error", "diagnostics", "repair failed: " + e.getMessage());
            }
            final String text = done.toString();
            main.post(() -> {
                running = false;
                d.dismiss();
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, text.trim().isEmpty() ? "Nothing to repair" : "Repair complete", Toast.LENGTH_LONG).show();
                runChecks();
            });
        }, "neaux-diagnostics").start();
    }

    private LinearLayout panel(String title) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 9));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false, false));
        c.addView(NeauxTheme.label(this, "▚ " + title, 10, NeauxTheme.PRIMARY));
        return c;
    }

    private static final class Check {
        final String name, detail, fix;
        final boolean ok;
        final Runnable action;

        Check(String name, boolean ok, String detail, String fix, Runnable action) {
            this.name = name;
            this.ok = ok;
            this.detail = detail;
            this.fix = fix;
            this.action = action;
        }
    }

    private void openAppInfo(String pkg) {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
        } catch (Exception ignored) {
        }
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
