package app.neaux.assistant;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import app.neaux.core.NeauxStore;
import app.neaux.prompts.PromptComposer;
import app.neaux.prompts.PromptGuidance;
import app.neaux.prompts.PromptLayer;
import app.neaux.prompts.PromptProfile;
import app.neaux.prompts.PromptRecord;
import app.neaux.prompts.PromptStore;
import app.neaux.ui.NeauxTheme;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static app.neaux.assistant.Ui.*;

/** Prompt stack: layers by precedence, specialist profiles, composition preview, guidance and export/import. */
public class NeauxPromptsActivity extends Screen {
    private static final int IMPORT = 51;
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
        TextView t = NeauxTheme.label(this, "PROMPT STACK", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
        Button export = outlinedButton(this, "EXPORT", NeauxTheme.SECONDARY);
        export.setOnClickListener(v -> exportAll());
        top.addView(export);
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
                "Precedence: Global > System > Agent > Project > Skills/Runtime > User. Higher layers win on conflicts; "
                        + "safety guards are enforced in code, not prompt text.", 11, NeauxTheme.MUTED), full());

        LinearLayout actions = row(this);
        Button compose = button(this, "COMPOSE & PREVIEW", true);
        compose.setOnClickListener(v -> composeSheet());
        actions.addView(compose, new LinearLayout.LayoutParams(0, dp(this, 48), 1));
        Button guide = outlinedButton(this, "GUIDANCE", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 48), 1);
        lp.setMarginStart(dp(this, 8));
        guide.setOnClickListener(v -> guidanceSheet());
        actions.addView(guide, lp);
        body.addView(actions, gap(12));

        body.addView(section("LAYERS"), gap(18));
        body.addView(recordRow(PromptLayer.GLOBAL, "global", "Global safety & style"), gap(6));
        body.addView(recordRow(PromptLayer.SYSTEM, "system:default", "System default"), gap(6));
        body.addView(recordRow(PromptLayer.AGENT, "agent:default", "Agent default"), gap(6));
        body.addView(recordRow(PromptLayer.PROJECT, "project:default", "Project default"), gap(6));

        body.addView(section("SPECIALIST PROFILES"), gap(18));
        String def = PromptStore.defaultProfileId(this);
        for (PromptProfile p : PromptStore.profiles(this)) body.addView(profileRow(p, p.id.equals(def)), gap(6));
        Button create = outlinedButton(this, "+ NEW PROFILE", NeauxTheme.PRIMARY);
        create.setOnClickListener(v -> editProfile(null));
        body.addView(create, gap(10));

        body.addView(section("GUIDANCE"), gap(18));
        for (String issue : PromptGuidance.analyze(this)) {
            body.addView(NeauxTheme.mono(this, "• " + issue, 11, NeauxTheme.TEXT2), gap(4));
        }
        LinearLayout imp = row(this);
        Button importBtn = outlinedButton(this, "IMPORT JSON", NeauxTheme.SECONDARY);
        importBtn.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), IMPORT));
        imp.addView(importBtn, new LinearLayout.LayoutParams(0, dp(this, 44), 1));
        Button explain = outlinedButton(this, "EXPLAIN STACK", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, dp(this, 44), 1);
        elp.setMarginStart(dp(this, 8));
        explain.setOnClickListener(v -> explainSheet());
        imp.addView(explain, elp);
        body.addView(imp, gap(10));
    }

    private View recordRow(PromptLayer layer, String scope, String title) {
        PromptRecord r = PromptStore.byScope(this, layer, scope);
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.label(this, layer.label.toUpperCase(java.util.Locale.ROOT), 11, NeauxTheme.PRIMARY));
        t.addView(NeauxTheme.mono(this, title, 13, NeauxTheme.TEXT));
        String preview = r == null || r.text.trim().isEmpty() ? "(empty)" : r.text.replace('\n', ' ');
        if (preview.length() > 110) preview = preview.substring(0, 110) + "…";
        t.addView(NeauxTheme.mono(this, preview, 11, NeauxTheme.MUTED));
        if (r != null) t.addView(NeauxTheme.mono(this, "v" + r.version, 10, NeauxTheme.MUTED));
        row.addView(t, weight1());
        row.setOnClickListener(v -> editRecord(layer, scope, title));
        return row;
    }

    private View profileRow(PromptProfile p, boolean isDefault) {
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, isDefault));
        LinearLayout t = column(this);
        LinearLayout name = row(this);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.addView(NeauxTheme.mono(this, p.name, 13, NeauxTheme.TEXT));
        if (isDefault) {
            TextView badge = NeauxTheme.label(this, " DEFAULT", 9, NeauxTheme.BG);
            badge.setBackground(NeauxTheme.pill(this, NeauxTheme.PRIMARY, NeauxTheme.PRIMARY));
            badge.setPaddingRelative(dp(this, 6), dp(this, 1), dp(this, 6), dp(this, 1));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(dp(this, 8));
            name.addView(badge, blp);
        }
        t.addView(name);
        t.addView(NeauxTheme.mono(this, p.description, 11, NeauxTheme.MUTED));
        t.addView(NeauxTheme.mono(this, "triggers: " + (p.triggers.isEmpty() ? "none" : p.triggers), 10, NeauxTheme.SECONDARY));
        row.addView(t, weight1());
        row.setOnClickListener(v -> profileSheet(p));
        return row;
    }

    private void editRecord(PromptLayer layer, String scope, String title) {
        PromptRecord r = PromptStore.byScope(this, layer, scope);
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, title.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "Layer: " + layer.label + " · scope: " + scope, 11, NeauxTheme.MUTED), gap(4));
        EditText text = field("", r == null ? "" : r.text, true);
        text.setMinLines(10);
        c.addView(text, gap(8));
        Dialog d = dialog(c);
        Button save = button(this, "SAVE", true);
        save.setOnClickListener(v -> {
            PromptRecord out = r == null ? new PromptRecord(layer.id + "/" + scope, layer, scope, title, "") : r;
            out.text = text.getText().toString();
            PromptStore.saveRecord(this, out);
            d.dismiss();
            render();
        });
        c.addView(save, gap(10));
        d.show();
    }

    private void profileSheet(PromptProfile p) {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, p.name.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, p.description, 12, NeauxTheme.TEXT2), gap(4));
        c.addView(NeauxTheme.mono(this, "id: " + p.id + "\ntriggers: " + p.triggers + "\nskills: " + p.skills
                + "\nmodel hint: " + (p.modelHint.isEmpty() ? "none" : p.modelHint)
                + "\nparent: " + (p.parentId.isEmpty() ? "none" : p.parentId)
                + (p.builtin ? "\nbuiltin: yes" : ""), 11, NeauxTheme.MUTED), gap(6));
        TextView agent = NeauxTheme.mono(this, p.agentLayer.isEmpty() ? "(no agent prompt)" : p.agentLayer, 11, NeauxTheme.TEXT);
        agent.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        agent.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        agent.setTextIsSelectable(true);
        c.addView(agent, gap(8));
        Dialog d = dialog(c);
        LinearLayout btns = row(this);
        Button bind = outlinedButton(this, "BIND AS DEFAULT", NeauxTheme.PRIMARY);
        bind.setOnClickListener(v -> {
            PromptStore.setDefaultProfileId(this, p.id);
            NeauxStore.log(this, "info", "prompts", "default profile -> " + p.id);
            d.dismiss();
            render();
        });
        btns.addView(bind, new LinearLayout.LayoutParams(0, dp(this, 46), 1));
        Button edit = outlinedButton(this, "EDIT", NeauxTheme.SECONDARY);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(this, 46), 1);
        lp.setMarginStart(dp(this, 8));
        edit.setOnClickListener(v -> {
            d.dismiss();
            editProfile(p);
        });
        btns.addView(edit, lp);
        c.addView(btns, gap(10));
        if (!p.builtin) {
            Button del = outlinedButton(this, "DELETE", NeauxTheme.DANGER);
            del.setOnClickListener(v -> confirmSheet(this, "Delete profile?",
                    "This removes the profile from the prompt stack.", "Delete", true, () -> {
                        PromptStore.deleteProfile(this, p.id);
                        d.dismiss();
                        render();
                    }));
            c.addView(del, gap(6));
        }
        d.show();
    }

    private void editProfile(PromptProfile existing) {
        PromptProfile p = existing == null ? new PromptProfile() : existing;
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, existing == null ? "NEW PROFILE" : "EDIT PROFILE", 15, NeauxTheme.PRIMARY));
        EditText id = field("id (slug)", p.id, false);
        EditText name = field("name", p.name, false);
        EditText desc = field("description", p.description, false);
        EditText triggers = field("triggers (comma separated)", p.triggers, false);
        EditText skills = field("preferred skills (comma separated)", p.skills, false);
        EditText model = field("model hint", p.modelHint, false);
        EditText parent = field("parent profile id", p.parentId, false);
        EditText agent = field("agent prompt", p.agentLayer, true);
        agent.setMinLines(6);
        EditText system = field("system prompt (optional)", p.systemLayer, true);
        system.setMinLines(3);
        c.addView(id, gap(8));
        c.addView(name, gap(6));
        c.addView(desc, gap(6));
        c.addView(triggers, gap(6));
        c.addView(skills, gap(6));
        c.addView(model, gap(6));
        c.addView(parent, gap(6));
        c.addView(agent, gap(6));
        c.addView(system, gap(6));
        Dialog d = dialog(c);
        Button save = button(this, "SAVE PROFILE", true);
        save.setOnClickListener(v -> {
            PromptProfile out = existing == null ? new PromptProfile() : existing;
            out.id = NeauxStore.slug(id.getText().toString());
            if (out.id.isEmpty()) {
                Toast.makeText(this, "Profile id is required.", Toast.LENGTH_SHORT).show();
                return;
            }
            out.name = name.getText().toString().trim();
            if (out.name.isEmpty()) out.name = out.id;
            out.description = desc.getText().toString().trim();
            out.triggers = triggers.getText().toString().trim();
            out.skills = skills.getText().toString().trim();
            out.modelHint = model.getText().toString().trim();
            out.parentId = parent.getText().toString().trim();
            out.agentLayer = agent.getText().toString().trim();
            out.systemLayer = system.getText().toString().trim();
            PromptStore.saveProfile(this, out);
            d.dismiss();
            render();
        });
        c.addView(save, gap(10));
        d.show();
    }

    private void composeSheet() {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, "COMPOSE & PREVIEW", 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "User request (used for trigger routing):", 11, NeauxTheme.MUTED), gap(6));
        EditText user = field("e.g. fix the gradle build error", "", false);
        c.addView(user, gap(6));
        List<PromptProfile> profiles = PromptStore.profiles(this);
        List<String> labels = new ArrayList<>();
        labels.add("(auto / default)");
        for (PromptProfile p : profiles) labels.add(p.name + " · " + p.id);
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        spinner.setAdapter(adapter);
        spinner.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        c.addView(spinner, gap(6));
        EditText project = field("project prompt (optional)", "", true);
        project.setMinLines(2);
        c.addView(project, gap(6));
        TextView preview = NeauxTheme.mono(this, "", 10, NeauxTheme.TEXT2);
        preview.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(preview);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this, 280));
        svp.topMargin = dp(this, 8);
        c.addView(sv, svp);
        Dialog d = dialog(c);
        Button run = button(this, "COMPOSE", true);
        run.setOnClickListener(v -> {
            int sel = spinner.getSelectedItemPosition();
            String pid = sel <= 0 ? "" : profiles.get(sel - 1).id;
            PromptComposer.Result r = PromptComposer.compose(this, pid, project.getText().toString(), user.getText().toString());
            preview.setText(r.text + "\n\n---\nprofile: " + (r.profileName.isEmpty() ? "(none)" : r.profileName)
                    + "\nhash: " + r.hash + "\n~tokens: " + r.tokenEstimate);
        });
        c.addView(run, gap(8));
        d.show();
    }

    private void guidanceSheet() {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, "PROMPT GUIDANCE", 15, NeauxTheme.PRIMARY));
        for (String s : PromptGuidance.analyze(this)) c.addView(NeauxTheme.mono(this, "• " + s, 12, NeauxTheme.TEXT2), gap(6));
        Dialog d = dialog(c);
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.SECONDARY);
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, gap(10));
        d.show();
    }

    private void explainSheet() {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, "STACK EXPLAINED", 15, NeauxTheme.PRIMARY));
        TextView t = NeauxTheme.mono(this, PromptGuidance.explain(this), 11, NeauxTheme.TEXT2);
        t.setTextIsSelectable(true);
        c.addView(t, gap(8));
        Dialog d = dialog(c);
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.SECONDARY);
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, gap(10));
        d.show();
    }

    private void exportAll() {
        JSONObject o = PromptStore.exportJson(this);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("application/json");
        send.putExtra(Intent.EXTRA_SUBJECT, "Neaux prompt stack");
        try {
            send.putExtra(Intent.EXTRA_TEXT, o.toString(2));
        } catch (Exception e) {
            send.putExtra(Intent.EXTRA_TEXT, o.toString());
        }
        try {
            startActivity(Intent.createChooser(send, "Export prompt stack"));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app can share the export.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != IMPORT || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception("cannot open file");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 5 << 20) throw new Exception("Prompt export is larger than 5 MB");
            }
            int count = PromptStore.importJson(this, new String(out.toByteArray(), StandardCharsets.UTF_8));
            Toast.makeText(this, "Imported " + count + " items", Toast.LENGTH_SHORT).show();
            render();
        } catch (Exception e) {
            Toast.makeText(this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private EditText field(String hint, String value, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextColor(NeauxTheme.TEXT);
        e.setHintTextColor(NeauxTheme.MUTED);
        e.setTextSize(12);
        e.setSingleLine(!multi);
        if (multi) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setBackground(NeauxTheme.panel(this, NeauxTheme.BG, false));
        e.setPaddingRelative(dp(this, 10), dp(this, 8), dp(this, 10), dp(this, 8));
        return e;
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
