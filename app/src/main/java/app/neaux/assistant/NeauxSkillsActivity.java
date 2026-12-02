package app.neaux.assistant;

import android.app.Dialog;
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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.skills.SkillCatalog;
import app.neaux.skills.SkillRecord;
import app.neaux.ui.NeauxTheme;

import java.util.List;

import static app.neaux.assistant.Ui.*;

/** Skills: installed, bundled and featured, with trust/provenance labels and explicit enable. */
public class NeauxSkillsActivity extends Screen {
    private static final int PICK = 71;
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
        TextView t = NeauxTheme.label(this, "SKILLS", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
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
                "Skills are instructions, not programs. Import or install them explicitly; nothing runs automatically. "
                        + "Trust labels show where a skill came from.", 11, NeauxTheme.MUTED), full());
        LinearLayout btns = row(this);
        Button imp = button(this, "IMPORT SKILL", true);
        imp.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK));
        btns.addView(imp, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
        Button write = button(this, "NEW SKILL", false);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, dp(this, 46), 1);
        wp.setMarginStart(dp(this, 8));
        write.setOnClickListener(v -> writeSheet());
        btns.addView(write, wp);
        body.addView(btns, gap(10));

        List<SkillRecord> installed = SkillCatalog.installed(this);
        body.addView(section("INSTALLED · " + installed.size()), gap(18));
        if (installed.isEmpty()) body.addView(NeauxTheme.mono(this, "Nothing installed yet.", 12, NeauxTheme.MUTED), gap(4));
        for (SkillRecord r : installed) body.addView(installedRow(r), gap(6));

        List<SkillCatalog.Item> bundled = SkillCatalog.bundled(this);
        body.addView(section("BUNDLED · VERIFIED"), gap(18));
        for (SkillCatalog.Item i : bundled) body.addView(itemRow(i, true), gap(6));

        List<SkillCatalog.Item> featured = SkillCatalog.featured(this);
        body.addView(section("FEATURED · DISCOVERY ONLY"), gap(18));
        for (SkillCatalog.Item i : featured) body.addView(itemRow(i, false), gap(6));
    }

    private void writeSheet() {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, "NEW SKILL", 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "Skills are instructions, not programs. The new skill is stored locally and enabled "
                + "for the agents you select.", 11, NeauxTheme.MUTED), gap(4));
        EditText name = field("Skill name, e.g. release-notes");
        EditText desc = field("When should the agent use it?");
        EditText instructions = field("Instructions the agent should follow");
        instructions.setMinLines(7);
        instructions.setGravity(Gravity.TOP | Gravity.START);
        c.addView(name, gap(12));
        c.addView(desc, gap(8));
        c.addView(instructions, gap(8));
        Button save = button(this, "CREATE SKILL", true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 48));
        sp.topMargin = dp(this, 14);
        c.addView(save, sp);
        Dialog d = dialog(c);
        save.setOnClickListener(v -> {
            try {
                SkillRecord r = SkillCatalog.create(this, name.getText().toString(), desc.getText().toString(),
                        instructions.getText().toString());
                Toast.makeText(this, "Created " + r.name + " (enabled)", Toast.LENGTH_LONG).show();
                d.dismiss();
                render();
            } catch (Exception e) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        d.show();
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(NeauxTheme.MUTED);
        e.setTextColor(NeauxTheme.TEXT);
        e.setTextSize(12);
        e.setTypeface(android.graphics.Typeface.MONOSPACE);
        e.setPaddingRelative(dp(this, 10), dp(this, 9), dp(this, 10), dp(this, 9));
        e.setBackground(NeauxTheme.frame(this, NeauxTheme.BG, NeauxTheme.LINE, false, false));
        return e;
    }

    private View installedRow(SkillRecord r) {
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, r.enabled));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.mono(this, r.name + "  v" + r.version, 13, NeauxTheme.TEXT));
        t.addView(NeauxTheme.mono(this, trust(r.trustTier) + " · " + (r.enabled ? "enabled" : "disabled")
                + (r.source.isEmpty() ? "" : " · " + r.source), 10, trustColor(r.trustTier)));
        t.addView(NeauxTheme.mono(this, r.description, 11, NeauxTheme.MUTED));
        row.addView(t, weight1());
        row.setOnClickListener(v -> installedDetail(r));
        return row;
    }

    private View itemRow(SkillCatalog.Item i, boolean canInstall) {
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.mono(this, i.name + (i.version.isEmpty() ? "" : "  v" + i.version), 13, NeauxTheme.TEXT));
        t.addView(NeauxTheme.mono(this, trust(i.trustTier) + " · " + i.source, 10, trustColor(i.trustTier)));
        t.addView(NeauxTheme.mono(this, i.description, 11, NeauxTheme.MUTED));
        row.addView(t, weight1());
        row.setOnClickListener(v -> itemDetail(i, canInstall));
        return row;
    }

    private void installedDetail(SkillRecord r) {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, r.name.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "id: " + r.id + "\nversion: " + r.version + "\ntrust: " + trust(r.trustTier)
                + "\nsource: " + r.source + "\ninstalled: " + r.installedAt + "\nsha256: " + r.sha256
                + "\npermissions: " + (r.permissions.isEmpty() ? "none" : r.permissions)
                + (r.riskNotes.isEmpty() ? "" : "\nrisk: " + r.riskNotes), 10, NeauxTheme.MUTED), gap(4));
        String md = SkillCatalog.skillMd(this, r.id);
        if (md.length() > 8000) md = md.substring(0, 8000) + "…";
        TextView bodyText = NeauxTheme.mono(this, md, 10, NeauxTheme.TEXT2);
        bodyText.setTextIsSelectable(true);
        bodyText.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        bodyText.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        ScrollView sv = new ScrollView(this);
        sv.addView(bodyText);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 240));
        svp.topMargin = dp(this, 8);
        c.addView(sv, svp);
        Dialog d = dialog(c);
        LinearLayout btns = row(this);
        Button toggle = outlinedButton(this, r.enabled ? "DISABLE" : "ENABLE", r.enabled ? NeauxTheme.WARN : NeauxTheme.PRIMARY);
        toggle.setOnClickListener(v -> {
            SkillCatalog.setEnabled(this, r, !r.enabled);
            d.dismiss();
            render();
        });
        btns.addView(toggle, new LinearLayout.LayoutParams(0, dp(this, 44), 1));
        Button del = outlinedButton(this, "REMOVE", NeauxTheme.DANGER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 44), 1);
        lp.setMarginStart(dp(this, 8));
        del.setOnClickListener(v -> confirmSheet(this, "Remove skill?",
                "The skill folder is deleted. Its instructions stop being available to agents.", "Remove", true, () -> {
                    SkillCatalog.remove(this, r);
                    d.dismiss();
                    render();
                }));
        btns.addView(del, lp);
        c.addView(btns, gap(10));
        d.show();
    }

    private void itemDetail(SkillCatalog.Item i, boolean canInstall) {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, i.name.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "id: " + i.id + "\nversion: " + i.version + "\ntrust: " + trust(i.trustTier)
                + "\nsource: " + i.source
                + (i.license.isEmpty() ? "" : "\nlicense: " + i.license)
                + (i.homepage.isEmpty() ? "" : "\nhomepage: " + i.homepage)
                + "\npermissions: " + (i.permissions == null || i.permissions.isEmpty() ? "none" : i.permissions)
                + (i.riskNotes == null || i.riskNotes.isEmpty() ? "" : "\nrisk: " + i.riskNotes), 11, NeauxTheme.TEXT2), gap(6));
        c.addView(NeauxTheme.mono(this, i.description, 12, NeauxTheme.TEXT), gap(6));
        Dialog d = dialog(c);
        if (canInstall) {
            Button install = button(this, i.installed ? "REINSTALL" : "INSTALL", true);
            install.setOnClickListener(v -> {
                try {
                    SkillCatalog.installBundled(this, i.id);
                    Toast.makeText(this, "Installed " + i.name + " (disabled)", Toast.LENGTH_SHORT).show();
                    d.dismiss();
                    render();
                } catch (Exception e) {
                    Toast.makeText(this, "Install failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
            c.addView(install, gap(10));
        } else {
            c.addView(NeauxTheme.mono(this,
                    "Reference entry only. Neaux does not download or install from an index. Fetch the source, check its "
                            + "license, then import the file yourself.", 11, NeauxTheme.WARN), gap(10));
        }
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.SECONDARY);
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, gap(6));
        d.show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Dialog pd = progressDialog(this, "Validating skill…");
        pd.show();
        new Thread(() -> {
            try {
                SkillRecord r = SkillCatalog.importUri(this, uri);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    pd.dismiss();
                    Toast.makeText(this, "Imported " + r.name + " (disabled)", Toast.LENGTH_LONG).show();
                    render();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    pd.dismiss();
                    Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    NeauxStore.log(this, "error", "skills", "import failed: " + e.getMessage());
                });
            }
        }).start();
    }

    private String trust(String tier) {
        if (SkillCatalog.VERIFIED.equals(tier)) return "✔ verified";
        if (SkillCatalog.COMMUNITY.equals(tier)) return "◐ community-indexed";
        if (SkillCatalog.REFERENCE.equals(tier)) return "○ reference";
        if (SkillCatalog.BLOCKED.equals(tier)) return "✖ blocked";
        return "? user-unverified";
    }

    private int trustColor(String tier) {
        if (SkillCatalog.VERIFIED.equals(tier)) return NeauxTheme.PRIMARY;
        if (SkillCatalog.COMMUNITY.equals(tier)) return NeauxTheme.SECONDARY;
        if (SkillCatalog.BLOCKED.equals(tier)) return NeauxTheme.DANGER;
        return NeauxTheme.WARN;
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
        return NeauxTheme.label(this, "> " + s, 12, NeauxTheme.SECONDARY);
    }

    private LinearLayout.LayoutParams gap(int dp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(this, dp);
        return lp;
    }
}
