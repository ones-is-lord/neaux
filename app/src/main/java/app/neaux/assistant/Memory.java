package app.neaux.assistant;

import android.content.Context;

import app.neaux.core.NeauxStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Durable, user-visible memory the agent can write and search without any external MCP server. */
final class Memory {
    private static final int MAX = 500;
    private static final int MAX_TEXT = 8000;

    private Memory() {
    }

    static String call(Context c, String name, JSONObject a) {
        try {
            switch (name) {
                case "memory_save": return save(c, a);
                case "memory_search": return search(c, a);
                case "memory_list": return list(c, a);
                case "memory_delete": return delete(c, a);
                default: return "Unknown memory tool.";
            }
        } catch (Exception e) {
            return "Memory error: " + e.getMessage();
        }
    }

    static String brief(Context c) {
        List<JSONObject> all = all(c);
        if (all.isEmpty()) return "";
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (int i = all.size() - 1; i >= 0 && n < 8; i--, n++) {
            b.append("- ").append(all.get(i).optString("text")).append('\n');
        }
        return b.toString().trim();
    }

    private static String save(Context c, JSONObject a) throws Exception {
        String text = a.optString("text", "").trim();
        if (text.isEmpty()) return "Give the memory's text.";
        if (text.length() > MAX_TEXT) text = text.substring(0, MAX_TEXT);
        String tags = tags(a.opt("tags"));
        List<JSONObject> all = all(c);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).optString("text").equals(text)) {
                all.get(i).put("tags", tags).put("at", NeauxStore.now());
                store(c, all);
                return "Updated memory " + all.get(i).optString("id") + ".";
            }
        }
        JSONObject o = new JSONObject();
        o.put("id", "m" + System.currentTimeMillis());
        o.put("text", text);
        o.put("tags", tags);
        o.put("at", NeauxStore.now());
        all.add(o);
        while (all.size() > MAX) all.remove(0);
        store(c, all);
        NeauxStore.log(c, "info", "memory", "saved " + o.optString("id"));
        return "Saved memory " + o.optString("id") + ".";
    }

    private static String search(Context c, JSONObject a) {
        String q = a.optString("query", "").trim().toLowerCase(Locale.ROOT);
        int limit = Math.max(1, Math.min(30, a.optInt("limit", 10)));
        List<JSONObject> all = all(c);
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (int i = all.size() - 1; i >= 0 && n < limit; i--) {
            JSONObject o = all.get(i);
            String hay = (o.optString("text") + " " + o.optString("tags")).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !hay.contains(q)) continue;
            b.append(line(o)).append('\n');
            n++;
        }
        return n == 0 ? (q.isEmpty() ? "No memories saved yet." : "No memory matches \"" + q + "\".")
                : b.toString().trim();
    }

    private static String list(Context c, JSONObject a) {
        int limit = Math.max(1, Math.min(50, a.optInt("limit", 20)));
        List<JSONObject> all = all(c);
        if (all.isEmpty()) return "No memories saved yet.";
        StringBuilder b = new StringBuilder();
        for (int i = all.size() - 1; i >= 0 && b.length() < 12000; i--) {
            b.append(line(all.get(i))).append('\n');
            if (--limit <= 0) break;
        }
        return b.toString().trim();
    }

    private static String delete(Context c, JSONObject a) throws Exception {
        String id = a.optString("id", "").trim();
        if (id.isEmpty()) return "Give the memory id from memory_list.";
        List<JSONObject> all = all(c);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (id.equals(all.get(i).optString("id"))) {
                all.remove(i);
                store(c, all);
                return "Deleted memory " + id + ".";
            }
        }
        return "No memory " + id + ".";
    }

    private static String line(JSONObject o) {
        String tags = o.optString("tags");
        return "[" + o.optString("id") + "] " + o.optString("text") + (tags.isEmpty() ? "" : "  {" + tags + "}");
    }

    private static String tags(Object value) {
        if (value == null) return "";
        if (value instanceof JSONArray) {
            JSONArray a = (JSONArray) value;
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < a.length(); i++) {
                String s = a.optString(i, "").trim();
                if (!s.isEmpty()) b.append(b.length() == 0 ? "" : ",").append(s);
            }
            return b.toString();
        }
        return String.valueOf(value).trim();
    }

    private static List<JSONObject> all(Context c) {
        List<JSONObject> out = new ArrayList<>();
        JSONArray a = NeauxStore.readArray(file(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && !o.optString("text").isEmpty()) out.add(o);
        }
        return out;
    }

    private static void store(Context c, List<JSONObject> all) throws Exception {
        JSONArray a = new JSONArray();
        for (JSONObject o : all) a.put(o);
        NeauxStore.writeJson(file(c), a);
    }

    private static java.io.File file(Context c) {
        return NeauxStore.file(c, "memory", "memories.json");
    }
}
