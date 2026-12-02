package app.neaux.prompts;

/** Prompt stack layers, highest precedence first. */
public enum PromptLayer {
    GLOBAL("global", "Global"),
    SYSTEM("system", "System"),
    AGENT("agent", "Agent"),
    DGAF("dgaf", "DGAF"),
    PROJECT("project", "Project"),
    SKILLS("skills", "Skills / runtime"),
    USER("user", "User");

    public final String id;
    public final String label;

    PromptLayer(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static PromptLayer from(String id) {
        for (PromptLayer l : values()) if (l.id.equals(id)) return l;
        return GLOBAL;
    }
}
