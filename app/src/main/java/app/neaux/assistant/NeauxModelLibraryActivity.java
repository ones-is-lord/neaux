package app.neaux.assistant;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.models.DeviceProfile;
import app.neaux.models.HuggingFaceCatalog;
import app.neaux.ui.NeauxTheme;
import app.neaux.ui.NeauxWordmarkView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static app.neaux.assistant.Ui.*;

/** Device-aware model library: live Hugging Face cards, llama.cpp downloads and on-phone runtime state. */
public class NeauxModelLibraryActivity extends Screen {
    private LinearLayout body;
    private LinearLayout results;
    private ScrollView scroll;
    private EditText search;
    private TextView searchStatus;
    private OnPhonePanel phonePanel;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<HuggingFaceCatalog.Card> cards = new ArrayList<>();
    private String selectedCard = "";
    private boolean loading;
    private boolean first = true;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        NeauxTheme.edgeToEdge(this);
        LinearLayout root = column(this);
        root.setBackground(NeauxTheme.grid(this));
        root.addView(topBar(), full());
        scroll = new ScrollView(this);
        body = column(this);
        body.setPaddingRelative(dp(this, 12), dp(this, 8), dp(this, 12), dp(this, 36));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(protect(insets(root)));
    }

    private View topBar() {
        LinearLayout top = row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(NeauxTheme.BG);
        top.setPaddingRelative(dp(this, 8), dp(this, 8), dp(this, 8), dp(this, 8));
        Button back = outlinedButton(this, "‹ BACK", NeauxTheme.PRIMARY);
        back.setOnClickListener(v -> finish());
        top.addView(back);
        NeauxWordmarkView word = new NeauxWordmarkView(this);
        word.setWord("MODELS");
        top.addView(word, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
        Button refresh = outlinedButton(this, "SYNC", NeauxTheme.SECONDARY);
        refresh.setOnClickListener(v -> {
            OnPhone.sync(this);
            GitHub.refresh(this);
            loadModels(search == null ? "" : search.getText().toString());
            render();
        });
        top.addView(refresh);
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (GitHub.login == null && Linux.installed(this)) GitHub.refresh(this);
        OnPhone.sync(this);
        Dependencies.ensureEngine(this);
        render();
        if (first) {
            first = false;
            loadModels("");
        }
    }

    @Override
    protected void onPause() {
        if (phonePanel != null) phonePanel.pause();
        super.onPause();
    }

    private void render() {
        if (phonePanel != null) phonePanel.pause();
        phonePanel = null;
        body.removeAllViews();
        body.addView(profileCard(), full());
        body.addView(deviceCard(), gap(8));
        body.addView(modeCard(), gap(8));

        LinearLayout runtime = panel("ON-DEVICE RUNTIME // LLAMA.CPP");
        TextView rt = NeauxTheme.mono(this,
                (OnPhone.engineReady(this) ? "● ENGINE READY" : "○ ENGINE NOT INSTALLED")
                        + "  ·  " + OnPhone.downloaded(this).size() + " MODEL(S) READY"
                        + "  ·  " + OnPhone.device(this).toUpperCase(Locale.ROOT),
                11, OnPhone.engineReady(this) ? NeauxTheme.PRIMARY : NeauxTheme.WARN);
        runtime.addView(rt, gap(4));
        LinearLayout phoneBody = column(this);
        runtime.addView(phoneBody, gap(8));
        body.addView(runtime, gap(8));
        phonePanel = new OnPhonePanel(this, phoneBody, true);
        phonePanel.resume();

        LinearLayout hf = panel("HUGGING FACE // PUBLIC MODEL CARDS");
        hf.addView(NeauxTheme.mono(this,
                "Public GGUF text-generation model cards. Tap a card to select it, pick a file listed on its "
                        + "model card and download it through llama.cpp — no Hugging Face PAT needed.", 11,
                NeauxTheme.MUTED), gap(4));
        LinearLayout link = row(this);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.addView(NeauxTheme.mono(this, NeauxLinks.hasHf(this)
                ? "HF PAT saved · used only for uploads, gated/private downloads and repo work."
                : "HF PAT optional · only for uploads, gated/private downloads and repo work.",
                10, NeauxLinks.hasHf(this) ? NeauxTheme.SECONDARY : NeauxTheme.MUTED), weight1());
        Button b = outlinedButton(this, "HF PAT", NeauxTheme.SECONDARY);
        b.setOnClickListener(v -> startActivity(new Intent(this, OnboardingActivity.class)
                .putExtra("step", OnboardingActivity.LINK)));
        link.addView(b);
        hf.addView(link, gap(4));
        LinearLayout searchRow = row(this);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(NeauxTheme.TEXT);
        search.setHintTextColor(NeauxTheme.MUTED);
        search.setHint("qwen, gemma, llama, phi…");
        search.setTypeface(android.graphics.Typeface.MONOSPACE);
        search.setTextSize(13);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setBackground(NeauxTheme.frame(this, NeauxTheme.BG, NeauxTheme.LINE, false, false));
        search.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        search.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                loadModels(search.getText().toString());
                return true;
            }
            return false;
        });
        searchRow.addView(search, new LinearLayout.LayoutParams(0, dp(this, 44), 1));
        Button go = outlinedButton(this, "SEARCH", NeauxTheme.PRIMARY);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(this, 44));
        gp.setMarginStart(dp(this, 6));
        go.setOnClickListener(v -> loadModels(search.getText().toString()));
        searchRow.addView(go, gp);
        hf.addView(searchRow, gap(8));

        LinearLayout chips = row(this);
        String[] quick = {"Qwen", "Gemma", "Llama", "Phi", "DeepSeek"};
        for (String q : quick) {
            TextView chip = NeauxTheme.mono(this, q.toUpperCase(Locale.ROOT), 10, NeauxTheme.PRIMARY);
            chip.setPaddingRelative(dp(this, 8), dp(this, 5), dp(this, 8), dp(this, 5));
            chip.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
            chip.setOnClickListener(v -> {
                search.setText(q);
                loadModels(q);
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.setMarginEnd(dp(this, 4));
            chips.addView(chip, cp);
        }
        hf.addView(chips, gap(6));
        searchStatus = NeauxTheme.mono(this, loading ? "QUERYING HUGGING FACE…"
                : cards.size() + " PUBLIC CARDS · TAP A CARD TO SELECT", 10,
                loading ? NeauxTheme.SECONDARY : NeauxTheme.MUTED);
        hf.addView(searchStatus, gap(6));
        results = column(this);
        hf.addView(results, gap(6));
        body.addView(hf, gap(8));
        renderResults();

        LinearLayout diag = panel("SYSTEM DIAGNOSTICS");
        diag.addView(NeauxTheme.mono(this,
                "Check the engine, model, local service, GitHub link, Linux helper, storage and network. "
                        + "Repair only performs safe local actions.", 11, NeauxTheme.MUTED), gap(4));
        Button d = outlinedButton(this, "RUN DIAGNOSTICS", NeauxTheme.PRIMARY);
        d.setOnClickListener(v -> startActivity(new Intent(this, NeauxDiagnosticsActivity.class)));
        diag.addView(d, gap(8));
        body.addView(diag, gap(8));
    }

    private View profileCard() {
        LinearLayout c = panel("OPERATOR // GITHUB");
        LinearLayout r = row(this);
        r.addView(NeauxTheme.label(this, "◈", 18, NeauxTheme.PRIMARY));
        LinearLayout t = column(this);
        t.setPaddingRelative(dp(this, 10), 0, 0, 0);
        String login = GitHub.login;
        t.addView(NeauxTheme.label(this, login == null ? "CHECKING…" : login.isEmpty() ? "NOT LINKED" : "@" + login,
                14, login != null && !login.isEmpty() ? NeauxTheme.PRIMARY : NeauxTheme.WARN));
        t.addView(NeauxTheme.mono(this, login != null && !login.isEmpty()
                ? "GitHub CLI and git in Neaux Linux are linked to this account."
                : "Link GitHub to identify the operator and let agents push code.", 10, NeauxTheme.MUTED));
        r.addView(t, weight1());
        Button b = outlinedButton(this, login != null && !login.isEmpty() ? "PROFILE" : "LINK", NeauxTheme.SECONDARY);
        b.setOnClickListener(v -> startActivity(new Intent(this, GitHubActivity.class)));
        r.addView(b);
        c.addView(r);
        return c;
    }

    private View deviceCard() {
        DeviceProfile d = DeviceProfile.of(this);
        LinearLayout c = panel("DEVICE PROFILE // FIT ENGINE");
        c.addView(NeauxTheme.label(this, d.chipset.toUpperCase(Locale.ROOT), 13, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, d.cpu + "  ·  " + d.cores + " cores", 10, NeauxTheme.TEXT2), gap(3));
        c.addView(NeauxTheme.mono(this, d.line(), 10, NeauxTheme.MUTED), gap(3));
        c.addView(NeauxTheme.mono(this, "ACCELERATOR " + d.accelerator() + "  ·  BUDGET " + DeviceProfile.bytes(d.budgetBytes)
                + "  ·  TARGET " + d.recommendation(), 10, NeauxTheme.SECONDARY), gap(3));
        return c;
    }

    private View modeCard() {
        LinearLayout c = panel("BRAIN // LOCAL OR CLOUD");
        c.addView(NeauxTheme.mono(this, Prefs.localSetup(this)
                ? "LOCAL: llama.cpp runs GGUF models on this phone. No account required for local inference."
                : "CLOUD: OpenCode, Claude Code, Codex or another agent answers. Add a connection in Settings.",
                11, NeauxTheme.TEXT2), gap(4));
        LinearLayout r = row(this);
        Button local = outlinedButton(this, "LOCAL", Prefs.localSetup(this) ? NeauxTheme.PRIMARY : NeauxTheme.MUTED);
        local.setOnClickListener(v -> {
            Prefs.setLocalSetup(this, true);
            Prefs.setAgents(this, "opencode");
            Prefs.setBackend(this, "opencode");
            Toast.makeText(this, "Local mode selected. Download a model below.", Toast.LENGTH_SHORT).show();
            render();
        });
        r.addView(local, new LinearLayout.LayoutParams(0, dp(this, 42), 1));
        Button cloud = outlinedButton(this, "CLOUD", !Prefs.localSetup(this) ? NeauxTheme.SECONDARY : NeauxTheme.MUTED);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(this, 42), 1);
        cp.setMarginStart(dp(this, 6));
        cloud.setOnClickListener(v -> {
            Prefs.setLocalSetup(this, false);
            startActivity(new Intent(this, AddConnectionActivity.class).putExtra(AddConnectionActivity.EXTRA_TAB,
                    AddConnectionActivity.PLANS));
        });
        r.addView(cloud, cp);
        c.addView(r, gap(8));
        return c;
    }

    private LinearLayout panel(String title) {
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 12), dp(this, 9), dp(this, 12), dp(this, 12));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.LINE, false));
        elevate(c, 2);
        LinearLayout bar = row(this);
        bar.addView(NeauxTheme.label(this, "▚ " + title, 11, NeauxTheme.PRIMARY), weight1());
        bar.addView(NeauxTheme.mono(this, "LIVE", 8, NeauxTheme.SECONDARY));
        bar.addView(NeauxTheme.mono(this, "  □ ×", 9, NeauxTheme.MUTED));
        c.addView(bar);
        View line = new View(this);
        line.setBackgroundColor(NeauxTheme.alpha(NeauxTheme.PRIMARY, 60));
        c.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 1)));
        return c;
    }

    private void loadModels(String query) {
        if (loading) return;
        loading = true;
        if (searchStatus != null) {
            searchStatus.setText("QUERYING HUGGING FACE…");
            searchStatus.setTextColor(NeauxTheme.SECONDARY);
        }
        new Thread(() -> {
            List<HuggingFaceCatalog.Card> got = null;
            String err = null;
            try {
                got = HuggingFaceCatalog.search(query, 24);
            } catch (Exception e) {
                err = String.valueOf(e.getMessage());
            }
            final List<HuggingFaceCatalog.Card> list = got;
            final String error = err;
            main.post(() -> {
                loading = false;
                if (isFinishing() || isDestroyed()) return;
                cards.clear();
                if (list != null) cards.addAll(list);
                if (error != null) {
                    searchStatus.setText("HUGGING FACE: " + error);
                    searchStatus.setTextColor(NeauxTheme.DANGER);
                    NeauxStore.log(this, "error", "models", "Hugging Face search failed: " + error);
                } else {
                    searchStatus.setText(cards.size() + " PUBLIC CARDS · UPDATED " + NeauxStore.stamp());
                    searchStatus.setTextColor(NeauxTheme.PRIMARY);
                }
                renderResults();
            });
        }, "hf-search").start();
    }

    private void renderResults() {
        if (results == null) return;
        results.removeAllViews();
        if (loading) {
            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setIndeterminate(true);
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(NeauxTheme.PRIMARY));
            results.addView(bar, full());
            return;
        }
        if (cards.isEmpty()) {
            results.addView(NeauxTheme.mono(this, "No public model cards. Try a search or refresh.", 11, NeauxTheme.MUTED));
            return;
        }
        for (HuggingFaceCatalog.Card card : cards) results.addView(cardView(card), gap(5));
    }

    private View cardView(HuggingFaceCatalog.Card card) {
        boolean selected = card.id.equals(selectedCard);
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 9));
        c.setBackground(NeauxTheme.frame(this, selected ? NeauxTheme.SURFACE2 : NeauxTheme.BG,
                selected ? NeauxTheme.PRIMARY : NeauxTheme.LINE, selected, false));
        elevate(c, selected ? 2 : 1);
        LinearLayout top = row(this);
        top.addView(NeauxTheme.label(this, (selected ? "▣ " : "▢ ") + card.shortName(), 12,
                selected ? NeauxTheme.PRIMARY : NeauxTheme.TEXT), weight1());
        top.addView(NeauxTheme.mono(this, "↓" + HuggingFaceCatalog.downloads(card.downloads) + "  ♥" + card.likes,
                9, NeauxTheme.MUTED));
        c.addView(top);
        c.addView(NeauxTheme.mono(this, card.id, 9, NeauxTheme.SECONDARY), gap(2));
        StringBuilder tags = new StringBuilder();
        for (String t : card.tags) {
            if (t.startsWith("base_model:") || t.startsWith("region:") || t.startsWith("license:")) continue;
            if (tags.length() > 0) tags.append(" · ");
            tags.append(t);
            if (tags.length() > 80) break;
        }
        if (tags.length() > 0) c.addView(NeauxTheme.mono(this, tags.toString(), 9, NeauxTheme.MUTED), gap(2));
        LinearLayout actions = row(this);
        actions.addView(NeauxTheme.mono(this, "PUBLIC  ·  "
                + (card.license.isEmpty() ? "license unknown" : card.license), 9, NeauxTheme.MUTED), weight1());
        Button files = outlinedButton(this, selected ? "SELECTED ✓" : "SELECT MODEL",
                selected ? NeauxTheme.PRIMARY : NeauxTheme.SECONDARY);
        files.setOnClickListener(v -> select(card));
        actions.addView(files);
        c.addView(actions, gap(5));
        c.setOnClickListener(v -> select(card));
        return c;
    }

    /** Selects a public model card for download; its files come from the public repository, never a token. */
    private void select(HuggingFaceCatalog.Card card) {
        if (!card.publiclyDownloadable()) {
            Toast.makeText(this, "This model card is not public.", Toast.LENGTH_LONG).show();
            return;
        }
        selectedCard = card.id;
        renderResults();
        inspect(card);
    }

    private void inspect(HuggingFaceCatalog.Card card) {
        Dialog wait = progressDialog(this, "Loading model card files for " + card.shortName() + "…");
        wait.show();
        new Thread(() -> {
            List<HuggingFaceCatalog.File> files = null;
            String err = null;
            try {
                files = HuggingFaceCatalog.files(card.id);
            } catch (Exception e) {
                err = String.valueOf(e.getMessage());
            }
            final List<HuggingFaceCatalog.File> got = files;
            final String error = err;
            main.post(() -> {
                wait.dismiss();
                if (isFinishing() || isDestroyed()) return;
                if (error != null) {
                    Toast.makeText(this, "Model card unavailable: " + error, Toast.LENGTH_LONG).show();
                    return;
                }
                if (got == null || got.isEmpty()) {
                    Toast.makeText(this, "This public model card lists no single-file GGUF weights with SHA-256.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                showFiles(card, got);
            });
        }, "hf-files").start();
    }

    private void showFiles(HuggingFaceCatalog.Card card, List<HuggingFaceCatalog.File> files) {
        DeviceProfile device = DeviceProfile.of(this);
        HuggingFaceCatalog.File rec = HuggingFaceCatalog.recommend(files, device);
        LinearLayout c = column(this);
        c.setPaddingRelative(dp(this, 12), dp(this, 12), dp(this, 12), dp(this, 12));
        c.setBackground(NeauxTheme.frame(this, NeauxTheme.SURFACE, NeauxTheme.PRIMARY, true));
        elevate(c, 4);
        c.addView(NeauxTheme.label(this, card.shortName().toUpperCase(Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, card.id + "  ·  PUBLIC"
                + (card.license.isEmpty() ? "" : "  ·  " + card.license), 10, NeauxTheme.TEXT2), gap(3));
        c.addView(NeauxTheme.mono(this, device.line() + "\nRECOMMENDED " + device.recommendation()
                + "  ·  TAP A FILE TO SELECT IT", 10, NeauxTheme.MUTED), gap(5));
        ScrollView sv = new ScrollView(this);
        LinearLayout list = column(this);
        final HuggingFaceCatalog.File[] picked = {rec};
        final List<LinearLayout> rows = new ArrayList<>();
        for (HuggingFaceCatalog.File f : files) {
            boolean best = f == rec;
            LinearLayout row = row(this);
            row.setPaddingRelative(dp(this, 8), dp(this, 7), dp(this, 8), dp(this, 7));
            row.setBackground(NeauxTheme.frame(this, best ? NeauxTheme.SURFACE2 : NeauxTheme.BG,
                    best ? NeauxTheme.PRIMARY : NeauxTheme.LINE, best, false));
            LinearLayout t = column(this);
            t.addView(NeauxTheme.mono(this, (best ? "★ " : "") + f.name(), 11,
                    best ? NeauxTheme.PRIMARY : NeauxTheme.TEXT));
            t.addView(NeauxTheme.mono(this, f.quant() + " · " + DeviceProfile.bytes(f.size) + " · " + device.fit(f.size),
                    10, "Runs well".equals(device.fit(f.size)) ? NeauxTheme.PRIMARY
                            : "Tight".equals(device.fit(f.size)) ? NeauxTheme.WARN : NeauxTheme.DANGER));
            row.addView(t, weight1());
            row.setOnClickListener(v -> {
                picked[0] = f;
                paintFileRows(rows, files, picked[0], rec);
            });
            rows.add(row);
            list.addView(row, gap(4));
        }
        sv.addView(list);
        c.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 280)));
        Button dl = outlinedButton(this, "DOWNLOAD SELECTED", NeauxTheme.PRIMARY);
        dl.setOnClickListener(v -> {
            Dialog d = (Dialog) c.getTag();
            if (d != null) d.dismiss();
            download(card, picked[0], picked[0] == rec);
        });
        c.addView(dl, gap(8));
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.MUTED);
        close.setOnClickListener(v -> {
            Dialog d = (Dialog) c.getTag();
            if (d != null) d.dismiss();
        });
        c.addView(close, gap(6));
        Dialog d = dialog(c);
        c.setTag(d);
        d.show();
    }

    /** Highlights the chosen file row; the card's recommended quant keeps its marker. */
    private void paintFileRows(List<LinearLayout> rows, List<HuggingFaceCatalog.File> files,
                               HuggingFaceCatalog.File chosen, HuggingFaceCatalog.File rec) {
        for (int i = 0; i < rows.size() && i < files.size(); i++) {
            HuggingFaceCatalog.File f = files.get(i);
            boolean on = f == chosen;
            rows.get(i).setBackground(NeauxTheme.frame(this, on ? NeauxTheme.SURFACE2 : NeauxTheme.BG,
                    on ? NeauxTheme.PRIMARY : (f == rec ? NeauxTheme.SECONDARY : NeauxTheme.LINE), on, false));
        }
    }

    private void download(HuggingFaceCatalog.Card card, HuggingFaceCatalog.File file, boolean recommended) {
        DeviceProfile device = DeviceProfile.of(this);
        String fit = device.fit(file.size);
        if ("Won't fit".equals(fit)) {
            Toast.makeText(this, "This file is larger than the device budget.", Toast.LENGTH_LONG).show();
            return;
        }
        long free = Storage.freeBytesForModels(this);
        long need = file.size + (OnPhone.engineReady(this) ? 0 : OnPhone.engineSize() * 2);
        if (free > 0 && free < need + (128L << 20)) {
            Toast.makeText(this, "Not enough free storage: " + DeviceProfile.bytes(need)
                    + " needed, " + DeviceProfile.bytes(free) + " free.", Toast.LENGTH_LONG).show();
            return;
        }
        int context = 4096;
        if (file.size > 2L << 30) context = 8192;
        if (device.totalRam >= 12L << 30 && file.size < 6L << 30) context = 8192;
        final int ctx = context;
        Dialog pd = progressDialog(this, "Downloading " + file.name() + "…\nThis can take a while; keep Neaux open.");
        pd.show();
        new Thread(() -> {
            String err = OnPhone.downloadExternal(this, card.shortName(), card.id, file.url(), file.name(), file.size,
                    file.sha256, card.license, ctx);
            main.post(() -> {
                pd.dismiss();
                if (isFinishing() || isDestroyed()) return;
                if (err != null) {
                    Toast.makeText(this, "Download failed: " + err, Toast.LENGTH_LONG).show();
                    NeauxStore.log(this, "error", "models", "Hugging Face download failed: " + err);
                } else {
                    Toast.makeText(this, "Ready: " + file.name() + (recommended ? " · recommended for this device" : ""),
                            Toast.LENGTH_LONG).show();
                    OnPhone.sync(this);
                    render();
                }
            });
        }, "hf-download").start();
    }

    private Dialog dialog(View content) {
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setContentView(content);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.8f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        return d;
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
