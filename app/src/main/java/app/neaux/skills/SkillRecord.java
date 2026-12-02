package app.neaux.skills;

import org.json.JSONObject;

/** An installed skill's provenance and state. */
public final class SkillRecord {
    public String id;
    public String name;
    public String version;
    public String description;
    public String source = "";
    public String trustTier = "user-unverified";
    public boolean enabled;
    public String installedAt = "";
    public String sha256 = "";
    public String permissions = "";
    public String riskNotes = "";

    public static SkillRecord from(JSONObject o) {
        SkillRecord r = new SkillRecord();
        r.id = o.optString("id");
        r.name = o.optString("name", r.id);
        r.version = o.optString("version", "");
        r.description = o.optString("description", "");
        r.source = o.optString("source", "");
        r.trustTier = o.optString("trustTier", "user-unverified");
        r.enabled = o.optBoolean("enabled", false);
        r.installedAt = o.optString("installedAt", "");
        r.sha256 = o.optString("sha256", "");
        r.permissions = o.optString("permissions", "");
        r.riskNotes = o.optString("riskNotes", "");
        return r;
    }

    public JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("version", version);
            o.put("description", description);
            o.put("source", source);
            o.put("trustTier", trustTier);
            o.put("enabled", enabled);
            o.put("installedAt", installedAt);
            o.put("sha256", sha256);
            o.put("permissions", permissions);
            o.put("riskNotes", riskNotes);
        } catch (Exception ignored) {
        }
        return o;
    }
}
