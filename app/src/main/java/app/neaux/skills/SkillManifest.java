package app.neaux.skills;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** A Neaux skill manifest (skill.json) with SKILL.md frontmatter as a fallback. */
public final class SkillManifest {
    public String id = "";
    public String name = "";
    public String version = "";
    public String description = "";
    public String author = "";
    public String homepage = "";
    public String licenseSpdx = "";
    public String minNeauxVersion = "";
    public String riskNotes = "";
    public final List<String> permissions = new ArrayList<>();
    public final List<String> triggers = new ArrayList<>();
    public String body = "";

    public static SkillManifest parse(String skillJson, String skillMd) {
        SkillManifest m = new SkillManifest();
        String[] fm = frontMatter(skillMd);
        m.body = fm[2];
        m.name = fm[0];
        m.description = fm[1];
        if (skillJson != null && !skillJson.trim().isEmpty()) {
            try {
                JSONObject o = new JSONObject(skillJson);
                m.id = o.optString("id", m.id);
                m.name = o.optString("name", m.name);
                m.version = o.optString("version", m.version);
                m.description = o.optString("description", m.description);
                m.author = o.optString("author", m.author);
                m.homepage = o.optString("homepage", m.homepage);
                m.licenseSpdx = o.optString("licenseSpdx", o.optString("license", m.licenseSpdx));
                m.minNeauxVersion = o.optString("minNeauxVersion", m.minNeauxVersion);
                m.riskNotes = o.optString("riskNotes", m.riskNotes);
                readList(o.optJSONArray("permissions"), m.permissions);
                readList(o.optJSONArray("triggers"), m.triggers);
            } catch (Exception ignored) {
            }
        }
        if (m.id.isEmpty()) m.id = slug(m.name);
        return m;
    }

    private static String slug(String s) {
        String v = s == null ? "" : s.toLowerCase(java.util.Locale.ROOT).trim()
                .replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return v.isEmpty() ? "skill" : v;
    }

    private static void readList(JSONArray a, List<String> out) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            String s = a.optString(i, "").trim();
            if (!s.isEmpty()) out.add(s);
        }
    }

    /** {name, description, body} from a SKILL.md. */
    public static String[] frontMatter(String md) {
        String name = "", desc = "", body = md == null ? "" : md;
        if (body.startsWith("---")) {
            int end = body.indexOf("\n---", 3);
            if (end > 0) {
                for (String line : body.substring(3, end).split("\n")) {
                    int colon = line.indexOf(':');
                    if (colon < 0) continue;
                    String k = line.substring(0, colon).trim();
                    String v = unquote(line.substring(colon + 1).trim());
                    if (k.equals("name")) name = v;
                    else if (k.equals("description")) desc = v;
                }
                int nl = body.indexOf('\n', end + 4);
                body = nl < 0 ? "" : body.substring(nl + 1);
            }
        }
        return new String[]{name, desc, body.trim()};
    }

    private static String unquote(String v) {
        if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
            return v.substring(1, v.length() - 1);
        }
        return v;
    }

    public JSONObject json() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("version", version);
            o.put("description", description);
            o.put("author", author);
            o.put("homepage", homepage);
            o.put("licenseSpdx", licenseSpdx);
            o.put("minNeauxVersion", minNeauxVersion);
            o.put("riskNotes", riskNotes);
            o.put("permissions", new JSONArray(permissions));
            o.put("triggers", new JSONArray(triggers));
        } catch (Exception ignored) {
        }
        return o;
    }
}
