package app.neaux.assistant;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import app.neaux.core.NeauxStore;
import app.neaux.models.DeviceProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Models on this phone (issue #63): Buddy downloads llama.cpp's official Android build and a model, and runs the model
 * itself. The engine runs on the phone's NPU (Snapdragon's Hexagon), its GPU or its CPU: Auto takes the fastest that
 * starts. The models show up as the "On this phone" service (a local one: lite mode is on for its chats), and the
 * relay starts the engine with the model a request asks for, then stops it once nothing used it for a while.
 *
 * The engine is a downloaded program: Android lets an app run one only through the system's own loader (linker64).
 * Neaux downloads the official llama.cpp Android archive directly and unpacks it into app storage; nothing is in the
 * APK. F-Droid's build has the same code, and the NPU part needs Qualcomm's SDK to build, which F-Droid doesn't have.
 */
final class OnPhone {
    /** The service's id in Providers. */
    static final String ID = "onphone";
    /** Where the engine listens (127.0.0.1 only, with a key of its own). */
    static final int PORT = 8772;
    /** The context the engine gives a chat (most models): OpenCode keeps 16k of it free for the answer. */
    static final int CONTEXT = 49152;

    /** llama.cpp's release: the Snapdragon build (CPU, Adreno GPU, Hexagon NPU), or the plain one for other phones. */
    static final String ENGINE = "b12800";
    private static final String ENGINE_URL = "https://github.com/ggml-org/llama.cpp/releases/download/" + ENGINE + "/llama-"
            + ENGINE + "-bin-android-arm64";
    private static final String SNAPDRAGON_SHA = "e836a0eca9116079a9293b222bcbc668bc8f5f8806bb878fcde5508d0da78fb8",
            PLAIN_SHA = "62ca4badf855f7ce0645f14afb4dd0902844ef40517bdef906b1d2ca96b6d138";
    private static final long SNAPDRAGON_SIZE = 71048727L, PLAIN_SIZE = 82955117L;

    /** A model Buddy offers: tested with the engine and Buddy's tools. */
    static final class Model {
        final String id, name, file, url, sha256, license, repo, noteText;
        final long size;
        /** The context it runs with: tested to start on the NPU (a bigger one can't be mapped for it from an app). */
        final int context;
        /** Its strings: what it's good for (R.string); 0 for a model picked from Hugging Face. */
        final int note;

        Model(String id, String name, String repo, String rev, String file, long size, String sha256, String license, int note,
              int context) {
            this(id, name, repo, "https://huggingface.co/" + repo + "/resolve/" + rev + "/" + file, file, size, sha256,
                    license, note, context, null);
        }

        Model(String id, String name, String repo, String url, String file, long size, String sha256, String license,
              int note, int context, String noteText) {
            this.id = id;
            this.context = context;
            this.name = name;
            this.file = file;
            this.url = url;
            this.size = size;
            this.sha256 = sha256;
            this.license = license;
            this.note = note;
            this.repo = repo;
            this.noteText = noteText;
        }

        JSONObject json() {
            JSONObject o = new JSONObject();
            try {
                o.put("id", id).put("name", name).put("repo", repo).put("url", url).put("file", file)
                        .put("size", size).put("sha256", sha256).put("license", license).put("context", context)
                        .put("noteText", noteText == null ? "" : noteText);
            } catch (Exception ignored) {
            }
            return o;
        }

        static Model from(JSONObject o) {
            return new Model(o.optString("id"), o.optString("name"), o.optString("repo"), o.optString("url"),
                    o.optString("file"), o.optLong("size"), o.optString("sha256"), o.optString("license"), 0,
                    o.optInt("context", CONTEXT), o.optString("noteText", ""));
        }
    }

    /** The first-run choice: small, quick and under 1.5 GB including the engine. */
    static final String DEFAULT_ID = "qwen2.5-0.5b";
    /** Default picks stay under this size so a phone with modest storage can still run a model. */
    static final long SMALL_LIMIT = 1536L * 1024 * 1024;

