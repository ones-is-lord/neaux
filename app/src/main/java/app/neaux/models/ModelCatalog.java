package app.neaux.models;

import android.content.Context;
import android.net.Uri;
import android.os.StatFs;

import app.neaux.core.NeauxStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Imports GGUF files into files/neaux/models and keeps their metadata, hashes and runability estimates. */
public final class ModelCatalog {
    private static final long MAX_BYTES = 16L << 30;

    private ModelCatalog() {
    }

    public static File dir(Context c) {
        return NeauxStore.file(c, "models");
    }

    private static File index(Context c) {
        return NeauxStore.file(c, "models", "index.json");
    }

    public static synchronized List<ModelRecord> all(Context c) {
        List<ModelRecord> out = new ArrayList<>();
        JSONArray a = NeauxStore.readArray(index(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(ModelRecord.from(o));
        }
        return out;
    }

    public static ModelRecord find(Context c, String id) {
        for (ModelRecord r : all(c)) if (r.id.equals(id)) return r;
        return null;
    }

    private static synchronized void save(Context c, List<ModelRecord> all) {
        JSONArray a = new JSONArray();
        for (ModelRecord r : all) a.put(r.json());
        try {
            NeauxStore.writeJson(index(c), a);
        } catch (IOException ignored) {
        }
    }

    public static ModelRecord importUri(Context c, Uri uri, String source) throws Exception {
        String fileName = displayName(c, uri);
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".gguf")) throw new IllegalArgumentException("Pick a .gguf file");
        long free = 0;
        try {
            StatFs sf = new StatFs(c.getFilesDir().getAbsolutePath());
            free = sf.getAvailableBytes();
        } catch (Exception ignored) {
        }
        File tmp = new File(dir(c), ".import.part");
        long total = 0;
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("cannot open file");
            try (OutputStream raw = new FileOutputStream(tmp);
                 DigestOutputStream out = new DigestOutputStream(raw, md)) {
                byte[] buf = new byte[256 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_BYTES) throw new IllegalArgumentException("Model is larger than 16 GB");
                    if (free > 0 && total > free - (256L << 20)) throw new IOException("Not enough free storage");
                    out.write(buf, 0, n);
                }
            }
        } catch (Exception e) {
            tmp.delete();
            throw e;
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest()) hex.append(String.format(Locale.ROOT, "%02x", b));

        GgufMetadata meta = GgufMetadata.read(tmp);
        if (!meta.error.isEmpty()) {
            tmp.delete();
            throw new IllegalArgumentException("Not a valid GGUF file: " + meta.error);
        }
        String name = meta.string("general.name");
        if (name.trim().isEmpty()) name = fileName.replaceAll("(?i)\\.gguf$", "");
        String id = uniqueId(c, NeauxStore.slug(name));
        File target = new File(dir(c), id + ".gguf");
        if (!tmp.renameTo(target)) {
            try (FileInputStream in = new FileInputStream(tmp)) {
                NeauxStore.copy(in, target);
            }
            tmp.delete();
        }

        ModelRecord r = new ModelRecord();
        r.id = id;
        r.name = name;
        r.fileName = fileName;
        r.path = target.getAbsolutePath();
        r.sizeBytes = total;
        r.sha256 = hex.toString();
        r.importedAt = NeauxStore.now();
        r.source = source == null ? "local file" : source;
        r.metadata = meta.values.toString();
        r.split = splitLabel(fileName);
        Runability run = Runability.estimate(c, total, meta.values);
        r.runability = run.verdict;
        r.runReason = run.reason;
        r.recommendedCtx = run.recommendedCtx;
        List<ModelRecord> list = all(c);
        list.add(r);
        save(c, list);
        NeauxStore.log(c, "info", "models", "imported " + r.name + " (" + GgufMetadata.formatBytes(total) + ", " + r.runability + ")");
        return r;
    }

    private static String uniqueId(Context c, String base) {
        String id = base.isEmpty() ? "model" : base;
        String candidate = id;
        int n = 2;
        while (find(c, candidate) != null || new File(dir(c), candidate + ".gguf").exists()) {
            candidate = id + "-" + n++;
        }
        return candidate;
    }

    private static String splitLabel(String fileName) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?i)-(\\d{5})-of-(\\d{5})\\.gguf$").matcher(fileName);
        return m.find() ? m.group(1) + "/" + m.group(2) : "";
    }

    private static String displayName(Context c, Uri uri) {
        String name = uri.getLastPathSegment();
        try (android.database.Cursor cur = c.getContentResolver().query(uri, null, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int i = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = cur.getString(i);
            }
        } catch (Exception ignored) {
        }
        return name == null ? "model.gguf" : name;
    }

    public static synchronized void remove(Context c, ModelRecord r) {
        List<ModelRecord> list = all(c);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(r.id)) {
                list.remove(i);
                break;
            }
        }
        save(c, list);
        if (r.path != null) new File(r.path).delete();
        NeauxStore.log(c, "info", "models", "removed " + r.name);
    }

    /** Re-check a model's runability after the device's memory changed. */
    public static synchronized void refresh(Context c, ModelRecord r) {
        Runability run = Runability.estimate(c, r.sizeBytes, r.meta());
        r.runability = run.verdict;
        r.runReason = run.reason;
        r.recommendedCtx = run.recommendedCtx;
        List<ModelRecord> list = all(c);
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(r.id)) list.set(i, r);
        save(c, list);
    }
}
