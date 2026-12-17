package io.github.mpdairy.monopaint;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Optional portrait and figure tools. Stable IDs keep edits and ordering across reinstalls. */
enum SketchPresets {
    SKETCH("HB", "HB Sketch", pencil(2, 14, 5, 75, true), 8, 5),
    EVERYDAY("2B", "2B Everyday", pencil(2, 22, 7, 40, true), 25, 10),
    DETAIL("4B", "4B Detail", pencil(1, 5, 5, 12, false), 45, 15),
    EXPRESSION("6B", "6B Expression", round(1, 16).pressureResponse(35), 40, 15),
    FINELINER("Fine", "Fineliner", round(2, 2), 20, 0),
    SHADE("Shade", "Graphite Shade", pencil(6, 90, 18, 35, true), 10, 15),
    BLEND("Blend", "Soft Blend", ToolSettings.defaults(ToolSettings.Tool.SOFTEN).size(48).minimum(12).strength(15), 5, 5),
    LIFT("Lift", "Kneaded Eraser", ToolSettings.defaults(ToolSettings.Tool.ERASER).size(42).minimum(8).softness(90), 10, 5),
    SOFT("Soft", "Soft Shading", ToolSettings.defaults(ToolSettings.Tool.AIRBRUSH)
            .size(120).minimum(24).softness(100).strength(5).opacity(10), 5, 15),
    HATCH("Hatch", "Hatching Pencil", pencil(2, 4, 4, 45, false), 20, 10),
    BLOCK("Block", "Block Shadows", ToolSettings.defaults(ToolSettings.Tool.BRUSH, ToolSettings.Head.FILBERT)
            .size(64).minimum(8).opacity(25), 15, 15),
    CHARCOAL("Coal", "Charcoal", pencil(8, 110, 24, 5, true).opacity(65), 10, 20),
    HARD("Hard", "Hard Eraser", ToolSettings.defaults(ToolSettings.Tool.ERASER)
            .size(48).minimum(6).softness(0), 0, 0);

    final String caption;
    final ToolLibrary.Preset preset;

    SketchPresets(String caption, String name, ToolSettings settings, int smoothing, int pressure) {
        this.caption = caption;
        String id = UUID.nameUUIDFromBytes(("monopaint.sketch." + name()).getBytes(StandardCharsets.UTF_8)).toString();
        preset = new ToolLibrary.Preset(id, name, settings.smoothing(smoothing).pressureSmoothing(pressure).adaptive(false));
    }

    private static ToolSettings pencil(int min, int max, int tip, int hardness, boolean tilt) {
        return ToolSettings.defaults(ToolSettings.Tool.PENCIL).size(max).minimum(min)
                .options(tip, true, tilt).hardness(hardness);
    }

    private static ToolSettings round(int min, int max) {
        return ToolSettings.defaults(ToolSettings.Tool.BRUSH, ToolSettings.Head.ROUND).size(max).minimum(min);
    }

    private static final SketchPresets[] ALL = values();

    static String caption(String id) {
        for (SketchPresets item : ALL) if (item.preset.id.equals(id)) return item.caption;
        return null;
    }
}
