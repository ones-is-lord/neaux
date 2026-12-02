package app.neaux.dgaf;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;

import app.neaux.core.NeauxStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * DGAF ("Don't Gate Agent Functions") state, task scope, capability readiness and the tamper-evident audit chain.
 * Android never lets an app grant itself special access: this records what the user has pre-granted through the
 * readiness wizard and enforces the in-app auto-approval rules.
 */
public final class DgafManager {
    private static final String PREFS = "neaux";
    private static final String ENABLED = "dgaf_enabled";
    private static final String PAUSED = "dgaf_paused";
    private static final String ENABLED_AT = "dgaf_enabled_at";
    private static final String SCOPE_OBJECTIVE = "dgaf_scope_objective";
    private static final String SCOPE_DOMAINS = "dgaf_scope_domains";
    private static final String SCOPE_STOP = "dgaf_scope_stop";
    private static final String SCOPE_BUDGET = "dgaf_scope_budget";

    public static final String GRANTED = "Granted";
    public static final String NOT_GRANTED = "Not granted";
    public static final String UNAVAILABLE = "Unavailable";
    public static final String ADVANCED = "Requires advanced setup";
    public static final String OPTIONAL = "Optional";

    private DgafManager() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context c) {
        return sp(c).getBoolean(ENABLED, false);
    }

    public static boolean isPaused(Context c) {
        return sp(c).getBoolean(PAUSED, false);
    }

    /** DGAF is on and not paused: in-app approvals may be auto-approved for on-task actions. */
    public static boolean isActive(Context c) {
        return isEnabled(c) && !isPaused(c);
    }

    public static long enabledAt(Context c) {
        return sp(c).getLong(ENABLED_AT, 0);
    }

    public static void enable(Context c, boolean acceptedResponsibility) {
        if (!acceptedResponsibility) throw new IllegalStateException("DGAF needs explicit consent");
        sp(c).edit().putBoolean(ENABLED, true).putBoolean(PAUSED, false)
                .putLong(ENABLED_AT, System.currentTimeMillis()).apply();
        NeauxStore.log(c, "warn", "dgaf", "DGAF enabled");
        audit(c, "enabled", "user accepted the two warnings");
    }

    public static void pause(Context c) {
        if (!isEnabled(c)) return;
        sp(c).edit().putBoolean(PAUSED, true).apply();
        NeauxStore.log(c, "warn", "dgaf", "DGAF paused");
        audit(c, "paused", "kill-switch pause");
    }

    public static void resume(Context c) {
        if (!isEnabled(c)) return;
        sp(c).edit().putBoolean(PAUSED, false).apply();
        NeauxStore.log(c, "warn", "dgaf", "DGAF resumed");
        audit(c, "resumed", "user resumed DGAF");
    }

    /** The kill switch: DGAF off, audit still kept. */
    public static void kill(Context c, String reason) {
        sp(c).edit().putBoolean(ENABLED, false).putBoolean(PAUSED, false).apply();
        NeauxStore.log(c, "warn", "dgaf", "DGAF killed: " + reason);
        audit(c, "killed", reason == null ? "" : reason);
    }

    // ------------------------------------------------------------------ task scope

    public static void setScope(Context c, String objective, String domains, String stop, int budgetMinutes) {
        sp(c).edit().putString(SCOPE_OBJECTIVE, objective == null ? "" : objective)
                .putString(SCOPE_DOMAINS, domains == null ? "" : domains)
                .putString(SCOPE_STOP, stop == null ? "" : stop)
                .putInt(SCOPE_BUDGET, budgetMinutes).apply();
        audit(c, "scope", objective + " | domains=" + domains + " | budget=" + budgetMinutes + "m");
    }

    public static String objective(Context c) {
        return sp(c).getString(SCOPE_OBJECTIVE, "");
    }

    public static String domains(Context c) {
        return sp(c).getString(SCOPE_DOMAINS, "");
    }

    public static String stopConditions(Context c) {
        return sp(c).getString(SCOPE_STOP, "");
    }

    public static int budgetMinutes(Context c) {
        return sp(c).getInt(SCOPE_BUDGET, 0);
    }

    /** Auto-approval is limited to an active task with a non-empty allow-list. */
    public static boolean onTask(Context c, String domain) {
        if (!isActive(c) || objective(c).isEmpty()) return false;
        String d = domains(c).trim();
        if (d.isEmpty()) return false;
        for (String part : d.split("[,\\s]+")) {
            if (part.equalsIgnoreCase(domain)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ capabilities

    public static final class Capability {
        public final String id, label, status, how;

        Capability(String id, String label, String status, String how) {
            this.id = id;
            this.label = label;
            this.status = status;
            this.how = how;
        }
    }

    public static List<Capability> capabilities(Context c) {
        List<Capability> out = new ArrayList<>();
        out.add(new Capability("accessibility", "Accessibility (read screen, tap, type)",
                accessibility(c) ? GRANTED : NOT_GRANTED, "Settings intent"));
        out.add(new Capability("notifications", "Post notifications",
                notifications(c) ? GRANTED : NOT_GRANTED, "Runtime"));
        out.add(new Capability("notification_listener", "Notification listener",
                notificationListener(c) ? GRANTED : NOT_GRANTED, "Settings intent"));
        out.add(new Capability("overlay", "Draw over other apps / bubble",
                Settings.canDrawOverlays(c) ? GRANTED : NOT_GRANTED, "Settings intent"));
        out.add(new Capability("install", "Install packages",
                Build.VERSION.SDK_INT >= 26 && c.getPackageManager().canRequestPackageInstalls() ? GRANTED : NOT_GRANTED,
                "Special access"));
        out.add(new Capability("exact_alarm", "Exact alarms",
                exactAlarm(c) ? GRANTED : NOT_GRANTED, "Special access"));
        out.add(new Capability("battery", "Battery unrestricted",
                battery(c) ? GRANTED : NOT_GRANTED, "Settings intent"));
        out.add(new Capability("camera", "Camera", runtime(c, Manifest.permission.CAMERA), "Runtime"));
        out.add(new Capability("mic", "Microphone", runtime(c, Manifest.permission.RECORD_AUDIO), "Runtime"));
        out.add(new Capability("location", "Location", runtime(c, Manifest.permission.ACCESS_FINE_LOCATION), "Runtime"));
        out.add(new Capability("contacts", "Contacts", runtime(c, Manifest.permission.READ_CONTACTS), "Runtime"));
        out.add(new Capability("calendar", "Calendar", runtime(c, Manifest.permission.READ_CALENDAR), "Runtime"));
        out.add(new Capability("sms", "SMS", runtime(c, Manifest.permission.READ_SMS), "Runtime"));
        out.add(new Capability("storage", "Manage all files", manageStorage(c) ? GRANTED : NOT_GRANTED, "Special access"));
        out.add(new Capability("adb", "Wireless debugging / adb / Shizuku", ADVANCED, "User-assisted setup"));
        out.add(new Capability("usb", "USB / serial devices", OPTIONAL, "Device attached"));
        return out;
    }

    private static boolean accessibility(Context c) {
        String want = c.getPackageName() + "/" + c.getPackageName() + ".NeauxService";
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && on.contains(want);
    }

    private static boolean notifications(Context c) {
        android.app.NotificationManager nm = c.getSystemService(android.app.NotificationManager.class);
        return nm != null && nm.areNotificationsEnabled();
    }

    private static boolean notificationListener(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(c.getPackageName());
    }

    private static boolean exactAlarm(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    private static boolean battery(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    private static boolean manageStorage(Context c) {
        if (Build.VERSION.SDK_INT < 30) return true;
        return Environment.isExternalStorageManager();
    }

    private static String runtime(Context c, String permission) {
        return c.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ? GRANTED : NOT_GRANTED;
    }

    // ------------------------------------------------------------------ audit chain

    public static synchronized void audit(Context c, String event, String detail) {
        try {
            File f = NeauxStore.file(c, "dgaf", "audit.jsonl");
            long seq = 1;
            String prev = "";
            String existing = NeauxStore.read(f);
            String[] lines = existing.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                if (lines[i].trim().isEmpty()) continue;
                JSONObject last = new JSONObject(lines[i]);
                seq = last.optLong("seq", 0) + 1;
                prev = last.optString("hash", "");
                break;
            }
            JSONObject o = new JSONObject();
            o.put("seq", seq);
            o.put("ts", NeauxStore.now());
            o.put("event", event == null ? "" : event);
            o.put("detail", detail == null ? "" : detail);
            o.put("prev", prev);
            o.put("scope", NeauxStore.sha256(objective(c) + "|" + domains(c)));
            o.put("hash", NeauxStore.sha256(canonical(o)));
            try (OutputStream out = new FileOutputStream(f, true)) {
                out.write((o.toString() + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            NeauxStore.log(c, "error", "dgaf", "audit write failed: " + e.getMessage());
        }
    }

    private static String canonical(JSONObject o) {
        return o.optLong("seq") + "|" + o.optString("ts") + "|" + o.optString("event") + "|"
                + o.optString("detail") + "|" + o.optString("prev") + "|" + o.optString("scope");
    }

    public static String auditText(Context c) {
        return NeauxStore.read(NeauxStore.file(c, "dgaf", "audit.jsonl"));
    }

    /** Verify the hash chain; returns {entries, ok, message}. */
    public static Object[] verify(Context c) {
        String[] lines = auditText(c).split("\n");
        int count = 0;
        String prev = "";
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            try {
                JSONObject o = new JSONObject(line);
                String want = NeauxStore.sha256(canonical(o));
                if (!want.equals(o.optString("hash"))) {
                    return new Object[]{count, false, "hash mismatch at entry " + (count + 1)};
                }
                if (!prev.equals(o.optString("prev"))) {
                    return new Object[]{count, false, "broken chain at entry " + (count + 1)};
                }
                prev = o.optString("hash");
                count++;
            } catch (Exception e) {
                return new Object[]{count, false, "unreadable entry " + (count + 1)};
            }
        }
        return new Object[]{count, true, count == 0 ? "no entries yet" : "chain intact"};
    }

    public static JSONArray auditJson(Context c) {
        JSONArray out = new JSONArray();
        for (String line : auditText(c).split("\n")) {
            if (line.trim().isEmpty()) continue;
            try {
                out.put(new JSONObject(line));
            } catch (Exception ignored) {
            }
        }
        return out;
    }
}
