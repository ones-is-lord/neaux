package app.neaux.models;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Reads the GGUF header and metadata key/value pairs without loading tensor data. */
public final class GgufMetadata {
    private static final int MAX_KEYS = 20000;
    private static final int MAX_STRING = 4096;

    public int version;
    public long tensorCount;
    public long metadataCount;
    public final JSONObject values = new JSONObject();
    public String error = "";

    private GgufMetadata() {
    }

    public static GgufMetadata read(File f) {
        GgufMetadata g = new GgufMetadata();
        try (InputStream in = new BufferedInputStream(new FileInputStream(f), 1 << 16)) {
            byte[] magic = new byte[4];
            readFully(in, magic);
            if (magic[0] != 'G' || magic[1] != 'G' || magic[2] != 'U' || magic[3] != 'F') {
                g.error = "not a GGUF file";
                return g;
            }
            g.version = (int) u32(in);
            g.tensorCount = u64(in);
            g.metadataCount = u64(in);
            long keys = Math.min(g.metadataCount, MAX_KEYS);
            for (long i = 0; i < keys; i++) {
                String key = str(in);
                int type = (int) u32(in);
                Object value = value(in, type, 0);
                if (key != null && value != null) {
                    try {
                        g.values.put(key, value);
                    } catch (Exception ignored) {
                    }
                }
            }
        } catch (EOFException e) {
            g.error = "truncated header";
        } catch (Exception e) {
            g.error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }
        return g;
    }

    private static Object value(InputStream in, int type, int depth) throws IOException {
        switch (type) {
            case 0: return (long) u8(in);
            case 1: return (long) (byte) u8(in);
            case 2: return u16(in);
            case 3: return (long) (short) u16(in);
            case 4: return u32(in);
            case 5: return (long) (int) u32(in);
            case 6: return Float.intBitsToFloat((int) u32(in));
            case 7: return u8(in) != 0;
            case 8: return str(in);
            case 9: {
                if (depth > 0) { // nested arrays are not used by GGUF: skip safely
                    skipArray(in);
                    return null;
                }
                int elem = (int) u32(in);
                long count = u64(in);
                if (elem == 8) {
                    // Keep a small sample of string arrays (tokens are huge); skip the rest.
                    int keep = (int) Math.min(count, 8);
                    for (int i = 0; i < keep; i++) str(in);
                    for (long i = keep; i < count; i++) str(in);
                    return "[array of " + count + " strings]";
                }
                long size = elemSize(elem);
                if (size > 0) {
                    skip(in, size * count);
                    return "[array of " + count + "]";
                }
                for (long i = 0; i < count; i++) value(in, elem, depth + 1);
                return "[array of " + count + "]";
            }
            case 10: return u64(in);
            case 11: return u64(in);
            case 12: return Double.longBitsToDouble(u64(in));
            default: throw new IOException("unknown GGUF value type " + type);
        }
    }

    private static long elemSize(int type) {
        switch (type) {
            case 0: case 1: case 7: return 1;
            case 2: case 3: return 2;
            case 4: case 5: case 6: return 4;
            case 10: case 11: case 12: return 8;
            default: return -1;
        }
    }

    private static void skipArray(InputStream in) throws IOException {
        int elem = (int) u32(in);
        long count = u64(in);
        long size = elemSize(elem);
        if (size > 0) skip(in, size * count);
    }

    private static String str(InputStream in) throws IOException {
        long len = u64(in);
        if (len < 0 || len > (64 << 20)) throw new IOException("bad string length " + len);
        byte[] b = new byte[(int) Math.min(len, MAX_STRING)];
        readFully(in, b);
        if (len > b.length) skip(in, len - b.length);
        return new String(b, StandardCharsets.UTF_8);
    }

    private static void readFully(InputStream in, byte[] b) throws IOException {
        int off = 0;
        while (off < b.length) {
            int n = in.read(b, off, b.length - off);
            if (n < 0) throw new EOFException();
            off += n;
        }
    }

    private static void skip(InputStream in, long n) throws IOException {
        while (n > 0) {
            long k = in.skip(n);
            if (k <= 0) {
                if (in.read() < 0) throw new EOFException();
                k = 1;
            }
            n -= k;
        }
    }

    private static int u8(InputStream in) throws IOException {
        int b = in.read();
        if (b < 0) throw new EOFException();
        return b;
    }

    private static long u16(InputStream in) throws IOException {
        return u8(in) | ((long) u8(in) << 8);
    }

    private static long u32(InputStream in) throws IOException {
        return u8(in) | ((long) u8(in) << 8) | ((long) u8(in) << 16) | ((long) u8(in) << 24);
    }

    private static long u64(InputStream in) throws IOException {
        long v = 0;
        for (int i = 0; i < 8; i++) v |= ((long) u8(in)) << (8 * i);
        return v;
    }

    public String string(String key) {
        return values.optString(key, "");
    }

    public long number(String key, long fallback) {
        return values.optLong(key, fallback);
    }

    /** A short, human-readable architecture + quantization label. */
    public String summary() {
        String arch = string("general.architecture");
        String quant = quantName(number("general.file_type", -1));
        String name = string("general.name");
        StringBuilder sb = new StringBuilder();
        if (!arch.isEmpty()) sb.append(arch);
        if (!quant.isEmpty()) sb.append(sb.length() > 0 ? " · " : "").append(quant);
        if (!name.isEmpty()) sb.append(sb.length() > 0 ? " · " : "").append(name);
        return sb.length() == 0 ? "GGUF" : sb.toString();
    }

    public static String quantName(long fileType) {
        switch ((int) fileType) {
            case 0: return "F32";
            case 1: return "F16";
            case 2: return "Q4_0";
            case 3: return "Q4_1";
            case 7: return "Q8_0";
            case 8: return "Q5_0";
            case 9: return "Q5_1";
            case 10: return "Q2_K";
            case 11: return "Q3_K_S";
            case 12: return "Q3_K_M";
            case 13: return "Q3_K_L";
            case 14: return "Q4_K_S";
            case 15: return "Q4_K_M";
            case 16: return "Q5_K_S";
            case 17: return "Q5_K_M";
            case 18: return "Q6_K";
            case 19: return "IQ2_XXS";
            case 20: return "IQ2_XS";
            case 21: return "IQ3_XXS";
            case 22: return "IQ1_S";
            case 23: return "IQ4_NL";
            case 24: return "IQ3_S";
            case 25: return "IQ2_S";
            case 26: return "IQ4_XS";
            case 27: return "IQ1_M";
            case 28: return "BF16";
            default: return fileType < 0 ? "" : "type " + fileType;
        }
    }

    public static String formatBytes(long b) {
        if (b < 1024) return b + " B";
        double kb = b / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        return String.format(Locale.ROOT, "%.2f GB", mb / 1024.0);
    }
}
