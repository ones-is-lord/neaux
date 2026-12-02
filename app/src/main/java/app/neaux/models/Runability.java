package app.neaux.models;

import android.app.ActivityManager;
import android.content.Context;
import android.os.StatFs;

import org.json.JSONObject;

import java.io.File;
import java.util.Locale;

/** Estimates whether this device can run a GGUF model from RAM, storage and file size. */
public final class Runability {
    public static final String WELL = "Runs well";
    public static final String TIGHT = "Tight";
    public static final String MAYBE = "Maybe";
    public static final String NO = "Won't run";

    public final String verdict;
    public final String reason;
    public final int recommendedCtx;

    private Runability(String verdict, String reason, int recommendedCtx) {
        this.verdict = verdict;
        this.reason = reason;
        this.recommendedCtx = recommendedCtx;
    }

    public static Runability estimate(Context c, long sizeBytes, JSONObject metadata) {
        ActivityManager am = c.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        long total = 0, avail = 0;
        if (am != null) {
            am.getMemoryInfo(mi);
            total = mi.totalMem;
            avail = mi.availMem;
        }
        long free = 0;
        try {
            StatFs sf = new StatFs(c.getFilesDir().getAbsolutePath());
            free = sf.getAvailableBytes();
        } catch (Exception ignored) {
        }
        long ctx = metadata == null ? 0 : metadata.optLong("context_length", 0);
        if (ctx <= 0 && metadata != null) {
            String arch = metadata.optString("general.architecture", "");
            ctx = metadata.optLong(arch + ".context_length", 0);
        }
        long kv = Math.max(256L << 20, sizeBytes / 8);
        long required = sizeBytes + kv;
        int rec = ctx <= 0 ? 4096 : (int) Math.min(ctx, 8192);
        if (avail < 3L << 30) rec = Math.min(rec, 2048);
        else if (avail < 5L << 30) rec = Math.min(rec, 4096);

        String reason = "model " + GgufMetadata.formatBytes(sizeBytes)
                + ", needs about " + GgufMetadata.formatBytes(required)
                + "; RAM available " + GgufMetadata.formatBytes(avail)
                + " of " + GgufMetadata.formatBytes(total)
                + ", storage free " + GgufMetadata.formatBytes(free);
        if (free > 0 && free < sizeBytes + (256L << 20)) {
            return new Runability(NO, reason + "; not enough free storage", rec);
        }
        if (avail >= required + (required / 2) && (free == 0 || free >= sizeBytes * 12 / 10)) {
            return new Runability(WELL, reason, rec);
        }
        if (avail >= required && (free == 0 || free >= sizeBytes)) {
            return new Runability(TIGHT, reason + "; close other apps first", rec);
        }
        if (total >= required) {
            return new Runability(MAYBE, reason + "; may work with a smaller context", rec);
        }
        return new Runability(NO, reason + "; the model is larger than this device's RAM", rec);
    }

    public String line() {
        return verdict + " · " + reason;
    }

    public static String percent(long part, long whole) {
        if (whole <= 0) return "0%";
        return String.format(Locale.ROOT, "%d%%", Math.round(part * 100.0 / whole));
    }
}
