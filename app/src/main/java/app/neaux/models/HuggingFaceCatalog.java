package app.neaux.models;

import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Live Hugging Face model cards and GGUF file lists, with device-fit recommendations. */
public final class HuggingFaceCatalog {
    private static final String API = "https://huggingface.co/api/models";
    private static volatile String token;

    public static final class Card {
        public String id = "", pipeline = "", createdAt = "", license = "";
        public long downloads, likes;
        public boolean gated;
        public final List<String> tags = new ArrayList<>();

        public String shortName() {
            int slash = id.lastIndexOf('/');
            return slash < 0 ? id : id.substring(slash + 1);
        }
    }

    public static final class File {
        public String repo = "", path = "", sha256 = "";
        public long size;

        public String name() {
            int slash = path.lastIndexOf('/');
            return slash < 0 ? path : path.substring(slash + 1);
        }

        public String url() {
            return "https://huggingface.co/" + repo + "/resolve/main/" + Uri.encode(path, "/");
        }

        public String quant() {
            String n = name().toUpperCase(Locale.ROOT);
            for (String q : new String[]{"Q4_K_M", "Q4_K_S", "Q4_0", "Q5_K_M", "Q5_0", "Q3_K_M", "Q6_K", "Q8_0", "F16", "BF16"})
                if (n.contains(q)) return q;
            return "GGUF";
        }
    }

    private HuggingFaceCatalog() {
    }

    /** A saved Hugging Face token: unlocks gated repos and raises the API's rate limit. */
    public static void setToken(String value) {
        token = value == null || value.trim().isEmpty() ? null : value.trim();
    }

    public static List<Card> search(String query, int limit) throws Exception {
        StringBuilder u = new StringBuilder(API)
                .append("?filter=gguf&pipeline_tag=text-generation&sort=downloads&direction=-1&limit=")
                .append(Math.max(1, Math.min(50, limit)));
        if (query != null && !query.trim().isEmpty()) {
            u.append("&search=").append(URLEncoder.encode(query.trim(), "UTF-8"));
        }
        JSONArray a = new JSONArray(get(u.toString()));
        List<Card> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Card c = new Card();
            c.id = o.optString("id", o.optString("modelId", ""));
            if (c.id.isEmpty()) continue;
            c.downloads = o.optLong("downloads", 0);
            c.likes = o.optLong("likes", 0);
            c.pipeline = o.optString("pipeline_tag", "");
            c.createdAt = o.optString("createdAt", "");
            c.gated = o.optBoolean("gated", false);
            JSONArray tags = o.optJSONArray("tags");
            if (tags != null) {
                for (int j = 0; j < tags.length(); j++) {
                    String t = tags.optString(j, "");
                    if (t.startsWith("license:")) c.license = t.substring(8);
                    c.tags.add(t);
                }
            }
            out.add(c);
        }
        return out;
    }

    /** The downloadable single-file GGUF weights in a repository, largest first. */
    public static List<File> files(String repo) throws Exception {
        String u = "https://huggingface.co/api/models/" + Uri.encode(repo, "/")
                + "/tree/main?recursive=true&expand=true";
        JSONArray a = new JSONArray(get(u));
        List<File> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null || !"file".equals(o.optString("type"))) continue;
            String path = o.optString("path", "");
            String lower = path.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".gguf") || lower.contains("mmproj")) continue;
            if (lower.matches(".*-\\d{5}-of-\\d{5}\\.gguf$")) continue; // split weights: not handled by the runner yet
            JSONObject lfs = o.optJSONObject("lfs");
            String sha = lfs == null ? "" : lfs.optString("oid", "");
            if (sha.isEmpty()) continue; // no checksum: don't offer an unverifiable download
            File f = new File();
            f.repo = repo;
            f.path = path;
            f.size = lfs.optLong("size", o.optLong("size", 0));
            f.sha256 = sha;
            if (f.size > 0) out.add(f);
        }
        Collections.sort(out, (x, y) -> Long.compare(y.size, x.size));
        return out;
    }

    /** The best file for this device: Q4_K_M first, then the largest file that fits. */
    public static File recommend(List<File> files, DeviceProfile device) {
        if (files == null || files.isEmpty()) return null;
        List<File> sorted = new ArrayList<>(files);
        sorted.sort(Comparator.comparingInt(f -> rank(f.quant())));
        File best = null;
        for (File f : sorted) {
            if ("Won't fit".equals(device.fit(f.size))) continue;
            if (best == null) best = f;
            else if (rank(f.quant()) < rank(best.quant())) best = f;
        }
        if (best != null) return best;
        sorted.sort(Comparator.comparingLong(f -> f.size));
        return sorted.get(0);
    }

    private static int rank(String quant) {
        switch (quant) {
            case "Q4_K_M": return 0;
            case "Q4_K_S": return 1;
            case "Q4_0": return 2;
            case "Q5_K_M": return 3;
            case "Q5_0": return 4;
            case "Q3_K_M": return 5;
            case "Q6_K": return 6;
            case "Q8_0": return 7;
            case "F16": return 8;
            case "BF16": return 9;
            default: return 10;
        }
    }

    public static String downloads(long n) {
        if (n >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", n / 1_000_000.0);
        if (n >= 1_000) return String.format(Locale.ROOT, "%.0fK", n / 1_000.0);
        return String.valueOf(n);
    }

    private static String get(String url) throws Exception {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(15000);
            con.setReadTimeout(25000);
            con.setRequestProperty("Accept", "application/json");
            con.setRequestProperty("User-Agent", "Neaux/0.3.0 (Android local model library)");
            if (token != null) con.setRequestProperty("Authorization", "Bearer " + token);
            int code = con.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? con.getInputStream() : con.getErrorStream();
            if (in == null) throw new Exception("HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 4 * 1024 * 1024) throw new Exception("Response too large");
            }
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + " · " + out.toString("UTF-8"));
            return out.toString("UTF-8");
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
