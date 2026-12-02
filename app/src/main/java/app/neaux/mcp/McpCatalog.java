package app.neaux.mcp;

import android.content.Context;
import android.content.res.AssetManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Featured MCP endpoints and discovery sources shipped with Neaux. Metadata only; never auto-connected. */
public final class McpCatalog {
    public static final class Item {
        public String id, name, description, url, transport, trustTier, license, source, notes;
    }

    private McpCatalog() {
    }

    public static List<Item> featured(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(asset(c.getAssets(), "neaux/market/featured_mcp_servers.json"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id");
                it.name = o.optString("name", it.id);
                it.description = o.optString("description", "");
                it.url = o.optString("url", "");
                it.transport = o.optString("transport", "");
                it.trustTier = o.optString("trustTier", "reference");
                it.license = o.optString("license", "");
                it.source = o.optString("source", "");
                it.notes = o.optString("notes", "");
                out.add(it);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<Item> sources(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(asset(c.getAssets(), "neaux/market/mcp_sources.json"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id");
                it.name = o.optString("name", it.id);
                it.url = o.optString("url", "");
                it.trustTier = o.optString("trustTier", "reference");
                it.notes = o.optString("notes", "");
                it.source = o.optString("type", "");
                out.add(it);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Only https (or local http) remote endpoints can be added from the catalog. */
    public static boolean remoteOk(String url) {
        return url != null && (url.startsWith("https://") || url.startsWith("http://127.0.0.1")
                || url.startsWith("http://localhost"));
    }

    private static String asset(AssetManager am, String path) {
        try (InputStream in = am.open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "[]";
        }
    }
}
