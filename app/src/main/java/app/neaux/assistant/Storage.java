package app.neaux.assistant;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Where Neaux keeps models and the llama.cpp engine. Models go in a folder the user can reach (shared
 * {@code Neaux/models} when all-files access is granted, otherwise the app's external files folder on the
 * phone or SD card). The engine stays in internal storage: Android won't execute a downloaded binary from
 * removable storage.
 */
final class Storage {
    private static final String PREF = "neaux_storage";
    private static final String MODELS = "models_dir";

    private Storage() {
    }

    static File engineDir(Context c) {
        return new File(c.getFilesDir(), "onphone/engine");
    }

    static File engineTmp(Context c) {
        return new File(c.getFilesDir(), "onphone/tmp");
    }

    /** The engine layout used by 0.1/0.2: kept readable so an existing download isn't thrown away. */
    static File legacyEngineDir(Context c) {
        return new File(Linux.root(c), "root/.buddy/onphone/engine");
    }

    static File legacyModelsDir(Context c) {
        return new File(Linux.root(c), "root/.buddy/onphone/models");
    }

    /** The folder new models are downloaded into. */
    static File modelsDir(Context c) {
        String saved = prefs(c).getString(MODELS, null);
        if (saved != null) {
            File f = new File(saved);
            if (usable(f)) {
                // A later all-files grant should move new models into the user-visible shared folder.
                File pub = publicModelsDir(c);
                if (pub != null && saved.contains("/Android/data/")) {
                    prefs(c).edit().putString(MODELS, pub.getAbsolutePath()).apply();
                    return pub;
                }
                return f;
            }
        }
        File best = bestRoot(c);
        prefs(c).edit().putString(MODELS, best.getAbsolutePath()).apply();
        return best;
    }

    /** A user-visible path (shared storage) when Android allows it; otherwise app-specific external storage. */
    static File publicModelsDir(Context c) {
        if (Build.VERSION.SDK_INT < 30 || !Environment.isExternalStorageManager()) return null;
        File f = new File(Environment.getExternalStorageDirectory(), "Neaux/models");
        return usable(f) ? f : null;
    }

    static List<File> modelRoots(Context c) {
        Set<String> seen = new LinkedHashSet<>();
        List<File> out = new ArrayList<>();
        add(out, seen, modelsDir(c));
        for (File f : externalRoots(c)) add(out, seen, f);
        File pub = publicModelsDir(c);
        if (pub != null) add(out, seen, pub);
        add(out, seen, new File(c.getFilesDir(), "models"));
        add(out, seen, legacyModelsDir(c));
        return out;
    }

    /** All writable places a model could live, for the "switch storage" action. */
    static List<File> writableRoots(Context c) {
        Set<String> seen = new LinkedHashSet<>();
        List<File> out = new ArrayList<>();
        File pub = publicModelsDir(c);
        if (pub != null) add(out, seen, pub);
        for (File f : removablePublicRoots(c)) add(out, seen, f);
        for (File f : externalRoots(c)) add(out, seen, f);
        add(out, seen, new File(c.getFilesDir(), "models"));
        return out;
    }

    /** Moves the download target to the next writable volume (shared storage, SD card, internal). */
    static File cycleModelsDir(Context c) {
        List<File> roots = writableRoots(c);
        File current = modelsDir(c);
        int at = 0;
        for (int i = 0; i < roots.size(); i++) if (roots.get(i).getAbsolutePath().equals(current.getAbsolutePath())) at = i;
        File next = roots.get((at + 1) % roots.size());
        prefs(c).edit().putString(MODELS, next.getAbsolutePath()).apply();
        return next;
    }

    static File findModel(Context c, String file) {
        for (File root : modelRoots(c)) {
            File f = new File(root, file);
            if (f.isFile()) return f;
        }
        return null;
    }

    static File findPart(Context c, String file) {
        for (File root : modelRoots(c)) {
            File f = new File(root, file + ".part");
            if (f.isFile()) return f;
        }
        return null;
    }

    static File modelFile(Context c, String file) {
        return new File(modelsDir(c), file);
    }

    static long freeBytes(Context c) {
        return freeBytes(c.getFilesDir());
    }

    static long freeBytesForModels(Context c) {
        return freeBytes(modelsDir(c));
    }

    static long freeBytes(File path) {
        File f = path;
        while (f != null && !f.exists()) f = f.getParentFile();
        if (f == null) return 0;
        try {
            return new StatFs(f.getAbsolutePath()).getAvailableBytes();
        } catch (Exception e) {
            return f.getUsableSpace();
        }
    }

    static long totalBytes(File path) {
        File f = path;
        while (f != null && !f.exists()) f = f.getParentFile();
        if (f == null) return 0;
        try {
            return new StatFs(f.getAbsolutePath()).getTotalBytes();
        } catch (Exception e) {
            return 0;
        }
    }

    static String label(File dir) {
        if (dir == null) return "UNKNOWN";
        String p = dir.getAbsolutePath();
        if (p.contains("/Android/data/")) return "APP EXTERNAL";
        if (p.startsWith("/storage/emulated/0/")) return "SHARED INTERNAL";
        int i = p.indexOf("/storage/");
        if (i >= 0) {
            String rest = p.substring(i + 9);
            int slash = rest.indexOf('/');
            return "EXTERNAL " + (slash > 0 ? rest.substring(0, slash) : rest);
        }
        return "APP STORAGE";
    }

    private static File bestRoot(Context c) {
        List<File> roots = writableRoots(c);
        File best = roots.isEmpty() ? new File(c.getFilesDir(), "models") : roots.get(0);
        long bestFree = -1;
        for (File f : roots) {
            long free = freeBytes(f);
            if (free > bestFree) {
                best = f;
                bestFree = free;
            }
        }
        usable(best);
        return best;
    }

    /** Raw removable volumes, visible when all-files access is granted (e.g. an SD card). */
    private static List<File> removablePublicRoots(Context c) {
        List<File> out = new ArrayList<>();
        if (Build.VERSION.SDK_INT < 30 || !Environment.isExternalStorageManager()) return out;
        StorageManager sm = c.getSystemService(StorageManager.class);
        if (sm == null) return out;
        for (StorageVolume sv : sm.getStorageVolumes()) {
            if (!sv.isRemovable() || !Environment.MEDIA_MOUNTED.equals(sv.getState())) continue;
            File raw = sv.getDirectory();
            if (raw == null) continue;
            File f = new File(raw, "Neaux/models");
            if (usable(f)) out.add(f);
        }
        return out;
    }

    private static List<File> externalRoots(Context c) {
        List<File> out = new ArrayList<>();
        File[] dirs = c.getExternalFilesDirs("models");
        if (dirs == null) return out;
        for (File f : dirs) {
            if (f != null && usable(f)) out.add(f);
        }
        return out;
    }

    private static boolean usable(File f) {
        if (f == null) return false;
        if (!f.isDirectory() && !f.mkdirs()) return false;
        new File(f, ".incoming").mkdirs();
        return f.canWrite();
    }

    private static void add(List<File> out, Set<String> seen, File f) {
        if (f == null) return;
        String key = f.getAbsolutePath();
        if (seen.add(key)) out.add(f);
    }

    private static android.content.SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }
}
