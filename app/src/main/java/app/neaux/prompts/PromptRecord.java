package app.neaux.prompts;

import org.json.JSONObject;

/** One versioned prompt text for a layer/scope. */
public final class PromptRecord {
    public String id;
    public PromptLayer layer = PromptLayer.GLOBAL;
    public String scope = "global";
    public String title = "";
    public String text = "";
    public int version = 1;
    public long updatedAt;

    public PromptRecord() {
    }

    public PromptRecord(String id, PromptLayer layer, String scope, String title, String text) {
        this.id = id;
        this.layer = layer;
        this.scope = scope;
        this.title = title;
        this.text = text;
        this.updatedAt = System.currentTimeMillis();
    }

    public static PromptRecord from(JSONObject o) {
        PromptRecord r = new PromptRecord();
        r.id = o.optString("id");
        r.layer = PromptLayer.from(o.optString("layer", "global"));
        r.scope = o.optString("scope", "global");
        r.title = o.optString("title", "");
        r.text = o.optString("text", "");
        r.version = o.optInt("version", 1);
        r.updatedAt = o.optLong("updatedAt", 0);
        return r;
    }

    public JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("layer", layer.id);
            o.put("scope", scope);
            o.put("title", title);
            o.put("text", text);
            o.put("version", version);
            o.put("updatedAt", updatedAt);
        } catch (Exception ignored) {
        }
        return o;
    }
}
