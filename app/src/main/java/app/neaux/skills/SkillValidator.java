package app.neaux.skills;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates a skill before install: schema, ids, paths, permissions and dangerous instructions. */
public final class SkillValidator {
    public static final class Result {
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();

        public boolean ok() {
            return errors.isEmpty();
        }
    }

    private static final Pattern VERSION = Pattern.compile("^\\d+\\.\\d+\\.\\d+([-.+][A-Za-z0-9.-]+)?$");
    private static final Set<String> PERMISSIONS = new HashSet<>(Arrays.asList(
            "files", "network", "shell", "device", "secrets", "screen", "notifications"));
    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
            "md", "json", "txt", "yaml", "yml", "csv", "png", "jpg", "jpeg", "webp", "svg"));

    private SkillValidator() {
    }

    public static Result validate(SkillManifest m, List<String> files, long totalBytes) {
        Result r = new Result();
        if (m.id == null || !m.id.matches("^[a-z0-9][a-z0-9._-]{0,63}$")) {
            r.errors.add("id must be a lowercase slug (a-z, 0-9, . _ -), 1-64 characters");
        }
        if (m.name == null || m.name.trim().isEmpty()) r.errors.add("name is required");
        if (m.version == null || !VERSION.matcher(m.version.trim()).matches()) {
            r.errors.add("version must look like 1.0.0");
        }
        if (m.description == null || m.description.trim().length() < 8) {
            r.errors.add("description must be at least 8 characters");
        }
        if (m.description != null && m.description.length() > 2000) r.warnings.add("description is very long");
        if (m.permissions.isEmpty()) r.warnings.add("no permissions declared: the skill should need nothing special");
        for (String p : m.permissions) {
            if (!PERMISSIONS.contains(p.toLowerCase(Locale.ROOT))) {
                r.warnings.add("unknown permission label: " + p);
            }
        }
        if (files != null) {
            for (String f : files) {
                String n = f.replace('\\', '/');
                if (n.startsWith("/") || n.contains("../") || n.equals("..")) {
                    r.errors.add("unsafe path: " + f);
                }
                int dot = n.lastIndexOf('.');
                String ext = dot < 0 ? "" : n.substring(dot + 1).toLowerCase(Locale.ROOT);
                if (!ext.isEmpty() && !ALLOWED.contains(ext)) {
                    r.errors.add("file type not allowed: " + f);
                }
            }
        }
        if (totalBytes > 5L << 20) r.errors.add("skill is larger than 5 MB");
        String body = m.body == null ? "" : m.body.toLowerCase(Locale.ROOT);
        for (String bad : new String[]{"curl | sh", "curl|sh", "wget | sh", "wget|sh", "rm -rf /", "chmod 777", "sudo "}) {
            if (body.contains(bad)) r.warnings.add("dangerous command pattern: " + bad.trim());
        }
        if (body.contains("ignore previous") || body.contains("ignore all previous")) {
            r.warnings.add("instruction tries to override higher prompt layers");
        }
        if (m.body != null && m.body.trim().isEmpty()) r.errors.add("SKILL.md has no instructions");
        return r;
    }
}
