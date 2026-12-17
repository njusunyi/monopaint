package io.github.mpdairy.monopaint;

import java.util.Arrays;

final class LiquifyChecks {
    private static final ToolSettings PUSH = ToolSettings.defaults(ToolSettings.Tool.LIQUIFY)
            .size(64).strength(100).softness(0);

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static byte[] pixels(ToneDocument doc) {
        int n = doc.width * doc.height;
        byte[] tone = new byte[n], alpha = new byte[n];
        doc.copyLayer(0, 0, doc.width, doc.height, tone, alpha);
        byte[] both = Arrays.copyOf(tone, n * 2);
        System.arraycopy(alpha, 0, both, n, n);
        return both;
    }

    private static boolean drag(ToneDocument doc, ToolSettings settings, float x, float y, float dx, float dy, float pressure) {
        LiquifyStroke stroke = new LiquifyStroke(doc, settings);
        stroke.sample(x, y, pressure, 0, 0);
        stroke.sample(x + dx, y + dy, pressure, 0, 0);
        return stroke.finish();
    }

    private static void consecutiveDrags() throws Exception {
        ToneDocument doc = new ToneDocument(130, 100);
        doc.begin();
        for (int y = 0; y < 100; y++) doc.paintTone(63, y, 27);
        doc.finish();

        LiquifyStroke first = new LiquifyStroke(doc, PUSH.strength(25));
        first.sample(63, 50, 1, 0, 0);
        first.sample(65, 50, 1, 0, 0);
        check(doc.opacity(63,50) == 128, "Live bilinear preview");
        check(first.finish() && doc.opacity(63,50) == 143 && doc.opacity(64,50) == 143,
                "Bicubic finish keeps more contrast");
        byte[] half = pixels(doc);
        ToneDocument.Snapshot saved = doc.layerSnapshot();
        check(drag(doc, PUSH, 64, 50, .5f, 0, 1), "Second push");
        check(doc.opacity(64,50) == 255 && doc.opacity(63,50) == 0 && doc.opacity(65,50) == 0,
                "Two half-pixel pushes keep the original one-pixel width");
        byte[] whole = pixels(doc);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        DocumentCodec.write(out, saved);
        ToneDocument reopened = DocumentCodec.read(new java.io.ByteArrayInputStream(out.toByteArray()));
        check(Arrays.equals(pixels(reopened), half), "Autosave retains the refined first drag");
        check(doc.undo() && Arrays.equals(pixels(doc), half), "Undo only the second push");
        check(doc.redo() && Arrays.equals(pixels(doc), whole), "Redo second push");
        check(drag(doc, PUSH, 64, 50, -.5f, 0, 1) && doc.opacity(63,50) == 143, "Redo restores map");
        check(doc.undo() && doc.undo(), "Undo to the first push");
        check(drag(doc, PUSH, 64, 50, -.5f, 0, 1) && doc.opacity(63,50) == 255 && !doc.canRedo(),
                "Opposite push after undo restores the original line and clears redo");
        for (int i = 0; i < 20; i++) drag(doc, PUSH, 64, 50, .25f, 0, 1);
        check(doc.opacity(68,50) == 255 && doc.tone(68,50) == 27 && doc.opacity(67,50) == 0
                && doc.opacity(69,50) == 0, "Twenty fractional pushes retain full coverage and tone");
        doc.endLiquify();
        check(doc.undo() && doc.redo() && doc.opacity(68,50) == 255, "Undo survives leaving the tool");
        doc.begin(); doc.paintTone(64,50,73); doc.finish();
        drag(doc, PUSH, 64, 50, 1, 0, 1);
        check(doc.tone(65,50) == 73, "New paint becomes part of the new source");
        doc.addLayer();
        check(!drag(doc, PUSH, 64, 50, 1, 0, 1), "No stale pixels on a new layer");
    }

