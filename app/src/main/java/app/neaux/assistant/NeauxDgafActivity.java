package app.neaux.assistant;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.dgaf.DgafManager;
import app.neaux.ui.NeauxTheme;

import java.util.List;

import static app.neaux.assistant.Ui.*;

/** DGAF mode: two explicit warnings, a 45-second countdown, capability readiness, task scope and the audit chain. */
public class NeauxDgafActivity extends Screen {
    private LinearLayout body;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.apply(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.addView(topBar(), full());
        ScrollView sv = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 40));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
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
        TextView t = NeauxTheme.label(this, "DGAF MODE", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        boolean enabled = DgafManager.isEnabled(this);
        boolean paused = DgafManager.isPaused(this);

        TextView banner = NeauxTheme.label(this,
                enabled ? (paused ? "◼ DGAF PAUSED" : "▲ DGAF ACTIVE") : "■ DGAF OFF",
                14, enabled ? (paused ? NeauxTheme.WARN : NeauxTheme.PRIMARY) : NeauxTheme.MUTED);
        banner.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, enabled && !paused));
        banner.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        body.addView(banner, full());

        body.addView(NeauxTheme.mono(this,
                "DGAF = Don't Gate Agent Functions. Experimental. It pre-grants device capabilities the user "
                        + "has actually enabled and removes in-app approval gates for on-task actions only. "
                        + "Android never lets an app grant itself special access.", 12, NeauxTheme.TEXT2), gap(10));

        if (!enabled) {
            body.addView(warningCard(), gap(14));
            Button enable = button(this, "ENABLE DGAF", true);
            enable.setBackground(NeauxTheme.panel(this, NeauxTheme.PRIMARY, true));
            enable.setTextColor(NeauxTheme.BG);
            enable.setOnClickListener(v -> warningOne());
            body.addView(enable, gap(10));
        } else {
            Button kill = button(this, "KILL SWITCH — TURN DGAF OFF", true);
            kill.setBackground(NeauxTheme.panel(this, NeauxTheme.DANGER, true));
            kill.setTextColor(Color.WHITE);
            kill.setOnClickListener(v -> confirmSheet(this, "Kill DGAF?",
                    "This turns DGAF off immediately. The audit log stays.", "Kill DGAF", true, () -> {
                        DgafManager.kill(this, "kill switch from DGAF screen");
                        render();
                    }));
            body.addView(kill, gap(10));
            LinearLayout row = row(this);
            Button pause = outlinedButton(this, paused ? "RESUME" : "PAUSE", NeauxTheme.WARN);
            pause.setOnClickListener(v -> {
                if (paused) DgafManager.resume(this);
                else DgafManager.pause(this);
                render();
            });
            row.addView(pause, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
            Button scope = outlinedButton(this, "TASK SCOPE", NeauxTheme.SECONDARY);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 46), 1);
            lp.setMarginStart(dp(this, 8));
            scope.setOnClickListener(v -> editScope());
            row.addView(scope, lp);
            body.addView(row, gap(8));
        }

        body.addView(section("TASK SCOPE"), gap(16));
        body.addView(NeauxTheme.mono(this,
                "objective: " + empty(DgafManager.objective(this)) + "\n"
                        + "domains: " + empty(DgafManager.domains(this)) + "\n"
                        + "stop: " + empty(DgafManager.stopConditions(this)) + "\n"
                        + "budget: " + (DgafManager.budgetMinutes(this) == 0 ? "not set" : DgafManager.budgetMinutes(this) + " min"),
                12, NeauxTheme.TEXT2), gap(6));

        body.addView(section("CAPABILITY READINESS"), gap(16));
        body.addView(NeauxTheme.mono(this, "Tap a row to open the Android setting. Neaux re-checks it when you come back.",
                11, NeauxTheme.MUTED), gap(6));
        List<DgafManager.Capability> caps = DgafManager.capabilities(this);
        for (DgafManager.Capability c : caps) body.addView(capRow(c), gap(4));

        body.addView(section("AUDIT CHAIN"), gap(16));
        Object[] verify = DgafManager.verify(this);
        TextView v = NeauxTheme.mono(this, verify[1] == Boolean.TRUE
                ? "✔ " + verify[0] + " entries · " + verify[2]
                : "✖ " + verify[0] + " entries · " + verify[2], 12,
                verify[1] == Boolean.TRUE ? NeauxTheme.PRIMARY : NeauxTheme.DANGER);
        body.addView(v, gap(6));
        LinearLayout auditBtns = row(this);
        Button view = outlinedButton(this, "VIEW", NeauxTheme.SECONDARY);
        view.setOnClickListener(x -> showAudit());
        auditBtns.addView(view, new LinearLayout.LayoutParams(0, dp(this, 44), 1));
        Button share = outlinedButton(this, "EXPORT", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(this, 44), 1);
        slp.setMarginStart(dp(this, 8));
        share.setOnClickListener(x -> exportAudit());
        auditBtns.addView(share, slp);
        body.addView(auditBtns, gap(6));
        body.addView(NeauxTheme.mono(this,
                "The log is append-only and hash-chained. DGAF cannot be enabled or the log disabled by the agent.",
                11, NeauxTheme.MUTED), gap(6));
    }

    private View warningCard() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
        c.addView(NeauxTheme.label(this, "⚠ EXPERIMENTAL · UNSAFE AT BEST", 13, NeauxTheme.DANGER));
        c.addView(NeauxTheme.mono(this,
                "DGAF removes in-app approval gates for on-task actions. The agent may take destructive actions. "
                        + "You are totally responsible for damage to the device, data loss, financial loss, messages sent, "
                        + "or any other carnage caused by DGAF mode. It cannot grant Android special access by itself.",
                12, NeauxTheme.TEXT2), gap(8));
        return c;
    }

    private View capRow(DgafManager.Capability c) {
        LinearLayout r = row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 8), dp(this, 10));
        r.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.mono(this, c.label, 12, NeauxTheme.TEXT));
        int color = DgafManager.GRANTED.equals(c.status) ? NeauxTheme.PRIMARY
                : DgafManager.ADVANCED.equals(c.status) ? NeauxTheme.WARN
                : DgafManager.OPTIONAL.equals(c.status) ? NeauxTheme.SECONDARY : NeauxTheme.MUTED;
        t.addView(NeauxTheme.mono(this, c.status + " · " + c.how, 11, color));
        r.addView(t, weight1());
        if (!DgafManager.GRANTED.equals(c.status) && !DgafManager.OPTIONAL.equals(c.status)) {
            Button open = outlinedButton(this, "OPEN", NeauxTheme.SECONDARY);
            open.setOnClickListener(v -> openCapability(c.id));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(this, 76), dp(this, 38));
            r.addView(open, lp);
        }
        return r;
    }

    private void openCapability(String id) {
        Intent i = null;
        Uri pkg = Uri.parse("package:" + getPackageName());
        switch (id) {
            case "accessibility":
                i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                break;
            case "notification_listener":
                i = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
                break;
            case "notifications":
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                break;
            case "overlay":
                i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg);
                break;
            case "install":
                i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, pkg);
                break;
            case "exact_alarm":
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg);
                break;
            case "battery":
                i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg);
                break;
            case "storage":
                i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkg);
                break;
            case "adb":
            case "usb":
                i = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                break;
            case "camera":
                requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 1);
                return;
            case "mic":
                requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 1);
                return;
            case "location":
                requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION}, 1);
                return;
            case "contacts":
                requestPermissions(new String[]{android.Manifest.permission.READ_CONTACTS}, 1);
                return;
            case "calendar":
                requestPermissions(new String[]{android.Manifest.permission.READ_CALENDAR}, 1);
                return;
            case "sms":
                requestPermissions(new String[]{android.Manifest.permission.READ_SMS}, 1);
                return;
            default:
                break;
        }
        if (i != null) {
            try {
                startActivity(i);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, "This Android build has no screen for that setting.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void editScope() {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, "TASK SCOPE", 16, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "Auto-approval only works inside a non-empty domain list.", 11, NeauxTheme.MUTED), gap(4));
        EditText objective = field("Objective", DgafManager.objective(this));
        EditText domains = field("Allowed domains (comma separated: files, screen, network, shell)", DgafManager.domains(this));
        EditText stop = field("Stop conditions", DgafManager.stopConditions(this));
        EditText budget = field("Budget in minutes (0 = no budget)", String.valueOf(DgafManager.budgetMinutes(this)));
        budget.setInputType(InputType.TYPE_CLASS_NUMBER);
        c.addView(objective, gap(10));
        c.addView(domains, gap(8));
        c.addView(stop, gap(8));
        c.addView(budget, gap(8));
        Dialog d = dialog(c);
        Button save = button(this, "SAVE SCOPE", true);
        save.setOnClickListener(v -> {
            int b = 0;
            try {
                b = Integer.parseInt(budget.getText().toString().trim());
            } catch (Exception ignored) {
            }
            DgafManager.setScope(this, objective.getText().toString(), domains.getText().toString(),
                    stop.getText().toString(), b);
            d.dismiss();
            render();
        });
        c.addView(save, gap(12));
        d.show();
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextColor(NeauxTheme.TEXT);
        e.setHintTextColor(NeauxTheme.MUTED);
        e.setTextSize(13);
        e.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        e.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        return e;
    }

    private void warningOne() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 18), dp(this, 18), dp(this, 18), dp(this, 18));
        c.addView(NeauxTheme.label(this, "DGAF MODE IS EXPERIMENTAL", 17, NeauxTheme.DANGER));
        c.addView(NeauxTheme.mono(this,
                "DGAF is unsafe at best. The agent may take destructive actions. You are totally responsible for damage "
                        + "to the device, data loss, financial loss, messages sent, or any other carnage caused by DGAF mode.",
                13, NeauxTheme.TEXT2), gap(10));
        Dialog d = dialog(c);
        LinearLayout btns = row(this);
        Button cancel = outlinedButton(this, "CANCEL", NeauxTheme.MUTED);
        cancel.setOnClickListener(v -> d.dismiss());
        btns.addView(cancel, new LinearLayout.LayoutParams(0, dp(this, 48), 1));
        Button next = button(this, "I UNDERSTAND — CONTINUE", true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 48), 1);
        lp.setMarginStart(dp(this, 8));
        next.setOnClickListener(v -> {
            d.dismiss();
            warningTwo();
        });
        btns.addView(next, lp);
        c.addView(btns, gap(16));
        d.show();
    }

    private void warningTwo() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 18), dp(this, 18), dp(this, 18), dp(this, 18));
        TextView warn = NeauxTheme.label(this, "WARNING ⚠", 24, NeauxTheme.DANGER);
        AlphaAnimation flash = new AlphaAnimation(0.25f, 1f);
        flash.setDuration(550);
        flash.setRepeatMode(AlphaAnimation.REVERSE);
        flash.setRepeatCount(AlphaAnimation.INFINITE);
        warn.startAnimation(flash);
        c.addView(warn);
        c.addView(NeauxTheme.mono(this,
                "You are about to remove in-app approval gates for on-task actions. Android still controls special access. "
                        + "You accept full responsibility for all damage, loss or carnage caused by DGAF mode.",
                13, NeauxTheme.TEXT2), gap(10));
        CheckBox accept = new CheckBox(this);
        accept.setText("I accept full responsibility for all damage, loss, or carnage caused by DGAF mode.");
        accept.setTextColor(NeauxTheme.TEXT);
        accept.setTextSize(12);
        c.addView(accept, gap(8));
        TextView count = NeauxTheme.mono(this, "Enable is locked for 45 seconds.", 12, NeauxTheme.WARN);
        c.addView(count, gap(6));
        Dialog d = dialog(c);
        Button enable = button(this, "ENABLE DGAF", true);
        enable.setEnabled(false);
        enable.setAlpha(0.4f);
        c.addView(enable, gap(10));
        Button cancel = outlinedButton(this, "CANCEL", NeauxTheme.MUTED);
        cancel.setOnClickListener(v -> d.dismiss());
        c.addView(cancel, gap(6));

        final int[] left = {45};
        final Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            left[0]--;
            if (left[0] <= 0) {
                count.setText("Timer elapsed. Check the box to enable.");
                count.setTextColor(NeauxTheme.PRIMARY);
                enable.setEnabled(accept.isChecked());
                enable.setAlpha(accept.isChecked() ? 1f : 0.4f);
                return;
            }
            count.setText("Enable is locked for " + left[0] + " seconds.");
            handler.postDelayed(tick[0], 1000);
        };
        handler.postDelayed(tick[0], 1000);
        accept.setOnCheckedChangeListener((b, checked) -> {
            boolean ready = left[0] <= 0 && checked;
            enable.setEnabled(ready);
            enable.setAlpha(ready ? 1f : 0.4f);
        });
        enable.setOnClickListener(v -> {
            DgafManager.enable(this, true);
            handler.removeCallbacks(tick[0]);
            d.dismiss();
            render();
        });
        d.setOnDismissListener(x -> handler.removeCallbacks(tick[0]));
        d.show();
    }

    private void showAudit() {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 14), dp(this, 14), dp(this, 14), dp(this, 14));
        c.addView(NeauxTheme.label(this, "DGAF AUDIT LOG", 16, NeauxTheme.PRIMARY));
        Object[] v = DgafManager.verify(this);
        c.addView(NeauxTheme.mono(this, (v[1] == Boolean.TRUE ? "✔ chain intact · " : "✖ chain broken · ") + v[0] + " entries",
                12, v[1] == Boolean.TRUE ? NeauxTheme.PRIMARY : NeauxTheme.DANGER), gap(6));
        String text = DgafManager.auditText(this);
        if (text.length() > 60000) text = text.substring(text.length() - 60000);
        TextView t = NeauxTheme.mono(this, text.isEmpty() ? "No entries yet." : text, 10, NeauxTheme.TEXT2);
        t.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(t);
        c.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 360)));
        Dialog d = dialog(c);
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.SECONDARY);
        close.setOnClickListener(x -> d.dismiss());
        c.addView(close, gap(8));
        d.show();
    }

    private void exportAudit() {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Neaux DGAF audit");
        send.putExtra(Intent.EXTRA_TEXT, DgafManager.auditText(this));
        try {
            startActivity(Intent.createChooser(send, "Export DGAF audit"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app can share the audit.", Toast.LENGTH_SHORT).show();
        }
    }

    private Dialog dialog(View content) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout wrap = column(this);
        wrap.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        wrap.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, true));
        wrap.addView(content);
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.75f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private TextView section(String s) {
        return NeauxTheme.label(this, "▚ " + s, 12, NeauxTheme.SECONDARY);
    }

    private String empty(String s) {
        return s == null || s.trim().isEmpty() ? "(not set)" : s;
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
