package app.neaux.prompts;

import org.json.JSONArray;
import org.json.JSONObject;

/** A reusable hyper-specialist agent instance: agent/system prompts, triggers, preferred skills and model hint. */
public final class PromptProfile {
    public String id;
    public String name = "";
    public String description = "";
    public String agentLayer = "";
    public String systemLayer = "";
    public String triggers = "";
    public String skills = "";
    public String modelHint = "";
    public String parentId = "";
    public boolean builtin;

    public PromptProfile() {
    }

    public PromptProfile(String id, String name, String description, boolean builtin) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.builtin = builtin;
    }

    public static PromptProfile from(JSONObject o) {
        PromptProfile p = new PromptProfile();
        p.id = o.optString("id");
        p.name = o.optString("name", p.id);
        p.description = o.optString("description", "");
        p.agentLayer = o.optString("agentLayer", "");
        p.systemLayer = o.optString("systemLayer", "");
        p.triggers = o.optString("triggers", "");
        p.skills = o.optString("skills", "");
        p.modelHint = o.optString("modelHint", "");
        p.parentId = o.optString("parentId", "");
        p.builtin = o.optBoolean("builtin", false);
        return p;
    }

    public JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("description", description);
            o.put("agentLayer", agentLayer);
            o.put("systemLayer", systemLayer);
            o.put("triggers", triggers);
            o.put("skills", skills);
            o.put("modelHint", modelHint);
            o.put("parentId", parentId);
            o.put("builtin", builtin);
        } catch (Exception ignored) {
        }
        return o;
    }

    public JSONArray triggerList() {
        JSONArray out = new JSONArray();
        for (String t : triggers.split("[,\\s]+")) if (!t.trim().isEmpty()) out.put(t.trim().toLowerCase(java.util.Locale.ROOT));
        return out;
    }
}
