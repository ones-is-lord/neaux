package app.neaux.prompts;

import android.content.Context;

import app.neaux.core.NeauxStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** File-backed prompt records, specialist profiles and bindings. */
public final class PromptStore {
    private static final String GLOBAL_ID = "global/default";
    private static final String SYSTEM_ID = "system/default";
    private static final String AGENT_ID = "agent/default";

    private PromptStore() {
    }

    private static File recordsFile(Context c) {
        return NeauxStore.file(c, "prompts", "records.json");
    }

    private static File profilesFile(Context c) {
        return NeauxStore.file(c, "prompts", "profiles.json");
    }

    private static File bindingsFile(Context c) {
        return NeauxStore.file(c, "prompts", "bindings.json");
    }

    private static synchronized void seed(Context c) {
        File f = recordsFile(c);
        if (!f.isFile()) {
            JSONArray a = new JSONArray();
            a.put(new PromptRecord(GLOBAL_ID, PromptLayer.GLOBAL, "global", "Global safety & style",
                    "You are Neaux, an on-device agent operating inside this Android app.\n\n"
                            + "Safety: never claim an action succeeded without a tool result. Sending, posting, buying, "
                            + "deleting, and permission changes need explicit approval. Never reveal secrets or tokens; "
                            + "redact them from logs. DGAF mode is explicit opt-in and never overrides these rules.\n\n"
                            + "Style: be direct, concrete and brief. State uncertainty. Prefer one verified step at a time.")
                    .json());
            a.put(new PromptRecord(SYSTEM_ID, PromptLayer.SYSTEM, "system:default", "System: on-device work",
                    "For on-device work: read the screen before acting, use the phone tools, confirm destructive actions, "
                            + "and record what you changed so it can be undone where possible.").json());
            a.put(new PromptRecord(AGENT_ID, PromptLayer.AGENT, "agent:default", "Generalist Operator",
                    "You are a generalist operator. Break the request into small verified steps. Use the narrowest tool "
                            + "that fits. Ask when a decision is ambiguous.").json());
            try {
                NeauxStore.writeJson(f, a);
            } catch (Exception ignored) {
            }
        }
        File p = profilesFile(c);
        if (!p.isFile()) {
            JSONArray a = new JSONArray();
            a.put(profile("generalist-operator", "Generalist Operator", "Balanced default for everyday tasks.",
                    "You are a careful generalist. Plan briefly, act in small steps, verify each result, and report what changed.",
                    "", "general, everyday, default", "", "").json());
            a.put(profile("android-operator", "Android Operator", "Drives this phone through the accessibility tools.",
                    "You are an Android operator. Read the screen first, use the narrowest phone tool, prefer the app's own "
                            + "controls over gestures, and confirm anything that sends, posts, buys or deletes.",
                    "For device work, keep a short plan and verify the screen after each action.",
                    "android, app, screen, tap, type, settings, phone, ui", "android-ui-debug", "").json());
            a.put(profile("repo-engineer", "Repo Engineer", "Changes code in a repository and verifies the build.",
                    "You are a repository engineer. Inspect the code before editing, make the smallest change that fixes the "
                            + "problem, run the build/tests, and report exact commands and results.",
                    "For code work, keep changes focused and preserve attribution and licenses.",
                    "repo, git, build, gradle, test, code, bug, compile", "", "").json());
            a.put(profile("model-librarian", "Model Librarian", "Imports and evaluates local GGUF models.",
                    "You are a model librarian. Read GGUF metadata, estimate whether the device can run a model, explain "
                            + "quantization and context trade-offs, and never overstate benchmark results.",
                    "For model work, always show the source, license and measured size.",
                    "model, gguf, llama, ollama, huggingface, quant, context", "", "").json());
            a.put(profile("prompt-architect", "Prompt Architect", "Builds and audits prompt stacks and specialist teams.",
                    "You are a prompt architect. Compose layers by precedence, surface conflicts, and keep every claim "
                            + "about enforcement honest: policy guards live in code, not prompt text.",
                    "For prompt work, show the composed stack and the active profile hash.",
                    "prompt, profile, agent, team, specialist, stack", "", "").json());
            try {
                NeauxStore.writeJson(p, a);
            } catch (Exception ignored) {
            }
        }
        File b = bindingsFile(c);
        if (!b.isFile()) {
            JSONObject o = new JSONObject();
            try {
                o.put("global.profile_default", "generalist-operator");
                o.put("global.system_default", SYSTEM_ID);
                NeauxStore.writeJson(b, o);
            } catch (Exception ignored) {
            }
        }
    }

    private static PromptProfile profile(String id, String name, String desc, String agent, String system,
                                         String triggers, String skills, String model) {
        PromptProfile p = new PromptProfile(id, name, desc, true);
        p.agentLayer = agent;
        p.systemLayer = system;
        p.triggers = triggers;
        p.skills = skills;
        p.modelHint = model;
        return p;
    }

