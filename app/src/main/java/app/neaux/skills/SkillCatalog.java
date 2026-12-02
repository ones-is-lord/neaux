package app.neaux.skills;

import android.content.Context;
import android.content.res.AssetManager;
import android.net.Uri;

import app.neaux.core.NeauxStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Installed, bundled and featured skills. Installs are explicit and never auto-run. */
public final class SkillCatalog {
    public static final String VERIFIED = "verified";
    public static final String COMMUNITY = "community-indexed";
    public static final String REFERENCE = "reference";
    public static final String UNVERIFIED = "user-unverified";
    public static final String BLOCKED = "blocked";

    public static final class Item {
        public String id, name, description, version, trustTier, source, license, homepage, permissions, riskNotes;
        public boolean installed;
    }

    private SkillCatalog() {
    }

    public static File dir(Context c) {
        return NeauxStore.file(c, "skills");
    }

    private static File index(Context c) {
        return NeauxStore.file(c, "skills", "index.json");
    }

    public static synchronized List<SkillRecord> installed(Context c) {
        List<SkillRecord> out = new ArrayList<>();
        JSONArray a = NeauxStore.readArray(index(c));
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(SkillRecord.from(o));
        }
        return out;
    }

    public static SkillRecord find(Context c, String id) {
        for (SkillRecord r : installed(c)) if (r.id.equals(id)) return r;
        return null;
    }

    private static synchronized void save(Context c, List<SkillRecord> all) {
        JSONArray a = new JSONArray();
        for (SkillRecord r : all) a.put(r.json());
        try {
            NeauxStore.writeJson(index(c), a);
        } catch (IOException ignored) {
        }
    }

    public static String skillMd(Context c, String id) {
        return NeauxStore.read(new File(new File(dir(c), id), "SKILL.md"));
    }

    public static String skillJson(Context c, String id) {
        return NeauxStore.read(new File(new File(dir(c), id), "skill.json"));
    }

    public static List<Item> bundled(Context c) {
        List<Item> out = new ArrayList<>();
        AssetManager am = c.getAssets();
        try {
            String[] ids = am.list("neaux/skills/catalog");
            if (ids == null) return out;
            for (String id : ids) {
                String base = "neaux/skills/catalog/" + id + "/";
                String json = asset(am, base + "skill.json");
                String md = asset(am, base + "SKILL.md");
                if (json.isEmpty() && md.isEmpty()) continue;
                SkillManifest m = SkillManifest.parse(json, md);
                Item i = new Item();
                i.id = m.id.isEmpty() ? id : m.id;
                i.name = m.name.isEmpty() ? id : m.name;
                i.description = m.description;
                i.version = m.version;
                i.trustTier = VERIFIED;
                i.source = "bundled catalog";
                i.license = m.licenseSpdx;
                i.homepage = m.homepage;
                i.permissions = join(m.permissions);
                i.riskNotes = m.riskNotes;
                i.installed = find(c, i.id) != null;
                out.add(i);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static List<Item> featured(Context c) {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(asset(c.getAssets(), "neaux/market/featured_skills.json"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.id = o.optString("id");
                it.name = o.optString("name", it.id);
                it.description = o.optString("description", "");
                it.version = o.optString("version", "");
                it.trustTier = o.optString("trustTier", COMMUNITY);
                it.source = o.optString("source", "");
                it.license = o.optString("license", "");
                it.homepage = o.optString("homepage", "");
                it.permissions = o.optString("permissions", "");
                it.riskNotes = o.optString("riskNotes", "");
                it.installed = find(c, it.id) != null;
                out.add(it);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Writes a new user-authored skill into the catalog and enables it. */
    public static SkillRecord create(Context c, String name, String description, String instructions) throws Exception {
        String slug = NeauxStore.slug(name);
        if (slug.isEmpty()) throw new IllegalArgumentException("A skill needs a name");
        if (description == null || description.trim().isEmpty()) throw new IllegalArgumentException("A skill needs a description");
        if (instructions == null || instructions.trim().isEmpty()) throw new IllegalArgumentException("A skill needs instructions");
        if (find(c, slug) != null) throw new IllegalArgumentException("A skill named " + slug + " already exists");
        String desc = description.replace('\n', ' ').trim();
        String md = "---\nname: " + slug + "\ndescription: " + desc + "\n---\n\n" + instructions.trim() + "\n";
        SkillManifest m = SkillManifest.parse("", md);
        m.id = slug;
        m.name = slug;
        m.version = "0.1.0";
        m.description = desc;
        m.body = instructions.trim();
        SkillValidator.Result v = SkillValidator.validate(m, java.util.Collections.singletonList("SKILL.md"), md.length());
        if (!v.ok()) throw new IllegalArgumentException(join(v.errors));
        File d = new File(dir(c), slug);
        d.mkdirs();
        NeauxStore.write(new File(d, "SKILL.md"), md);
        NeauxStore.write(new File(d, "skill.json"), m.json().toString());
        return record(c, m, "created in Neaux", UNVERIFIED, true, NeauxStore.sha256(md));
    }

    public static SkillRecord installBundled(Context c, String id) throws Exception {
        AssetManager am = c.getAssets();
        String base = "neaux/skills/catalog/" + id + "/";
        String json = asset(am, base + "skill.json");
        String md = asset(am, base + "SKILL.md");
        if (json.isEmpty() && md.isEmpty()) throw new IOException("bundled skill not found: " + id);
        SkillManifest m = SkillManifest.parse(json, md);
        if (m.version.trim().isEmpty()) m.version = "0.0.1";
        List<String> files = new ArrayList<>();
        files.add("SKILL.md");
        files.add("skill.json");
        SkillValidator.Result v = SkillValidator.validate(m, files, json.length() + md.length());
        if (!v.ok()) throw new IllegalArgumentException(join(v.errors));
        File d = new File(dir(c), m.id);
        d.mkdirs();
        NeauxStore.write(new File(d, "SKILL.md"), md);
        NeauxStore.write(new File(d, "skill.json"), m.json().toString());
        return record(c, m, "bundled catalog", VERIFIED, false, NeauxStore.sha256(json + md));
    }

    public static SkillRecord importUri(Context c, Uri uri) throws Exception {
        byte[] data;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("cannot open file");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 5 << 20) throw new IllegalArgumentException("Skill is larger than 5 MB");
            }
            data = out.toByteArray();
        }
        boolean zip = data.length > 4 && data[0] == 'P' && data[1] == 'K';
        if (!zip) {
            String md = new String(data, StandardCharsets.UTF_8);
            SkillManifest m = SkillManifest.parse("", md);
            if (m.name.isEmpty()) throw new IllegalArgumentException("SKILL.md has no name");
            if (m.id.isEmpty()) m.id = NeauxStore.slug(m.name);
            if (m.version.trim().isEmpty()) m.version = "0.0.1";
            SkillValidator.Result v = SkillValidator.validate(m, java.util.Collections.singletonList("SKILL.md"), data.length);
            if (!v.ok()) throw new IllegalArgumentException(join(v.errors));
            File d = new File(dir(c), m.id);
            d.mkdirs();
            NeauxStore.write(new File(d, "SKILL.md"), md);
            NeauxStore.write(new File(d, "skill.json"), m.json().toString());
            return record(c, m, "imported SKILL.md", UNVERIFIED, false, NeauxStore.sha256(md));
        }

        String json = "", md = "";
        List<String> files = new ArrayList<>();
        java.util.Map<String, byte[]> contents = new java.util.LinkedHashMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(data))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String name = e.getName().replace('\\', '/');
                if (e.isDirectory()) continue;
                if (name.startsWith("/") || name.contains("../") || name.equals("..")) {
                    throw new IllegalArgumentException("unsafe path in zip: " + name);
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[32 * 1024];
                int n;
                while ((n = z.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    total += n;
                    if (total > 5 << 20) throw new IllegalArgumentException("Skill is larger than 5 MB");
                }
                String base = name.contains("/") ? name.substring(name.lastIndexOf('/') + 1) : name;
                if (base.equals("skill.json")) json = new String(out.toByteArray(), StandardCharsets.UTF_8);
                else if (base.equals("SKILL.md")) md = new String(out.toByteArray(), StandardCharsets.UTF_8);
                files.add(name);
                contents.put(name, out.toByteArray());
            }
        }
        if (md.isEmpty()) throw new IllegalArgumentException("The archive has no SKILL.md");
        SkillManifest m = SkillManifest.parse(json, md);
        if (m.name.isEmpty()) throw new IllegalArgumentException("SKILL.md has no name");
        if (m.id.isEmpty()) m.id = NeauxStore.slug(m.name);
        if (m.version.trim().isEmpty()) m.version = "0.0.1";
        SkillValidator.Result v = SkillValidator.validate(m, files, total);
        if (!v.ok()) throw new IllegalArgumentException(join(v.errors));
        File d = new File(dir(c), m.id);
        d.mkdirs();
        NeauxStore.write(new File(d, "SKILL.md"), md);
        NeauxStore.write(new File(d, "skill.json"), m.json().toString());
        String root = d.getCanonicalPath() + File.separator;
        for (java.util.Map.Entry<String, byte[]> e : contents.entrySet()) {
            String base = e.getKey().contains("/") ? e.getKey().substring(e.getKey().lastIndexOf('/') + 1) : e.getKey();
            if (base.equals("SKILL.md") || base.equals("skill.json")) continue;
            File target = new File(d, e.getKey());
            if (!target.getCanonicalPath().startsWith(root)) {
                throw new IllegalArgumentException("unsafe path in zip: " + e.getKey());
            }
            File parent = target.getParentFile();
            if (parent != null) parent.mkdirs();
            try (OutputStream out = new FileOutputStream(target)) {
                out.write(e.getValue());
            }
        }
        return record(c, m, "imported archive", UNVERIFIED, false, NeauxStore.sha256(json + md));
    }

    private static SkillRecord record(Context c, SkillManifest m, String source, String trust, boolean enabled, String sha) {
        List<SkillRecord> all = installed(c);
        SkillRecord r = find(c, m.id);
        if (r == null) {
            r = new SkillRecord();
            r.id = m.id;
            all.add(r);
        }
        r.name = m.name;
        r.version = m.version;
        r.description = m.description;
        r.source = source;
        r.trustTier = trust;
        r.enabled = enabled;
        r.installedAt = NeauxStore.now();
        r.sha256 = sha;
        r.permissions = join(m.permissions);
        r.riskNotes = m.riskNotes;
        save(c, all);
        NeauxStore.log(c, "info", "skills", "installed " + m.id + " (" + trust + ")");
        return r;
    }

    public static synchronized void setEnabled(Context c, SkillRecord r, boolean on) {
        r.enabled = on;
        List<SkillRecord> all = installed(c);
        for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(r.id)) all.set(i, r);
        save(c, all);
        NeauxStore.log(c, "info", "skills", (on ? "enabled " : "disabled ") + r.id);
    }

    public static synchronized void remove(Context c, SkillRecord r) {
        List<SkillRecord> all = installed(c);
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id.equals(r.id)) {
                all.remove(i);
                break;
            }
        }
        save(c, all);
        deleteTree(new File(dir(c), r.id));
        NeauxStore.log(c, "info", "skills", "removed " + r.id);
    }

    private static void deleteTree(File f) {
        if (f == null) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    private static String asset(AssetManager am, String path) {
        try (InputStream in = am.open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s);
        }
        return sb.toString();
    }

    private static String join(Iterable<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(s);
        }
        return sb.toString();
    }
}
