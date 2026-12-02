package app.neaux.models;

import org.json.JSONObject;

/** One imported model file and what Neaux learned about it. */
public final class ModelRecord {
    public String id;
    public String name;
    public String fileName;
    public String path;
    public long sizeBytes;
    public String sha256 = "";
    public String importedAt = "";
    public String source = "";
    public String metadata = "{}";
    public String runability = "";
    public String runReason = "";
    public int recommendedCtx;
    public String split = "";

    public static ModelRecord from(JSONObject o) {
        ModelRecord r = new ModelRecord();
        r.id = o.optString("id");
        r.name = o.optString("name", r.id);
        r.fileName = o.optString("fileName", "");
        r.path = o.optString("path", "");
        r.sizeBytes = o.optLong("sizeBytes", 0);
        r.sha256 = o.optString("sha256", "");
        r.importedAt = o.optString("importedAt", "");
        r.source = o.optString("source", "");
        r.metadata = o.optString("metadata", "{}");
        r.runability = o.optString("runability", "");
        r.runReason = o.optString("runReason", "");
        r.recommendedCtx = o.optInt("recommendedCtx", 0);
        r.split = o.optString("split", "");
        return r;
    }

    public JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("fileName", fileName);
            o.put("path", path);
            o.put("sizeBytes", sizeBytes);
            o.put("sha256", sha256);
            o.put("importedAt", importedAt);
            o.put("source", source);
            o.put("metadata", metadata);
            o.put("runability", runability);
            o.put("runReason", runReason);
            o.put("recommendedCtx", recommendedCtx);
            o.put("split", split);
        } catch (Exception ignored) {
        }
        return o;
    }

    public JSONObject meta() {
        try {
            return new JSONObject(metadata);
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}
