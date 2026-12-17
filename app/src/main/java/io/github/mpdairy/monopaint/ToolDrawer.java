package io.github.mpdairy.monopaint;

import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** A single shading row or the full set of available tools, anchored to the sketching rail. */
final class ToolDrawer extends SidePanel {
    private final Toolbar toolbar;

    ToolDrawer(PaintActivity app, View anchor, boolean shading) {
        super(app, anchor, shading ? 460 : 520);
        toolbar = app.toolbar;
        if (shading) {
            section("Shading", toolbar.workspace.shades, 5, false);
        } else {
            List<String> builtins = new ArrayList<>(), favorites = new ArrayList<>();
            for (String key : toolbar.workspace.available) {
                if (key.startsWith("tool:")) builtins.add(key);
                else favorites.add(key);
            }
            section("All tools", builtins, 4, true);
            if (!favorites.isEmpty()) section("Presets", favorites, 4, false);
        }
        panel.addView(SettingsForm.hintText(app, "Hold a tool to adjust its settings."));
    }

    private void section(String title, List<String> keys, int columns, boolean palette) {
        LinearLayout header = new LinearLayout(app);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(app); label.setText(title);
        header.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        if (panel.getChildCount() == 0)
            header.addView(closeButton("Close " + title), new LinearLayout.LayoutParams(app.dp(48), app.dp(48)));
        panel.addView(header, new LinearLayout.LayoutParams(-1, app.dp(48)));
        int count = keys.size() + (palette ? 1 : 0);
        for (int start = 0; start < count; start += columns) {
            LinearLayout row = new LinearLayout(app);
            // Align button boxes even if a long tool name wraps onto two lines.
            row.setBaselineAligned(false);
            row.setPadding(0, 0, 0, app.dp(4));
            panel.addView(row);
            for (int i = start; i < start + columns; i++) {
                if (i >= count) {
                    LinearLayout.LayoutParams empty = new LinearLayout.LayoutParams(0, 1, 1);
                    empty.setMargins(app.dp(2), 0, app.dp(2), 0);
                    row.addView(new View(app), empty);
                    continue;
                }
                Button button;
                if (i == keys.size()) {
                    button = SettingsForm.choice(app, "Palette", R.drawable.ic_palette, false, () -> {
                        popup.dismiss(); app.paletteSettings();
                    });
                } else {
                    String key = keys.get(i);
                    boolean selected = key.equals(toolbar.selectedKey());
                    String caption = SketchPresets.caption(key);
                    String name = toolbar.toolName(key);
                    ToolSettings settings = toolbar.toolSettings(key);
                    if (caption == null && !key.startsWith("tool:"))
                        name += " " + app.library.presetNumber(key);
                    button = SettingsForm.choice(app, caption == null ? name : caption,
                            ToolIcons.of(settings), selected, () -> select(key, selected));
                    button.setContentDescription(name);
                    button.setMaxLines(2);
                    button.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    if (!settings.tool.selects)
                        button.setOnLongClickListener(v -> { select(key, true); return true; });
                }
                SettingsForm.addChoice(row, button, columns == 5 ? 84 : 100);
            }
        }
    }

    private void select(String key, boolean settings) {
        popup.dismiss();
        if (!app.busy()) toolbar.choose(key, settings);
    }
}
