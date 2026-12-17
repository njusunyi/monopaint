package io.github.mpdairy.monopaint;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Layout of the sketching rail. Existing tool settings and classic ordering are shared, never copied. */
final class SketchWorkspace {
    enum Place { PINNED, DRAWER, HIDDEN }
    static final String SHADING = "shading";
    final List<String> entries = new ArrayList<>(), pinned = new ArrayList<>(),
            shades = new ArrayList<>(), available = new ArrayList<>();
    String shade;

    private static final SketchPresets[] ORDER = {
        SketchPresets.SKETCH, SketchPresets.EVERYDAY, SketchPresets.DETAIL,
        SketchPresets.EXPRESSION, SketchPresets.FINELINER,
        SketchPresets.SHADE, SketchPresets.SOFT, SketchPresets.HATCH, SketchPresets.BLOCK, SketchPresets.CHARCOAL,
        SketchPresets.BLEND, SketchPresets.HARD, SketchPresets.LIFT
    };

    static boolean isShade(String id) {
        return id.equals(SketchPresets.SHADE.preset.id) || id.equals(SketchPresets.SOFT.preset.id)
                || id.equals(SketchPresets.HATCH.preset.id) || id.equals(SketchPresets.BLOCK.preset.id)
                || id.equals(SketchPresets.CHARCOAL.preset.id);
    }

    static Place defaultPlace(String key) {
        return SketchPresets.caption(key) != null || key.equals("tool:LASSO") || key.equals("tool:LIQUIFY")
                ? Place.PINNED : Place.DRAWER;
    }

    SketchWorkspace(ToolLibrary library, ToolSettings.Tool[] tools, Function<String, Place> place, String lastShade) {
        for (SketchPresets item : ORDER) {
            for (ToolLibrary.Preset saved : library.presets())
                if (saved.id.equals(item.preset.id)) entries.add(saved.id);
        }
        for (ToolSettings.Tool tool : tools) entries.add("tool:" + tool.name());
        for (ToolLibrary.Preset saved : library.presets())
            if (SketchPresets.caption(saved.id) == null) entries.add(saved.id);
        for (String key : entries) {
            Place where = place.apply(key);
            if (where == Place.HIDDEN) continue;
            available.add(key);
            if (where != Place.PINNED) continue;
            if (isShade(key)) {
                if (shades.isEmpty()) pinned.add(SHADING);
                shades.add(key);
            } else pinned.add(key);
        }
        if (!shades.isEmpty()) shade = shades.contains(lastShade) ? lastShade : shades.get(0);
    }
}
