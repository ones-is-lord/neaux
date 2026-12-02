package app.neaux.assistant;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background setup gateways. The model engine and the Linux backend are downloaded without making the user walk
 * through another screen, and the browser MCP is enabled once the backend exists. Large downloads wait for an
 * unmetered network; the manual buttons in the model library still work on mobile data.
 */
final class Dependencies {
    private static final AtomicBoolean ENGINE = new AtomicBoolean();
    private static final AtomicBoolean BACKEND = new AtomicBoolean();
    private static volatile String engineError = "", backendError = "";

    private Dependencies() {
    }

    static void ensureAll(Context c) {
        if (!Prefs.onboarded(c)) return;
        ensureBackend(c);
        if (Prefs.localSetup(c) || !OnPhone.downloaded(c).isEmpty()) ensureEngine(c);
        ensureMcp(c);
    }

    /** Downloads llama.cpp in the background when it is missing. */
    static void ensureEngine(Context c) {
        if (OnPhone.engineReady(c) || !ENGINE.compareAndSet(false, true)) return;
        if (!unmetered(c)) {
            ENGINE.set(false);
            return;
        }
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            engineError = "";
            OnPhone.cancelled = false;
            String err = OnPhone.getEngine(app);
            if (err != null) engineError = err;
            ENGINE.set(false);
        }, "neaux-engine-auto").start();
    }

    /** Downloads Alpine in the background after onboarding if the user skipped it. */
    static void ensureBackend(Context c) {
        if (Linux.installed(c) || !BACKEND.compareAndSet(false, true)) return;
        if (!unmetered(c)) {
            BACKEND.set(false);
            return;
        }
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            backendError = "";
            try {
                Linux.install(app);
            } catch (Exception e) {
                backendError = String.valueOf(e.getMessage());
            }
            BACKEND.set(false);
            if (Linux.installed(app)) ensureMcp(app);
        }, "neaux-backend-auto").start();
    }

    /** Enables the built-in browser MCP and installs Chromium when the backend is ready. */
    static void ensureMcp(Context c) {
        if (!Prefs.onboarded(c)) return;
        if (!Prefs.browserChosen(c)) Prefs.setBrowser(c, true);
        McpServers.rewrite(c);
        if (Linux.installed(c) && !Browser.installed(c) && unmetered(c)) Browser.install(c);
    }

    static boolean engineBusy() {
        return ENGINE.get();
    }

    static boolean backendBusy() {
        return BACKEND.get();
    }

    static String engineError() {
        return engineError;
    }

    static String backendError() {
        return backendError;
    }

    private static boolean unmetered(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (cm == null) return true;
        Network n = cm.getActiveNetwork();
        NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
        return caps == null || caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    }
}
