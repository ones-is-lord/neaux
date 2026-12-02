package app.neaux.assistant;

import android.content.Context;
import android.os.StatFs;

import java.io.File;

/** Disk space from a path that always exists, so an uncreated Linux root doesn't report zero bytes free. */
final class Storage {
    private Storage() {
    }

    static long freeBytes(Context c) {
        return freeBytes(c.getFilesDir());
    }

    static long freeBytes(File path) {
        File f = path;
        while (f != null && !f.exists()) f = f.getParentFile();
        if (f == null) return 0;
        try {
            return new StatFs(f.getAbsolutePath()).getAvailableBytes();
        } catch (Exception e) {
            return f.getUsableSpace();
        }
    }
}