    static final Model[] MODELS = {
            new Model("qwen2.5-0.5b", "Qwen2.5 0.5B", "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
                    "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
                    "qwen2.5-0.5b-instruct-q4_k_m.gguf", 491400032L,
                    "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db", "Apache-2.0", 0, 32768,
                    "Tiny, fast default. Good for chat, summaries and simple phone tasks. Under 500 MB."),
            new Model("llama-3.2-1b", "Llama 3.2 1B", "unsloth/Llama-3.2-1B-Instruct-GGUF",
                    "https://huggingface.co/unsloth/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
                    "Llama-3.2-1B-Instruct-Q4_K_M.gguf", 807694368L,
                    "3f5a22426976ab26cfe84dba63c1d08391717abb1af893e10f1b2968d862dcc1", "Llama-3.2", 0, 32768,
                    "A step up in reasoning from the 0.5B, still under 1 GB."),
            new Model("gemma-3-1b", "Gemma 3 1B", "unsloth/gemma-3-1b-it-GGUF",
                    "https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf",
                    "gemma-3-1b-it-Q4_K_M.gguf", 806058272L,
                    "8270790f3ab69fdfe860b7b64008d9a19986d8df7e407bb018184caa08798ebd", "Gemma", 0, 32768,
                    "Small Gemma with good instruction following; under 1 GB."),
            new Model("qwen3.5-2b", "Qwen3.5 2B", "unsloth/Qwen3.5-2B-GGUF",
                    "f6d5376be1edb4d416d56da11e5397a961aca8ae", "Qwen3.5-2B-Q4_0.gguf", 1214873856L,
                    "cd70221bebaee0503e0f6717e174250cd7825aa88438b3aabec9ad55731d9bb1", "Apache-2.0",
                    R.string.onphone_note_qwen_2b, CONTEXT),
            new Model("qwen3.5-4b", "Qwen3.5 4B", "unsloth/Qwen3.5-4B-GGUF",
                    "e87f176479d0855a907a41277aca2f8ee7a09523", "Qwen3.5-4B-Q4_0.gguf", 2583221408L,
                    "298fcb5fe7a77ccc79745ae24751560c5ac56874caff4bb39b1f2055bd72b8bb", "Apache-2.0",
                    R.string.onphone_note_qwen_4b, 32768), // at 49152 its cache didn't map for the NPU
            new Model("gemma-4-e2b", "Gemma 4 E2B", "google/gemma-4-E2B-it-qat-q4_0-gguf",
                    "675cff42a74c774d6cb76f76d8eacb49b48c9b93", "gemma-4-E2B_q4_0-it.gguf", 3349516256L,
                    "fa401b55b07ee70a54c6dae3903c783a6e65064312529ea57175cb5f8dec6634", "Apache-2.0",
                    R.string.onphone_note_gemma_e2b, CONTEXT),
            new Model("gemma-4-e4b", "Gemma 4 E4B", "google/gemma-4-E4B-it-qat-q4_0-gguf",
                    "4b4a2c1d584be7264f87aac328a1bc739ce81b6c", "gemma-4-E4B_q4_0-it.gguf", 5154941280L,
                    "676c35070db6dbe52f93e9c864ee0fba4eddea94b9c875d9cb10daff453fbaee", "Apache-2.0",
                    R.string.onphone_note_gemma_e4b, CONTEXT),
    };

    /** Where it runs: the user's pick ("auto" takes the first that starts, in this order). */
    static final String[] DEVICES = {"auto", "npu", "gpu", "cpu"};