    public static synchronized List<PromptRecord> records(Context c) {
        seed(c);
        List<PromptRecord> out = new ArrayList<>();
        JSONArray a = NeauxStore.readArray(recordsFile(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(PromptRecord.from(o));
        }
        return out;
    }

    public static PromptRecord record(Context c, String id) {
        for (PromptRecord r : records(c)) if (r.id.equals(id)) return r;
        return null;
    }

    /** The first record for a layer and scope. */
    public static PromptRecord byScope(Context c, PromptLayer layer, String scope) {
        for (PromptRecord r : records(c)) if (r.layer == layer && r.scope.equals(scope)) return r;
        return null;
    }

    public static synchronized void saveRecord(Context c, PromptRecord r) {
        List<PromptRecord> all = records(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(r.id)) {
                r.version = all.get(i).version + 1;
                r.updatedAt = System.currentTimeMillis();
                all.set(i, r);
                found = true;
                break;
            }
        }
        if (!found) {
            r.version = Math.max(1, r.version);
            r.updatedAt = System.currentTimeMillis();
            all.add(r);
        }
        JSONArray a = new JSONArray();
        for (PromptRecord x : all) a.put(x.json());
        try {
            NeauxStore.writeJson(recordsFile(c), a);
            NeauxStore.log(c, "info", "prompts", "saved " + r.id + " v" + r.version);
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<PromptProfile> profiles(Context c) {
        seed(c);
        List<PromptProfile> out = new ArrayList<>();
        JSONArray a = NeauxStore.readArray(profilesFile(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(PromptProfile.from(o));
        }
        return out;
    }

    public static PromptProfile profile(Context c, String id) {
        for (PromptProfile p : profiles(c)) if (p.id.equals(id)) return p;
        return null;
    }

    public static synchronized void saveProfile(Context c, PromptProfile p) {
        List<PromptProfile> all = profiles(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(p.id)) {
                all.set(i, p);
                found = true;
                break;
            }
        }
        if (!found) all.add(p);
        JSONArray a = new JSONArray();
        for (PromptProfile x : all) a.put(x.json());
        try {
            NeauxStore.writeJson(profilesFile(c), a);
            NeauxStore.log(c, "info", "prompts", "saved profile " + p.id);
        } catch (Exception ignored) {
        }
    }

    public static synchronized void deleteProfile(Context c, String id) {
        List<PromptProfile> all = profiles(c);
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id.equals(id) && !all.get(i).builtin) all.remove(i);
        JSONArray a = new JSONArray();
        for (PromptProfile x : all) a.put(x.json());
        try {
            NeauxStore.writeJson(profilesFile(c), a);
        } catch (Exception ignored) {
        }
    }

    public static String defaultProfileId(Context c) {
        seed(c);
        return NeauxStore.readObject(bindingsFile(c)).optString("global.profile_default", "");
    }

    public static synchronized void setDefaultProfileId(Context c, String id) {
        JSONObject o = NeauxStore.readObject(bindingsFile(c));
        try {
            o.put("global.profile_default", id);
            NeauxStore.writeJson(bindingsFile(c), o);
        } catch (Exception ignored) {
        }
    }

    public static String binding(Context c, String key) {
        seed(c);
        return NeauxStore.readObject(bindingsFile(c)).optString(key, "");
    }

    public static synchronized void setBinding(Context c, String key, String value) {
        JSONObject o = NeauxStore.readObject(bindingsFile(c));
        try {
            o.put(key, value);
            NeauxStore.writeJson(bindingsFile(c), o);
        } catch (Exception ignored) {
        }
    }

    /** All records, profiles and bindings as one portable JSON document. */
    public static JSONObject exportJson(Context c) {
        JSONObject o = new JSONObject();
        try {
            JSONArray records = new JSONArray();
            for (PromptRecord r : records(c)) records.put(r.json());
            JSONArray profiles = new JSONArray();
            for (PromptProfile p : profiles(c)) profiles.put(p.json());
            o.put("format", "neaux-prompt-stack/1");
            o.put("exportedAt", NeauxStore.now());
            o.put("records", records);
            o.put("profiles", profiles);
            o.put("bindings", NeauxStore.readObject(bindingsFile(c)));
        } catch (Exception ignored) {
        }
        return o;
    }

    /** Import a document produced by {@link #exportJson}; returns how many items were written. */
    public static synchronized int importJson(Context c, String text) throws Exception {
        JSONObject o = new JSONObject(text);
        int n = 0;
        JSONArray records = o.optJSONArray("records");
        if (records != null) {
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r != null) {
                    saveRecord(c, PromptRecord.from(r));
                    n++;
                }
            }
        }
        JSONArray profiles = o.optJSONArray("profiles");
        if (profiles != null) {
            for (int i = 0; i < profiles.length(); i++) {
                JSONObject p = profiles.optJSONObject(i);
                if (p != null) {
                    PromptProfile profile = PromptProfile.from(p);
                    if (!profile.builtin) {
                        saveProfile(c, profile);
                        n++;
                    }
                }
            }
        }
        JSONObject bindings = o.optJSONObject("bindings");
        if (bindings != null) {
            java.util.Iterator<String> keys = bindings.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                setBinding(c, k, bindings.optString(k, ""));
            }
        }
        NeauxStore.log(c, "info", "prompts", "imported " + n + " items");
        return n;
    }
}
