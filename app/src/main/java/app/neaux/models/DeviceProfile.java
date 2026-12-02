package app.neaux.models;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.StatFs;

import java.io.File;
import java.util.Locale;

/** What this Android device can realistically run for a local GGUF model. */
public final class DeviceProfile {
    public final long totalRam, availableRam, freeStorage;
    public final int cores;
    public final String chipset, cpu, abi;
    public final boolean snapdragon, npuLikely;
    /** The largest model file Neaux recommends keeping room for. */
    public final long budgetBytes;

    private DeviceProfile(Context c) {
        ActivityManager am = c.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        long total = 0, avail = 0;
        if (am != null) {
            am.getMemoryInfo(mi);
            total = mi.totalMem;
            avail = mi.availMem;
        }
        totalRam = total;
        availableRam = avail;
        cores = Runtime.getRuntime().availableProcessors();
        abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        String soc = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MANUFACTURER : "";
        String model = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : "";
        chipset = (soc == null || soc.isEmpty() ? Build.MANUFACTURER : soc) + " " + (model == null ? "" : model);
        cpu = Build.HARDWARE + " · " + abi;
        snapdragon = "QTI".equalsIgnoreCase(soc) || "Qualcomm".equalsIgnoreCase(soc)
                || Build.HARDWARE.toLowerCase(Locale.ROOT).startsWith("qcom");
        npuLikely = snapdragon && Build.VERSION.SDK_INT >= 31;
        long free = 0;
        java.io.File[] dirs = c.getExternalFilesDirs("models");
        for (java.io.File d : dirs == null ? new java.io.File[0] : dirs) {
            if (d == null) continue;
            try {
                free = Math.max(free, new StatFs(d.getAbsolutePath()).getAvailableBytes());
            } catch (Exception ignored) {
            }
        }
        if (free == 0) {
            try {
                free = new StatFs(c.getFilesDir().getAbsolutePath()).getAvailableBytes();
            } catch (Exception ignored) {
            }
        }
        freeStorage = free;
        long byRam = total > 0 ? total * 45 / 100 : 0;
        long byAvail = avail > 0 ? Math.max(avail, total / 3) * 85 / 100 : 0;
        long byDisk = free > 0 ? free * 60 / 100 : Long.MAX_VALUE;
        long b = Math.min(byRam == 0 ? Long.MAX_VALUE : byRam, byAvail == 0 ? Long.MAX_VALUE : byAvail);
        b = Math.min(b, byDisk);
        budgetBytes = b == Long.MAX_VALUE ? 0 : b;
    }

    public static DeviceProfile of(Context c) {
        return new DeviceProfile(c);
    }

    public String accelerator() {
        if (npuLikely) return "SNAPDRAGON NPU + GPU";
        if (snapdragon) return "ADRENO GPU / CPU";
        return "CPU";
    }

    /** A short recommendation for the model library. */
    public String recommendation() {
        if (budgetBytes <= 0) return "Run a small Q4 model under 2 GB";
        if (budgetBytes < 2L << 30) return "2B–4B Q4 models";
        if (budgetBytes < 4L << 30) return "4B–8B Q4 models";
        if (budgetBytes < 8L << 30) return "8B–14B Q4 models";
        return "14B+ Q4 models";
    }

    /** Well: room to spare; Tight: it fits but leaves little headroom; No: too large. */
    public String fit(long fileBytes) {
        if (fileBytes <= 0) return "Unknown";
        long need = fileBytes + fileBytes / 4 + (512L << 20);
        if (need <= budgetBytes) return "Runs well";
        if (fileBytes <= budgetBytes) return "Tight";
        return "Won't fit";
    }

    public String line() {
        return "RAM " + bytes(totalRam) + " · free " + bytes(availableRam)
                + " · storage " + bytes(freeStorage) + " · " + cores + " cores";
    }

    public static String bytes(long b) {
        if (b <= 0) return "?";
        if (b >= 1L << 30) return String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30));
        if (b >= 1L << 20) return String.format(Locale.ROOT, "%.0f MB", b / (double) (1L << 20));
        return String.format(Locale.ROOT, "%.0f KB", b / 1024.0);
    }

    public File modelDir(Context c) {
        return new File(c.getFilesDir(), "models");
    }
}
