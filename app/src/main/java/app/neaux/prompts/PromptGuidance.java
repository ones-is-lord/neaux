package app.neaux.prompts;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Detects prompt-stack gaps and conflicts, explains the stack, and suggests specialist profiles. */
public final class PromptGuidance {
    private PromptGuidance() {
    }

    public static List<String> analyze(Context c) {
        List<String> issues = new ArrayList<>();
        PromptRecord global = PromptStore.byScope(c, PromptLayer.GLOBAL, "global");
        PromptRecord agent = PromptStore.byScope(c, PromptLayer.AGENT, "agent:default");
        PromptRecord project = PromptStore.byScope(c, PromptLayer.PROJECT, "project:default");
        String defaultProfile = PromptStore.defaultProfileId(c);

        if (global == null || global.text.trim().isEmpty()) issues.add("Global layer is empty: safety and style rules are unset.");
        if (defaultProfile.isEmpty()) issues.add("No default specialist profile is bound.");
        if (project == null || project.text.trim().isEmpty()) issues.add("Project layer is empty: add scope, deliverables and a definition of done.");
        if (agent == null || agent.text.trim().isEmpty()) issues.add("Agent layer is empty and no profile supplies one.");

        String g = global == null ? "" : global.text.toLowerCase(Locale.ROOT);
        if (!g.contains("secret") && !g.contains("token") && !g.contains("redact")) {
            issues.add("Global layer has no secret/token handling guidance.");
        }
        for (PromptProfile p : PromptStore.profiles(c)) {
            String a = p.agentLayer.toLowerCase(Locale.ROOT);
            if ((a.contains("ignore") || a.contains("override")) && g.contains("never")) {
                issues.add("Profile \"" + p.name + "\" may conflict with a Global \"never\" rule; higher layers win.");
            }
            if (p.triggers.trim().isEmpty() && !p.builtin) {
                issues.add("Profile \"" + p.name + "\" has no routing triggers.");
            }
        }
        if (issues.isEmpty()) issues.add("No gaps or conflicts detected.");
        return issues;
    }

    public static String explain(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Precedence (highest first):\n");
        for (PromptLayer l : PromptLayer.values()) sb.append("  ").append(l.label).append('\n');
        sb.append("\nDefault profile: ").append(PromptStore.defaultProfileId(c)).append('\n');
        sb.append("\nChecks:\n");
        for (String s : analyze(c)) sb.append("  - ").append(s).append('\n');
        return sb.toString();
    }

    public static List<PromptProfile> suggestProfiles(Context c, String text) {
        List<PromptProfile> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;
        String hay = text.toLowerCase(Locale.ROOT);
        for (PromptProfile p : PromptStore.profiles(c)) {
            for (String t : p.triggers.split("[,\\s]+")) {
                if (t.trim().length() >= 2 && hay.contains(t.trim().toLowerCase(Locale.ROOT))) {
                    out.add(p);
                    break;
                }
            }
        }
        return out;
    }
}
