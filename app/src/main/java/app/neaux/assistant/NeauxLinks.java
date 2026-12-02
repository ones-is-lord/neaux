package app.neaux.assistant;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Tokens for the model and agent services Neaux links to, kept in Android's encrypted Secrets store. */
final class NeauxLinks {
    static final String HF_TOKEN = "hf_token";
    static final String OPENHANDS_TOKEN = "openhands_token";
    static final String HF_TOKENS_PAGE = "https://huggingface.co/settings/tokens";
    static final String OPENHANDS_KEYS_PAGE = "https://app.all-hands.dev/settings/api-keys";

    private NeauxLinks() {
    }

    static String hfToken(Context c) {
        return Secrets.get(c, HF_TOKEN);
    }

    static String openHandsToken(Context c) {
        return Secrets.get(c, OPENHANDS_TOKEN);
    }

    static boolean hasHf(Context c) {
        String t = hfToken(c);
        return t != null && !t.trim().isEmpty();
    }

    static boolean hasOpenHands(Context c) {
        String t = openHandsToken(c);
        return t != null && !t.trim().isEmpty();
    }

    static void saveHf(Context c, String token) throws Exception {
        Secrets.put(c, HF_TOKEN, token.trim());
    }

    static void saveOpenHands(Context c, String token) throws Exception {
        Secrets.put(c, OPENHANDS_TOKEN, token.trim());
    }

    static void clearHf(Context c) {
        Secrets.remove(c, HF_TOKEN);
    }

    static void clearOpenHands(Context c) {
        Secrets.remove(c, OPENHANDS_TOKEN);
    }

    /** The Hugging Face account name, or throws with the service's own reason. */
    static String verifyHf(String token) throws Exception {
        JSONObject o = new JSONObject(get("https://huggingface.co/api/whoami-v2", token));
        String name = o.optString("name", "");
        if (name.isEmpty()) name = o.optString("fullname", "");
        return name.isEmpty() ? "linked" : name;
    }

    /** Checks an OpenHands Cloud key by asking for the first page of the user's conversations. */
    static String verifyOpenHands(String token) throws Exception {
        String body = get("https://app.all-hands.dev/api/v1/app-conversations?limit=1", token);
        JSONObject o = new JSONObject(body);
        return o.has("results") || o.has("items") ? "linked" : "linked";
    }

    static void open(Context c, String url) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    private static String get(String url, String token) throws Exception {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(20000);
            con.setReadTimeout(30000);
            con.setRequestProperty("Accept", "application/json");
            con.setRequestProperty("User-Agent", "Neaux/0.1.1 (Android setup)");
            con.setRequestProperty("Authorization", "Bearer " + token.trim());
            int code = con.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? con.getInputStream() : con.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0 && out.size() < 1_000_000) out.write(buf, 0, n);
            }
            String text = out.toString("UTF-8");
            if (code < 200 || code >= 300) {
                String detail = text.trim();
                if (detail.length() > 240) detail = detail.substring(0, 240);
                throw new Exception("HTTP " + code + (detail.isEmpty() ? "" : " · " + detail));
            }
            return text;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
