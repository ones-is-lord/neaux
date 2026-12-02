package app.neaux.assistant;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.models.GgufMetadata;
import app.neaux.models.ModelCatalog;
import app.neaux.models.ModelRecord;
import app.neaux.ui.NeauxTheme;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.List;

import static app.neaux.assistant.Ui.*;

/** Local model library: GGUF import, metadata, SHA-256 and a runability estimate. */
public class NeauxModelsActivity extends Screen {
    private static final int PICK = 61;
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.apply(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.addView(topBar(), full());
        ScrollView sv = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 16), dp(this, 8), dp(this, 16), dp(this, 40));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(protect(insets(root)));
    }

    private View topBar() {
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NeauxTheme.SURFACE);
        top.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        Button back = outlinedButton(this, "‹ BACK", NeauxTheme.PRIMARY);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView t = NeauxTheme.label(this, "MODEL LIBRARY", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
        Button live = outlinedButton(this, "HUGGING FACE", NeauxTheme.SECONDARY);
        live.setOnClickListener(v -> startActivity(new Intent(this, NeauxModelLibraryActivity.class)));
        top.addView(live);
        Button diag = outlinedButton(this, "DIAG", NeauxTheme.PRIMARY);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(dp(this, 4));
        diag.setOnClickListener(v -> startActivity(new Intent(this, NeauxDiagnosticsActivity.class)));
        top.addView(diag, dlp);
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        body.removeAllViews();
        body.addView(NeauxTheme.mono(this,
                "Import a GGUF file. Neaux copies it into app storage, reads its header, hashes it and estimates whether "
                        + "this phone can run it. Import does not load or run the model.", 11, NeauxTheme.MUTED), full());
        Button imp = button(this, "IMPORT GGUF", true);
        imp.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK));
        body.addView(imp, gap(10));

        List<ModelRecord> all = ModelCatalog.all(this);
        if (all.isEmpty()) {
            body.addView(NeauxTheme.mono(this, "No models yet.", 13, NeauxTheme.TEXT2), gap(16));
            return;
        }
        body.addView(section("IMPORTED · " + all.size()), gap(18));
        for (ModelRecord r : all) body.addView(modelRow(r), gap(6));
    }

    private View modelRow(ModelRecord r) {
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.mono(this, r.name, 13, NeauxTheme.TEXT));
        t.addView(NeauxTheme.mono(this, GgufMetadata.formatBytes(r.sizeBytes)
                + (r.split.isEmpty() ? "" : " · split " + r.split), 11, NeauxTheme.MUTED));
        int color = "Runs well".equals(r.runability) ? NeauxTheme.PRIMARY
                : "Tight".equals(r.runability) ? NeauxTheme.WARN
                : "Maybe".equals(r.runability) ? NeauxTheme.SECONDARY : NeauxTheme.DANGER;
        t.addView(NeauxTheme.mono(this, "● " + r.runability + " · ctx " + r.recommendedCtx, 11, color));
        row.addView(t, weight1());
        row.setOnClickListener(v -> detail(r));
        return row;
    }

    private void detail(ModelRecord r) {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, r.name.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, GgufMetadata.formatBytes(r.sizeBytes) + " · " + r.fileName
                + (r.split.isEmpty() ? "" : "\nsplit part " + r.split), 11, NeauxTheme.TEXT2), gap(4));
        int color = "Runs well".equals(r.runability) ? NeauxTheme.PRIMARY
                : "Tight".equals(r.runability) ? NeauxTheme.WARN
                : "Maybe".equals(r.runability) ? NeauxTheme.SECONDARY : NeauxTheme.DANGER;
        c.addView(NeauxTheme.label(this, r.runability.toUpperCase(java.util.Locale.ROOT), 12, color), gap(6));
        c.addView(NeauxTheme.mono(this, r.runReason + "\nrecommended context: " + r.recommendedCtx, 11, NeauxTheme.MUTED), gap(4));
        JSONObject meta = r.meta();
        StringBuilder sb = new StringBuilder();
        String arch = meta.optString("general.architecture", "");
        add(sb, meta, "general.architecture");
        add(sb, meta, "general.name");
        add(sb, meta, "general.file_type");
        add(sb, meta, "general.quantization_version");
        add(sb, meta, "general.size_label");
        add(sb, meta, "general.license");
        if (!arch.isEmpty()) {
            add(sb, meta, arch + ".context_length");
            add(sb, meta, arch + ".embedding_length");
            add(sb, meta, arch + ".block_count");
            add(sb, meta, arch + ".attention.head_count");
        }
        add(sb, meta, "tokenizer.ggml.model");
        add(sb, meta, "split.count");
        if (sb.length() == 0) {
            Iterator<String> keys = meta.keys();
            int n = 0;
            while (keys.hasNext() && n++ < 30) add(sb, meta, keys.next());
        }
        TextView metaView = NeauxTheme.mono(this, sb.toString(), 10, NeauxTheme.TEXT2);
        metaView.setTextIsSelectable(true);
        metaView.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        metaView.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        c.addView(metaView, gap(8));
        c.addView(NeauxTheme.mono(this, "sha256: " + r.sha256 + "\nimported: " + r.importedAt + "\nsource: " + r.source,
                10, NeauxTheme.MUTED), gap(6));
        Dialog d = dialog(c);
        LinearLayout btns = row(this);
        Button refresh = outlinedButton(this, "RE-CHECK", NeauxTheme.SECONDARY);
        refresh.setOnClickListener(v -> {
            ModelCatalog.refresh(this, r);
            d.dismiss();
            render();
        });
        btns.addView(refresh, new LinearLayout.LayoutParams(0, dp(this, 44), 1));
        Button del = outlinedButton(this, "DELETE", NeauxTheme.DANGER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 44), 1);
        lp.setMarginStart(dp(this, 8));
        del.setOnClickListener(v -> confirmSheet(this, "Delete model?",
                "This removes the copied GGUF from Neaux storage.", "Delete", true, () -> {
                    ModelCatalog.remove(this, r);
                    d.dismiss();
                    render();
                }));
        btns.addView(del, lp);
        c.addView(btns, gap(10));
        d.show();
    }

    private void add(StringBuilder sb, JSONObject meta, String key) {
        if (!meta.has(key)) return;
        String v = meta.optString(key, "");
        if (v.length() > 200) v = v.substring(0, 200) + "…";
        sb.append(key).append(": ").append(v).append('\n');
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Dialog pd = progressDialog(this, "Importing GGUF…");
        pd.show();
        new Thread(() -> {
            try {
                ModelRecord r = ModelCatalog.importUri(this, uri, "local file");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    pd.dismiss();
                    Toast.makeText(this, "Imported " + r.name + " · " + r.runability, Toast.LENGTH_LONG).show();
                    render();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    pd.dismiss();
                    Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    NeauxStore.log(this, "error", "models", "import failed: " + e.getMessage());
                });
            }
        }).start();
    }

    private Dialog dialog(View content) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout wrap = column(this);
        wrap.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        wrap.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, true));
        wrap.addView(content);
        d.setContentView(wrap);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.75f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private TextView section(String s) {
        return NeauxTheme.label(this, "▚ " + s, 12, NeauxTheme.SECONDARY);
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