    private OnPhone() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("onphone", Context.MODE_PRIVATE);
    }

    static Model model(String id) {
        for (Model m : MODELS) if (m.id.equals(id)) return m;
        return null;
    }

    static Model model(Context c, String id) {
        for (Model m : allModels(c)) if (m.id.equals(id)) return m;
        return null;
    }

    static Model defaultModel(Context c) {
        Model m = model(c, DEFAULT_ID);
        return m != null ? m : MODELS[0];
    }

    /** The tested models, then the single-file GGUF models the user picked from Hugging Face. */
    static List<Model> allModels(Context c) {
        List<Model> out = new ArrayList<>();
        Collections.addAll(out, MODELS);
        for (Model m : extras(c)) if (model(m.id) == null) out.add(m);
        return out;
    }

    private static List<Model> extras(Context c) {
        List<Model> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("extra_models", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                Model m = Model.from(o);
                if (!m.id.isEmpty() && !m.file.isEmpty() && !m.url.isEmpty()) out.add(m);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void saveExtras(Context c, List<Model> extra) {
        JSONArray a = new JSONArray();
        for (Model m : extra) a.put(m.json());
        sp(c).edit().putString("extra_models", a.toString()).apply();
    }

    /** Adds a single-file GGUF from Hugging Face and downloads it with the engine, verified by its LFS SHA-256. */
    static String downloadExternal(Context c, String name, String repo, String url, String file, long size,
                                   String sha256, String license, int context) {
        if (file == null || !file.matches("[A-Za-z0-9._-]+\\.gguf")) return "Unsupported model file name.";
        if (sha256 == null || !sha256.matches("[0-9a-fA-F]{64}")) return "This file has no SHA-256 checksum.";
        String id = NeauxStore.slug(repo + "-" + file.replaceAll("(?i)\\.gguf$", ""));
        if (id.isEmpty()) id = "hf-model";
        Model existing = model(c, id);
        Model m = existing != null ? existing : new Model(id, name == null || name.isEmpty() ? file : name, repo, url, file,
                size, sha256, license == null ? "" : license, 0, context <= 0 ? CONTEXT : context,
                "Hugging Face · " + repo);
        String err = download(c, m);
        if (err != null) return err;
        if (existing == null) {
            List<Model> extra = extras(c);
            extra.add(m);
            saveExtras(c, extra);
        }
        sync(c);
        return null;
    }

    /** The engine folder, including the 0.2 layout when that is what is already on the phone. */
    private static File engineRoot(Context c) {
        File now = Storage.engineDir(c);
        if (new File(now, "bin/llama-server").isFile()) return now;
        File old = Storage.legacyEngineDir(c);
        if (new File(old, "bin/llama-server").isFile()) return old;
        return now;
    }

    /** The phone's memory as Android reports it (0 if it doesn't say). */
    static long ram(Context c) {
        android.app.ActivityManager am = c.getSystemService(android.app.ActivityManager.class);
        if (am == null) return 0;
        android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.totalMem;
    }

    /**
     * The model's file is more than half the phone's memory: its weights have to sit there next to Android and the
     * apps that are open, so it may not start. A rule of thumb for the lists, not a measurement: nothing is refused.
     */
    static boolean tight(Context c, Model m) {
        long ram = ram(c);
        return ram > 0 && m.size > ram / 2;
    }

    /** A Snapdragon phone: the build with the Adreno GPU and Hexagon NPU. Others get the plain build (CPU). */
    static boolean snapdragon() {
        String soc = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MANUFACTURER : "";
        return "QTI".equalsIgnoreCase(soc) || "Qualcomm".equalsIgnoreCase(soc) || Build.HARDWARE.startsWith("qcom");
    }

    static long engineSize() {
        return snapdragon() ? SNAPDRAGON_SIZE : PLAIN_SIZE;
    }

    static boolean engineReady(Context c) {
        return new File(engineRoot(c), "bin/llama-server").isFile()
                && ENGINE.equals(sp(c).getString("engine", "")) && snapdragon() == sp(c).getBoolean("engine_snapdragon", false);
    }

    static boolean downloaded(Context c, Model m) {
        return Storage.findModel(c, m.file) != null;
    }

    static List<Model> downloaded(Context c) {
        List<Model> out = new ArrayList<>();
        for (Model m : allModels(c)) if (downloaded(c, m)) out.add(m);
        return out;
    }

    /** Bytes of it on the phone so far (a download in progress: its .part file). */
    static long progress(Context c, Model m) {
        File f = Storage.findPart(c, m.file);
        return f != null && f.isFile() ? f.length() : 0;
    }

    static long engineProgress(Context c) {
        File part = new File(Storage.engineTmp(c), "engine.tgz.part");
        if (part.isFile()) return part.length();
        File full = new File(Storage.engineTmp(c), "engine.tgz");
        return full.isFile() ? full.length() : 0;
    }

    static String device(Context c) {
        return sp(c).getString("device", "auto");
    }

    static void setDevice(Context c, String d) {
        if (d.equals(device(c))) return; // (the one already picked: a chat's model keeps running)
        sp(c).edit().putString("device", d).apply();
        stopWhenIdle(); // the next request starts it there (an answer under way finishes first)
    }

    /**
     * Thinking before each answer: off unless the user turns it on. llama.cpp's own default ("auto") turns it on for
     * any model whose template can think, though Qwen3.5 2B is made to answer without: thinking, a small model took
     * 20-30 s a step and went in circles on a chat's title; without, 1-2 s and the same tool calls (Gemma 4 E2B chose
     * a little worse without it: one of three steps took the long way).
     */
    static boolean think(Context c) {
        return sp(c).getBoolean("think", false);
    }

    static void setThink(Context c, boolean on) {
        if (on == think(c)) return;
        sp(c).edit().putBoolean("think", on).apply();
        stopWhenIdle(); // the next request starts it that way
    }

    /** Where it ran last ("npu", "gpu", "cpu"), or "" before its first start. */
    static String ranOn(Context c) {
        return sp(c).getString("ran_on", "");
    }

    // ------------------------------------------------------------------ downloads

    /** Downloads and the engine each have a lock of their own: the screen never waits behind either. */
    private static final Object DOWNLOADS = new Object(), ENGINE_LOCK = new Object();

    /** Fetches the engine if it's missing or another version; null when it's there. */
    static String getEngine(Context c) {
        synchronized (DOWNLOADS) {
            return getEngine0(c);
        }
    }

    private static String getEngine0(Context c) {
        if (engineReady(c)) return null;
        boolean sd = snapdragon();
        File tmp = Storage.engineTmp(c);
        if (!tmp.isDirectory() && !tmp.mkdirs()) return "Could not create the engine folder.";
        File tgz = new File(tmp, "engine.tgz");
        long free = Storage.freeBytes(Storage.engineDir(c));
        long need = engineSize() * 2 + (128L << 20);
        if (free > 0 && free < need) {
            return "Not enough free storage for llama.cpp: " + DeviceProfile.bytes(need) + " needed, "
                    + DeviceProfile.bytes(free) + " free.";
        }
        String url = ENGINE_URL + (sd ? "-snapdragon" : "") + ".tar.gz";
        String err = fetch(c, url, sd ? SNAPDRAGON_SHA : PLAIN_SHA, tgz, engineSize(), false);
        if (err != null) return err;
        try {
            installEngine(c, tgz);
        } catch (Exception e) {
            return "Could not unpack llama.cpp: " + e.getMessage();
        }
        if (!engineReady(c)) return "llama.cpp didn't unpack correctly.";
        sp(c).edit().putString("engine", ENGINE).putBoolean("engine_snapdragon", sd).apply();
        return null;
    }

    /** Fetches the engine (if needed) and the model at the same time; null when both are there. */
    static String download(Context c, Model m) {
        final String[] modelErr = {null};
        Thread model = new Thread(() -> modelErr[0] = downloadModel(c, m), "onphone-model");
        model.start();
        String engineErr = getEngine(c);
        try {
            model.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Download interrupted.";
        }
        if (engineErr != null) return engineErr;
        if (modelErr[0] != null) return modelErr[0];
        sync(c);
        return null;
    }

    /**
     * Fetches a model into the chosen model folder with resume and SHA-256 checking. Hugging Face's token, when one is
     * saved, stays in Android: it is sent as a request header and never written into Neaux's Linux.
     */
    private static String downloadModel(Context c, Model m) {
        if (Storage.findModel(c, m.file) != null) return null;
        File part = Storage.findPart(c, m.file);
        File target = part != null ? new File(part.getParentFile(), m.file) : Storage.modelFile(c, m.file);
        File models = target.getParentFile();
        if (models == null || (!models.isDirectory() && !models.mkdirs()))
            return "Could not create the models folder.";
        long free = Storage.freeBytes(models);
        long need = m.size > 0 ? m.size : 0;
        long have = part != null && part.isFile() ? part.length() : 0;
        long remaining = Math.max(0, need - have);
        if (free > 0 && need > 0 && free < remaining + (128L << 20)) {
            return "Not enough free storage: " + DeviceProfile.bytes(need) + " needed, "
                    + DeviceProfile.bytes(free) + " free.";
        }
        return fetch(c, m.url, m.sha256, target, m.size, true);
    }

    /** Resumable download with optional Hugging Face auth; the .part file stays on failure so a retry continues. */
    private static String fetch(Context c, String url, String sha, File target, long size, boolean hf) {
        File part = new File(target.getPath() + ".part");
        if (target.isFile()) {
            if (sha == null || sha.trim().isEmpty()) return null;
            try {
                if (sha256(target).equalsIgnoreCase(sha.trim())) return null;
            } catch (Exception ignored) {
            }
            //noinspection ResultOfMethodCallIgnored
            target.delete();
        }
        long have = part.isFile() ? part.length() : 0;
        if (size > 0 && have > size) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            have = 0;
        }
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(20000);
            con.setReadTimeout(60000);
            con.setInstanceFollowRedirects(true);
            con.setRequestProperty("User-Agent", "Neaux/0.3.0 (Android model library)");
            con.setRequestProperty("Accept", "application/octet-stream");
            if (hf) {
                String token = Secrets.get(c, "hf_token");
                if (token != null && !token.trim().isEmpty()) {
                    con.setRequestProperty("Authorization", "Bearer " + token.trim());
                }
            }
            if (have > 0) con.setRequestProperty("Range", "bytes=" + have + "-");
            int code = con.getResponseCode();
            if (code == 416) {
                if (sha != null && !sha.trim().isEmpty() && part.isFile()
                        && sha256(part).equalsIgnoreCase(sha.trim())) {
                    if (part.renameTo(target)) return null;
                }
                //noinspection ResultOfMethodCallIgnored
                part.delete();
                return "The partial download could not be resumed. Try again.";
            }
            if (code != 200 && code != 206) {
                String detail = readError(con);
                return "HTTP " + code + (detail.isEmpty() ? "" : " · " + detail);
            }
            if (code == 200 && have > 0) { // server ignored Range: start over rather than append a second copy
                //noinspection ResultOfMethodCallIgnored
                part.delete();
                have = 0;
            }
            try (InputStream in = con.getInputStream();
                 OutputStream out = new FileOutputStream(part, have > 0)) {
                byte[] buf = new byte[256 * 1024];
                long total = have;
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cancelled) return "Cancelled.";
                    total += n;
                    if (size > 0 && total > size + (8L << 20)) {
                        //noinspection ResultOfMethodCallIgnored
                        part.delete();
                        return "The server sent more data than the file's listed size.";
                    }
                    out.write(buf, 0, n);
                }
            }
            if (sha != null && !sha.trim().isEmpty()) {
                String sum = sha256(part);
                if (!sum.equalsIgnoreCase(sha.trim())) {
                    //noinspection ResultOfMethodCallIgnored
                    part.delete();
                    return "The download didn't match its SHA-256 checksum. Try again.";
                }
            }
            if (!part.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                part.delete();
                return "Could not put the model in place.";
            }
            return null;
        } catch (Exception e) {
            return String.valueOf(e.getMessage());
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** Unpacks llama.cpp into internal storage: bin/llama-server and the shared libraries it loads. */
    private static void installEngine(Context c, File tgz) throws Exception {
        File base = Storage.engineDir(c);
        File staging = new File(base.getParentFile(), "engine.staging");
        Linux.deleteTree(staging);
        if (!staging.mkdirs()) throw new Exception("Could not create the engine staging folder.");
        try (InputStream in = new GZIPInputStream(new BufferedInputStream(new FileInputStream(tgz)))) {
            Linux.untar(in, staging);
        }
        File server = find(staging, "llama-server");
        if (server == null) throw new Exception("The archive has no llama-server.");
        File bin = new File(staging, "bin");
        File lib = new File(staging, "lib");
        bin.mkdirs();
        lib.mkdirs();
        copy(server, new File(bin, "llama-server"));
        File libSrc = new File(server.getParentFile().getParentFile(), "lib");
        if (!libSrc.isDirectory()) libSrc = server.getParentFile();
        Set<String> names = new HashSet<>();
        copyLibs(libSrc, lib, names);
        if (!new File(lib, "libllama.so").isFile()) throw new Exception("The archive has no libllama.so.");
        if (!new File(bin, "llama-server").setExecutable(true)) throw new Exception("Could not make llama-server runnable.");
        for (File f : staging.listFiles()) {
            if (!"bin".equals(f.getName()) && !"lib".equals(f.getName())) Linux.deleteTree(f);
        }
        Linux.deleteTree(base);
        if (!staging.renameTo(base)) throw new Exception("Could not put the engine in place.");
        //noinspection ResultOfMethodCallIgnored
        tgz.delete();
    }

    private static File find(File dir, String name) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile() && f.getName().equals(name)) return f;
            if (f.isDirectory()) {
                File found = find(f, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void copyLibs(File dir, File out, Set<String> seen) throws Exception {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                copyLibs(f, out, seen);
            } else if (f.getName().endsWith(".so")) {
                String n = f.getName();
                if (n.endsWith("-impl.so") && !"libllama-server-impl.so".equals(n)) continue;
                if (seen.add(n)) copy(f, new File(out, n));
            }
        }
    }

    private static void copy(File src, File dst) throws Exception {
        if (src.getCanonicalFile().equals(dst.getCanonicalFile())) return;
        try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[256 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private static String readError(HttpURLConnection con) {
        try (InputStream in = con.getErrorStream()) {
            if (in == null) return "";
            byte[] b = new byte[512];
            int n = in.read(b);
            return n <= 0 ? "" : new String(b, 0, n, java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static String sha256(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[256 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest()) hex.append(String.format(Locale.ROOT, "%02x", b));
        return hex.toString();
    }

    /** Set when the user cancels a download: its end isn't shown as a failure. */
    static volatile boolean cancelled;

    /**
     * Stops the screen's download (in the background: it waits on Buddy's Linux). The model's only, unless the
     * engine is what it's fetching now: a chat may be fetching the engine too (ensure), and keeps it.
     */
    static void cancel(Context c) {
        cancelled = true;
    }

    static void delete(Context c, Model m) {
        if (m.id.equals(running)) stopWhenIdle();
        //noinspection ResultOfMethodCallIgnored
        for (File root : Storage.modelRoots(c)) {
            //noinspection ResultOfMethodCallIgnored
            new File(root, m.file).delete();
            //noinspection ResultOfMethodCallIgnored
            new File(root, m.file + ".part").delete();
        }
        List<Model> extra = extras(c);
        for (int i = extra.size() - 1; i >= 0; i--) if (extra.get(i).id.equals(m.id)) extra.remove(i);
        saveExtras(c, extra);
        sync(c);
    }

    /**
     * The "On this phone" service, as the models on the phone are: there while there's one, with a key only Buddy
     * knows (another app on the phone can reach 127.0.0.1 too). Its models don't come from asking the server, which
     * runs only while a chat uses it (see Providers.refresh).
     */
    static synchronized void sync(Context c) {
        try {
            List<Model> have = downloaded(c);
            Providers.P p = Providers.find(ID);
            if (have.isEmpty()) {
                if (p != null) Providers.remove(c, ID);
                return;
            }
            JSONArray models = new JSONArray();
            for (Model m : have) {
                models.put(new JSONObject().put("id", m.id).put("name", m.name).put("window", m.context)
                        .put("efforts", new JSONArray()));
            }
            synchronized (Providers.class) { // (as Providers itself changes them: the relay reads them meanwhile)
                if (p == null) p = new Providers.P(ID);
                p.name = c.getString(R.string.onphone_service);
                p.openai = "http://127.0.0.1:" + PORT + "/v1";
                p.anthropic = "";
                p.models = models;
            }
            String key = Secrets.get(c, Providers.secretName(ID));
            if (key == null || key.isEmpty()) {
                byte[] b = new byte[24];
                new java.security.SecureRandom().nextBytes(b);
                key = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
            }
            Providers.save(c, p, key);
        } catch (Exception e) {
            android.util.Log.w("Buddy", "onphone sync", e);
        }
    }

    // ------------------------------------------------------------------ heat

    /** Android's own reading: severe and up is where it starts closing apps to cool the phone down. */
    static boolean tooHot(Context c) {
        android.os.PowerManager pm = c.getSystemService(android.os.PowerManager.class);
        return pm != null && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_SEVERE;
    }

    private static boolean watching;

    /** While the engine runs: stopped as soon as the phone gets too hot (a chat then says why on its next step). */
    private static synchronized void watchHeat(Context c) {
        if (watching) return;
        android.os.PowerManager pm = c.getSystemService(android.os.PowerManager.class);
        if (pm == null) return;
        watching = true;
        pm.addThermalStatusListener(c.getMainExecutor(), status -> {
            if (status >= android.os.PowerManager.THERMAL_STATUS_SEVERE && proc != null) stopLater(); // (at once)
        });
    }

    // ------------------------------------------------------------------ the engine

    private static Process proc;
    private static volatile String running = "";
    private static volatile long lastUsed;
    /** Requests going through the relay now: the engine isn't idle while one is answered. */
    private static final java.util.concurrent.atomic.AtomicInteger inFlight = new java.util.concurrent.atomic.AtomicInteger();
    private static final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    /** Stopped this long after its last request: it holds GBs of memory. */
    private static final long IDLE_MS = 10 * 60_000;
    private static final Runnable idleStop = () -> new Thread(() -> {
        synchronized (ENGINE_LOCK) { // (checked again here: a request may have begun meanwhile)
            if (inFlight.get() == 0 && android.os.SystemClock.elapsedRealtime() - lastUsed >= IDLE_MS) stop();
        }
    }, "onphone-idle").start();

    /** The idle stop counts from now. */
    static void touch() {
        lastUsed = android.os.SystemClock.elapsedRealtime();
        main.removeCallbacks(idleStop);
        main.postDelayed(idleStop, IDLE_MS + 1000);
    }

    private static final ThreadLocal<Boolean> BEGUN = new ThreadLocal<>();

    /** A request the engine answers starts (see ensure); endIfBegun() when its answer is through (see Relay). */
    private static void begin() {
        inFlight.incrementAndGet();
        BEGUN.set(true);
        touch();
    }

    static void endIfBegun() {
        if (!Boolean.TRUE.equals(BEGUN.get())) return;
        BEGUN.remove();
        inFlight.decrementAndGet();
        touch();
    }

    static void stop() {
        synchronized (ENGINE_LOCK) {
            if (proc != null) {
                proc.destroy();
                try {
                    if (!proc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) proc.destroyForcibly();
                } catch (InterruptedException ignored) {
                }
            }
            proc = null;
            running = "";
        }
    }

    /** stop(), off the caller's thread (the main thread mustn't wait while a model is being started). */
    static void stopLater() {
        new Thread(OnPhone::stop, "onphone-stop").start();
    }

    /** stop() once no answer is under way (up to 15 minutes), off the caller's thread. */
    static void stopWhenIdle() {
        new Thread(() -> {
            while (true) {
                waitIdle(0);
                synchronized (ENGINE_LOCK) { // (a request that began meanwhile finishes first)
                    if (inFlight.get() == 0) {
                        stop();
                        return;
                    }
                }
            }
        }, "onphone-stop").start();
    }

    /** Waits until at most `others` requests are in flight (15 minutes at most: a local answer's own limit). */
    private static void waitIdle(int others) {
        long by = android.os.SystemClock.elapsedRealtime() + 15 * 60_000;
        while (inFlight.get() > others && android.os.SystemClock.elapsedRealtime() < by) {
            try {
                Thread.sleep(250);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /**
     * Engines left from an earlier Buddy process (killed by Android, or updated) hold GBs and the port, and answer
     * health checks: they're found by their command line (this app's own processes) and ended.
     */
    static void killOrphans() {
        synchronized (ENGINE_LOCK) {
            killOrphans0();
        }
    }

    private static void killOrphans0() {
        File[] procs = new File("/proc").listFiles();
        if (procs == null) return;
        int me = android.os.Process.myPid();
        int own = proc != null && proc.isAlive() ? pidOf(proc) : 0;
        if (own == -1) return; // our own engine runs and can't be told apart: none is killed
        for (File p : procs) {
            if (!p.getName().matches("\\d+")) continue;
            int pid = Integer.parseInt(p.getName());
            if (pid == me || pid == own) continue;
            try {
                byte[] b = java.nio.file.Files.readAllBytes(new File(p, "cmdline").toPath());
                String cmd = new String(b, java.nio.charset.StandardCharsets.UTF_8).replace('\0', ' ');
                if (cmd.contains("llama-server") && cmd.contains("--port " + PORT + " ")) android.os.Process.killProcess(pid);
            } catch (Exception ignored) { // another app's process, or gone
            }
        }
    }

    private static int pidOf(Process p) {
        try {
            java.lang.reflect.Field f = p.getClass().getDeclaredField("pid");
            f.setAccessible(true);
            return f.getInt(p);
        } catch (Exception e) {
            return -1;
        }
    }

    /**
     * The engine running with this model (started, or restarted with it): null when it's ready, else why not. Called
     * by the relay before a request goes on, so it may take a minute (a few GB are read from storage).
     */
    /**
     * As below; when it's ready the request counts as one the engine is answering (begin), from inside the lock: an
     * idle stop or a model swap can't come in between. The caller then calls endIfBegun() when its answer is through.
     */
    static String ensure(Context c, String modelId) {
        synchronized (ENGINE_LOCK) {
            String err = ensure0(c, modelId);
            if (err == null) begin();
            return err;
        }
    }

    private static String ensure0(Context c, String modelId) {
        touch();
        watchHeat(c);
        if (tooHot(c)) { // a model works the chip hard: Android closes apps once the phone gets too hot
            stop();
            return c.getString(R.string.onphone_too_hot);
        }
        Model m = model(c, modelId);
        if (m == null) return "No model \"" + modelId + "\" on this phone.";
        if (!downloaded(c, m)) return m.name + " isn't downloaded. Download it again in Buddy's Settings → Models on this phone.";
        // running with it: used as it is (a health check can be slow while it answers another request)
        if (proc != null && proc.isAlive() && m.id.equals(running)) return null;
        // another model is answering another chat: that answer finishes first (requests waiting for this lock
        // haven't begun, so they don't count)
        if (proc != null && proc.isAlive()) waitIdle(0);
        stop();
        killOrphans();
        if (!engineReady(c)) { // missing, or another version than this Buddy's: fetched now
            String err = getEngine(c);
            if (err != null) return "The engine couldn't be downloaded: " + err;
        }
        String pick = snapdragon() ? device(c) : "cpu"; // the plain build has the CPU only
        List<String> order = new ArrayList<>();
        if (!"auto".equals(pick)) order.add(pick);
        else {
            String last = ranOn(c); // where it worked last time first
            if (!last.isEmpty()) order.add(last);
            for (String d : new String[]{"npu", "gpu", "cpu"}) if (!order.contains(d)) order.add(d);
        }
        StringBuilder why = new StringBuilder();
        for (String d : order) {
            if (!snapdragon() && !"cpu".equals(d)) continue; // the plain build has the CPU only
            String err = start(c, m, d);
            if (err == null) {
                sp(c).edit().putString("ran_on", d).apply();
                return null;
            }
            why.append(why.length() > 0 ? "\n" : "").append(d.toUpperCase(java.util.Locale.ROOT)).append(": ").append(err);
        }
        return "The model didn't start on this phone.\n" + why;
    }

    private static final String[] DEV = {"npu", "HTP0", "gpu", "GPUOpenCL", "cpu", "none"};

    private static String start(Context c, Model m, String device) {
        File engine = engineRoot(c);
        File model = Storage.findModel(c, m.file);
        if (model == null) return m.name + " isn't downloaded.";
        String dev = "none";
        for (int i = 0; i < DEV.length; i += 2) if (DEV[i].equals(device)) dev = DEV[i + 1];
        List<String> cmd = new ArrayList<>();
        cmd.add("/system/bin/linker64"); // Android runs a downloaded program only through its own loader
        cmd.add(new File(engine, "bin/llama-server").getAbsolutePath());
        String[] args = {"-m", model.getAbsolutePath(), "--host", "127.0.0.1",
                "--port", String.valueOf(PORT), "--jinja", "-c", String.valueOf(m.context), "-np", "1",
                "-dev", dev, "-ngl", "none".equals(dev) ? "0" : "99", "--alias", m.id, "--no-webui",
                // small models can think in circles (Qwen3.5 2B spent 7 minutes on a chat's title): capped, and since
                // the engine answers one request at a time, the chat's own request no longer waits behind it
                "--reasoning", think(c) ? "on" : "off",
                "--reasoning-budget", "512", "--reasoning-budget-message", " Enough thinking: answer now."};
        for (String a : args) cmd.add(a);
        // run from its library folder: the plain build (phones without Snapdragon) loads its CPU code from the
        // program's folder or the current one, and through linker64 the program's folder is /system/bin (issue #67:
        // "no backends are loaded" on a Pixel)
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true).directory(new File(engine, "lib"));
        String lib = new File(engine, "lib").getAbsolutePath();
        // /vendor/lib64 has the GPU's and the NPU's libraries (libOpenCL, libcdsprpc). The system's own folder comes
        // before it: some phones keep an older libc++.so in /vendor/lib64, and with that folder first the system's
        // liblog.so got it and the engine didn't start on any chip ("cannot locate symbol … referenced by
        // /system/lib64/liblog.so", a realme on Android 17: issue #108)
        pb.environment().put("LD_LIBRARY_PATH", lib + ":/system/lib64:/vendor/lib64");
        pb.environment().put("ADSP_LIBRARY_PATH", lib); // the NPU's half, which it loads from here
        pb.environment().put("GGML_HEXAGON_HOSTBUF", "0"); // else an app can't map the model for the NPU
        // the NPU's default is "burst" (top clocks, its own slowing down off): for benchmarks. A chat runs for minutes,
        // on a phone that's maybe charging: a mode that may slow down as the chip warms (a phone got too hot with burst)
        pb.environment().put("GGML_HEXAGON_POWER_MODE", "sustained_high_performance");
        pb.environment().put("LLAMA_API_KEY", Secrets.get(c, Providers.secretName(ID)));
        File log = new File(c.getCacheDir(), "onphone.log");
        pb.redirectOutput(log);
        try {
            proc = pb.start();
            proc.getOutputStream().close();
        } catch (Exception e) {
            proc = null;
            return String.valueOf(e.getMessage());
        }
        long by = android.os.SystemClock.elapsedRealtime() + 180_000;
        while (android.os.SystemClock.elapsedRealtime() < by) {
            if (!proc.isAlive()) {
                proc = null;
                return tail(log);
            }
            if (healthy() && proc.isAlive()) { // (a 200 from another engine on the port doesn't count)
                running = m.id;
                return null;
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                break;
            }
        }
        stop();
        return "It didn't get ready in 3 minutes.";
    }

    private static boolean healthy() {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL("http://127.0.0.1:" + PORT + "/health").openConnection();
            con.setConnectTimeout(1000);
            con.setReadTimeout(2000);
            return con.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** The end of the engine's log: why it stopped. */
    private static String tail(File log) {
        try {
            byte[] b = java.nio.file.Files.readAllBytes(log.toPath());
            String s = new String(b, java.nio.charset.StandardCharsets.UTF_8).trim();
            String[] lines = s.split("\n");
            StringBuilder out = new StringBuilder();
            for (int i = Math.max(0, lines.length - 3); i < lines.length; i++) out.append(lines[i].trim()).append(' ');
            return out.toString().trim();
        } catch (Exception e) {
            return "it stopped";
        }
    }
}
