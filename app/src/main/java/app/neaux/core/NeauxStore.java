package app.neaux.core;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** File, JSON and log plumbing shared by the Neaux modules. Everything lives under files/neaux/. */
public final class NeauxStore {
    private static final long LOG_LIMIT = 512 * 1024;

    private NeauxStore() {
    }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "neaux");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File file(Context c, String... parts) {
        File f = dir(c);
        for (String p : parts) f = new File(f, p);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        return f;
    }

    public static String read(File f) {
        if (f == null || !f.isFile()) return "";
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    public static void write(File f, String text) throws IOException {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    public static JSONObject readObject(File f) {
        try {
            String s = read(f).trim();
            return s.isEmpty() ? new JSONObject() : new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static JSONArray readArray(File f) {
        try {
            String s = read(f).trim();
            return s.isEmpty() ? new JSONArray() : new JSONArray(s);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public static void writeJson(File f, Object value) throws IOException {
        write(f, value.toString());
    }

    public static String sha256(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IOException("sha256 failed", e);
        }
    }

    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest(text.getBytes(StandardCharsets.UTF_8))) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String slug(String s) {
        String out = s == null ? "" : s.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        return out.length() > 64 ? out.substring(0, 64) : out;
    }

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.ROOT).format(new Date());
    }

    public static String stamp() {
        return new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
    }

    /** Append one line to the shared console log. */
    public static synchronized void log(Context c, String level, String source, String message) {
        File f = file(c, "console.log");
        String line = "[" + stamp() + "] " + level.toUpperCase(Locale.ROOT) + " " + source + ": "
                + (message == null ? "" : message.replace("\n", " ")) + "\n";
        try {
            if (f.isFile() && f.length() > LOG_LIMIT) {
                String old = read(f);
                write(f, old.substring(old.length() / 2));
            }
            try (OutputStream out = new FileOutputStream(f, true)) {
                out.write(line.getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
        }
    }

    public static List<String> tailLog(Context c, int max) {
        String[] lines = read(file(c, "console.log")).split("\n");
        List<String> out = new ArrayList<>();
        int from = Math.max(0, lines.length - max);
        for (int i = from; i < lines.length; i++) if (!lines[i].isEmpty()) out.add(lines[i]);
        return out;
    }

    public static void clearLog(Context c) {
        try {
            write(file(c, "console.log"), "");
        } catch (IOException ignored) {
        }
    }

    /** Copy a stream to a file, returning the number of bytes written. */
    public static long copy(InputStream in, File out) throws IOException {
        File parent = out.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        long total = 0;
        try (OutputStream o = new FileOutputStream(out)) {
            byte[] buf = new byte[128 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                o.write(buf, 0, n);
                total += n;
            }
        }
        return total;
    }
}
