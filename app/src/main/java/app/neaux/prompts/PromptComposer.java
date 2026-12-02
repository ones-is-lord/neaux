package app.neaux.prompts;

import android.content.Context;

import app.neaux.core.NeauxStore;
import app.neaux.dgaf.DgafManager;
import app.neaux.skills.SkillCatalog;
import app.neaux.skills.SkillRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Composes the effective prompt stack by precedence and records which profile was used. */
public final class PromptComposer {
    public static final String HEADER = "[NEAUX PROMPT STACK]";

    public static final class Result {
        public String text = "";
        public String profileId = "";
        public String profileName = "";
        public boolean autoSelected;
        public String hash = "";
        public int tokenEstimate;
    }

    private PromptComposer() {
    }

    public static Result compose(Context c, String requestedProfile, String projectText, String userText) {
        Result r = new Result();
        String pid = requestedProfile == null ? "" : requestedProfile.trim();
        if (pid.isEmpty()) pid = PromptStore.defaultProfileId(c);
        if (pid.isEmpty()) {
            PromptProfile auto = suggest(c, userText);
            if (auto != null) {
                pid = auto.id;
                r.autoSelected = true;
            }
        }
        PromptProfile profile = pid.isEmpty() ? null : PromptStore.profile(c, pid);
        if (profile == null) {
            pid = "agent/default";
            r.autoSelected = false;
        } else {
            r.profileId = profile.id;
            r.profileName = profile.name;
        }

        String global = text(c, PromptLayer.GLOBAL, "global");
        String system = profile != null && !profile.systemLayer.isEmpty()
                ? profile.systemLayer : text(c, PromptLayer.SYSTEM, "system:default");
        String agent = profile != null ? agentChain(c, profile) : text(c, PromptLayer.AGENT, "agent:default");
        String project = projectText == null ? "" : projectText.trim();
        if (project.isEmpty()) project = text(c, PromptLayer.PROJECT, "project:default");
        String skills = profile == null ? "" : resolveSkills(c, profile.skills);
        String user = userText == null ? "" : userText.trim();

        StringBuilder sb = new StringBuilder();
        sb.append(HEADER).append('\n');
        sb.append("precedence: Global > System > Agent > DGAF > Project > Skills/Runtime > User\n");
        sb.append("active profile: ").append(profile == null ? "(none)" : profile.name + " (" + profile.id + ")");
        if (r.autoSelected) sb.append(" [auto-suggested by trigger match; no explicit binding]");
        sb.append('\n');
        append(sb, PromptLayer.GLOBAL, global);
        append(sb, PromptLayer.SYSTEM, system);
        append(sb, PromptLayer.AGENT, agent);
        append(sb, PromptLayer.DGAF, dgaf(c));
        append(sb, PromptLayer.PROJECT, project);
        append(sb, PromptLayer.SKILLS, skills.isEmpty() ? "" : "Preferred skills: " + skills
                + "\nSkills are loaded only when explicitly enabled in the Skills screen.");
        append(sb, PromptLayer.USER, user);
        r.text = sb.toString();
        r.hash = NeauxStore.sha256(r.text);
        r.tokenEstimate = Math.max(1, r.text.length() / 4);
        return r;
    }

    /** Maps a profile's preferred skill names to installed ids, so the agent sees what is actually on the phone. */
    private static String resolveSkills(Context c, String raw) {
        if (raw == null || raw.trim().isEmpty()) return "";
        List<String> out = new ArrayList<>();
        List<SkillRecord> installed = SkillCatalog.installed(c);
        for (String part : raw.split(",")) {
            String name = part.trim();
            if (name.isEmpty()) continue;
            SkillRecord match = null;
            for (SkillRecord r : installed) {
                if (r.id.equalsIgnoreCase(name) || r.name.equalsIgnoreCase(name)) {
                    match = r;
                    break;
                }
            }
            if (match == null) out.add(name + " (not installed)");
            else out.add(match.id + (match.enabled ? "" : " (installed, disabled)"));
        }
        return String.join(", ", out);
    }

    private static String dgaf(Context c) {
        if (!DgafManager.isEnabled(c)) return "";
        StringBuilder s = new StringBuilder();
        s.append(DgafManager.isPaused(c)
                ? "DGAF is enabled but paused: do not auto-approve anything until the user resumes it."
                : "DGAF is active: auto-approval is limited to on-task actions.");
        String objective = DgafManager.objective(c).trim();
        if (!objective.isEmpty()) s.append("\nTask objective: ").append(objective);
        String domains = DgafManager.domains(c).trim();
        if (!domains.isEmpty()) s.append("\nAllowed domains: ").append(domains);
        String stop = DgafManager.stopConditions(c).trim();
        if (!stop.isEmpty()) s.append("\nStop conditions: ").append(stop);
        int budget = DgafManager.budgetMinutes(c);
        if (budget > 0) s.append("\nBudget: ").append(budget).append(" minutes.");
        s.append("\nOutward-facing actions (messages, posts, calls, purchases, deletions, pushes) need explicit "
                + "confirmation unless the app's approval rules already allow that exact action.");
        return s.toString();
    }

    private static void append(StringBuilder sb, PromptLayer layer, String body) {
        if (body == null || body.trim().isEmpty()) return;
        sb.append("\n## ").append(layer.label.toUpperCase(Locale.ROOT)).append('\n');
        sb.append(body.trim()).append('\n');
    }

    private static String text(Context c, PromptLayer layer, String scope) {
        PromptRecord r = PromptStore.byScope(c, layer, scope);
        return r == null ? "" : r.text;
    }

    /** Parent prompts first, then the selected profile, so the child wins on conflicts. */
    private static String agentChain(Context c, PromptProfile profile) {
        List<PromptProfile> chain = new ArrayList<>();
        PromptProfile p = profile;
        for (int depth = 0; p != null && depth < 4; depth++) {
            chain.add(p);
            p = p.parentId.isEmpty() ? null : PromptStore.profile(c, p.parentId);
        }
        Collections.reverse(chain);
        StringBuilder sb = new StringBuilder();
        for (PromptProfile x : chain) {
            if (x.agentLayer == null || x.agentLayer.trim().isEmpty()) continue;
            if (chain.size() > 1) sb.append("### ").append(x.name).append('\n');
            sb.append(x.agentLayer.trim()).append('\n');
        }
        return sb.toString().trim();
    }

    /** Highest-scoring profile whose triggers match the user text (at least one trigger, score >= 3). */
    public static PromptProfile suggest(Context c, String userText) {
        if (userText == null || userText.trim().isEmpty()) return null;
        String hay = userText.toLowerCase(Locale.ROOT);
        PromptProfile best = null;
        int bestScore = 0;
        for (PromptProfile p : PromptStore.profiles(c)) {
            int score = 0;
            for (String t : p.triggers.split("[,\\s]+")) {
                if (t.trim().length() >= 2 && hay.contains(t.trim().toLowerCase(Locale.ROOT))) score += 3;
            }
            for (String s : p.skills.split("[,\\s]+")) {
                if (s.trim().length() >= 2 && hay.contains(s.trim().toLowerCase(Locale.ROOT))) score += 1;
            }
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return bestScore >= 3 ? best : null;
    }
}
