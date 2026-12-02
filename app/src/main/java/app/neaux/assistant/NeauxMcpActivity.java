package app.neaux.assistant;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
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
import app.neaux.mcp.McpCatalog;
import app.neaux.ui.NeauxTheme;

import java.util.List;

import static app.neaux.assistant.Ui.*;

/** MCP catalog: configured servers, featured remote endpoints and discovery sources with provenance. */
public class NeauxMcpActivity extends Screen {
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
        TextView t = NeauxTheme.label(this, "MCP CATALOG", 16, NeauxTheme.PRIMARY);
        t.setPaddingRelative(dp(this, 12), 0, 0, 0);
        top.addView(t, weight1());
        return top;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Dependencies.ensureMcp(this);
        render();
    }

    private void render() {
        body.removeAllViews();
        body.addView(NeauxTheme.mono(this,
                "Neaux only adds remote HTTP/streamable-HTTP endpoints, and only after you confirm. Package/stdio "
                        + "servers are reference metadata until a sandboxed installer exists.", 11, NeauxTheme.MUTED), full());
        Button manage = button(this, "MANAGE SERVERS & BROWSE REGISTRY", true);
        manage.setOnClickListener(v -> {
            try {
                startActivity(new Intent(this, McpServersActivity.class));
            } catch (Exception e) {
                Toast.makeText(this, "MCP editor is unavailable.", Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(manage, gap(10));

        body.addView(section("BUILT-IN · AUTOMATIC"), gap(18));
        LinearLayout builtin = column(this);
        builtin.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        builtin.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, true));
        builtin.addView(NeauxTheme.mono(this, "phone · on · device + browser + memory", 12, NeauxTheme.PRIMARY));
        builtin.addView(NeauxTheme.mono(this, "Accessibility device control, Chromium browser automation and durable "
                + "memory are exposed to every agent as built-in MCP tools. No setup and no extra token.", 10,
                NeauxTheme.MUTED));
        body.addView(builtin, gap(6));

        List<McpServers.S> configured = McpServers.all();
        body.addView(section("CONFIGURED · " + configured.size()), gap(18));
        if (configured.isEmpty()) body.addView(NeauxTheme.mono(this, "No MCP servers configured.", 12, NeauxTheme.MUTED), gap(4));
        for (McpServers.S s : configured) {
            LinearLayout row = row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
            row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, s.on));
            LinearLayout t = column(this);
            t.addView(NeauxTheme.mono(this, s.id + (s.on ? " · on" : " · off"), 13, NeauxTheme.TEXT));
            t.addView(NeauxTheme.mono(this, s.host(), 11, NeauxTheme.MUTED));
            row.addView(t, weight1());
            body.addView(row, gap(6));
        }

        body.addView(section("FEATURED REMOTE ENDPOINTS"), gap(18));
        for (McpCatalog.Item i : McpCatalog.featured(this)) body.addView(featuredRow(i), gap(6));

        body.addView(section("DISCOVERY SOURCES"), gap(18));
        for (McpCatalog.Item i : McpCatalog.sources(this)) {
            LinearLayout row = column(this);
            row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
            row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE2, false));
            row.addView(NeauxTheme.mono(this, i.name + " · " + i.trustTier, 12, NeauxTheme.TEXT));
            if (!i.url.isEmpty()) row.addView(NeauxTheme.mono(this, i.url, 10, NeauxTheme.SECONDARY));
            if (i.notes != null && !i.notes.isEmpty()) row.addView(NeauxTheme.mono(this, i.notes, 10, NeauxTheme.MUTED));
            body.addView(row, gap(6));
        }
    }

    private View featuredRow(McpCatalog.Item i) {
        LinearLayout row = row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(dp(this, 12), dp(this, 10), dp(this, 12), dp(this, 10));
        row.setBackground(NeauxTheme.panel(this, NeauxTheme.SURFACE, false));
        LinearLayout t = column(this);
        t.addView(NeauxTheme.mono(this, i.name + " · " + i.transport, 13, NeauxTheme.TEXT));
        t.addView(NeauxTheme.mono(this, i.trustTier + " · " + i.url, 10,
                "community-indexed".equals(i.trustTier) ? NeauxTheme.SECONDARY : NeauxTheme.WARN));
        t.addView(NeauxTheme.mono(this, i.description, 11, NeauxTheme.MUTED));
        row.addView(t, weight1());
        row.setOnClickListener(v -> detail(i));
        return row;
    }

    private void detail(McpCatalog.Item i) {
        LinearLayout c = column(this);
        c.addView(NeauxTheme.label(this, i.name.toUpperCase(java.util.Locale.ROOT), 15, NeauxTheme.PRIMARY));
        c.addView(NeauxTheme.mono(this, "url: " + i.url + "\ntransport: " + i.transport + "\ntrust: " + i.trustTier
                + "\nlicense: " + i.license + "\nsource: " + i.source
                + (i.notes == null || i.notes.isEmpty() ? "" : "\nnotes: " + i.notes), 11, NeauxTheme.TEXT2), gap(6));
        c.addView(NeauxTheme.mono(this, i.description, 12, NeauxTheme.TEXT), gap(6));
        Dialog d = dialog(c);
        if (McpCatalog.remoteOk(i.url)) {
            Button add = button(this, "ADD REMOTE ENDPOINT", true);
            add.setOnClickListener(v -> {
                String id = McpServers.slug(i.id);
                if (!McpServers.free(id)) id = id + "_2";
                if (!McpServers.free(id)) {
                    Toast.makeText(this, "That server id is already in use.", Toast.LENGTH_SHORT).show();
                    return;
                }
                McpServers.S s = new McpServers.S(id);
                s.url = i.url;
                s.on = true;
                try {
                    McpServers.save(this, s, null);
                    NeauxStore.log(this, "info", "mcp", "added featured endpoint " + id);
                    Toast.makeText(this, "Added " + id + " · confirm its tools before use", Toast.LENGTH_LONG).show();
                    d.dismiss();
                    render();
                } catch (Exception e) {
                    Toast.makeText(this, "Add failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
            c.addView(add, gap(10));
        } else {
            c.addView(NeauxTheme.mono(this, "This entry cannot be added automatically.", 11, NeauxTheme.WARN), gap(10));
        }
        Button close = outlinedButton(this, "CLOSE", NeauxTheme.SECONDARY);
        close.setOnClickListener(v -> d.dismiss());
        c.addView(close, gap(6));
        d.show();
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