    public static void main(String[] args) throws Exception {
        consecutiveDrags();
        ToneDocument doc = new ToneDocument(131, 129);
        doc.begin(); doc.paintTone(60, 60, 87); doc.finish();
        byte[] lower = pixels(doc);
        doc.addLayer();
        doc.begin();
        for (int y = 0; y < doc.height; y++) doc.paintTone(60, y, 0, 180);
        doc.finish();
        byte[] original = pixels(doc);
        check(!drag(doc, PUSH, 60, 60, 0, 0, 1), "Tap is a no-op");
        check(!drag(doc, PUSH.strength(0), 60, 60, 5, 0, 1), "Zero strength");
        check(!drag(doc, PUSH.pressureResponse(100), 60, 60, 5, 0, .05f), "Zero pressure");
        LiquifyStroke stroke = new LiquifyStroke(doc, PUSH.strength(50));
        for (int i = 0; i <= 12; i++) stroke.sample(60.5f + 2.5f * i, 60.5f, .2f, 0, 0);
        check(stroke.finish(), "Drag moved a line");
        check(doc.opacity(75,60) == 180 && doc.opacity(74,60) == 0 && doc.opacity(76,60) == 0,
                "Repeated fractional movement stays crisp across tile boundary");
        check(doc.opacity(60,60) == 0 && doc.opacity(60,0) == 180, "Old spot cleared, outside untouched");
        byte[] after = pixels(doc);
        check(doc.undo() && Arrays.equals(original, pixels(doc)), "Single exact undo");
        check(doc.redo() && Arrays.equals(after, pixels(doc)), "Exact redo");
        doc.selectLayer(0);
        check(Arrays.equals(lower, pixels(doc)), "Lower layer untouched");
        doc.selectLayer(1);
        doc.undo();
        check(drag(doc, PUSH, 60, 60, -.5f, 0, 1), "Tiny corrections reach pen-up");
        check(doc.opacity(59,60) == 101 && doc.opacity(60,60) == 101 && pixels(doc)[60*doc.width+59] == 0,
                "Transparent edge stays black");
        doc.undo();
        check(drag(doc, PUSH, 60, 60, -14, 16, 1) && doc.opacity(46,76) == 180, "Diagonal push");
        doc.undo();
        doc.paintMaskingFluid(true); doc.begin(); doc.paintTone(60,60,0); doc.finish(); doc.paintMaskingFluid(false);
        drag(doc, PUSH, 60, 60, 6, 0, 1);
        check(doc.opacity(60,60) == 180, "Masked destination protected");
        drag(doc, PUSH.size(256), 60, 60, -150, -180, .4f);
        check(doc.undo(), "Clipped push is undoable");

        ToolLibrary library = new ToolLibrary();
        library.select(ToolSettings.Tool.LIQUIFY);
        library.edit(PUSH.size(256).pressureResponse(100));
        library.add("Adjust");
        check(ToolLibrary.decode(library.encode()).current().equals(library.current()), "Custom push survives restart");

        // Last Studio version had 13 built-ins, followed by brush heads, selection and favorites.
        library = new ToolLibrary();
        library.edit(library.current().smoothing(100).adaptive(false));
        library.add("Ink");
        byte[] encoded = ToolChecks.beforeOpacity(library);
        int offset = 4 + 13 * 78;
        System.arraycopy(encoded, offset + 78, encoded, offset, encoded.length - offset - 78);
        java.nio.ByteBuffer.wrap(encoded).putInt(0x5453504b);
        ToolLibrary old = ToolLibrary.decode(Arrays.copyOf(encoded, encoded.length - 78));
        check(old.current().equals(library.current()) && old.activeId().equals(library.activeId())
                && old.builtin(ToolSettings.Tool.LIQUIFY).maximum == 160, "Studio migration keeps selected brush");
        System.out.println("PASS: Liquify displacement, fine lines, transparency, pressure, layers, masking, undo and presets");
    }
}
