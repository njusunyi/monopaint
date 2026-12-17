package io.github.mpdairy.monopaint;

import java.util.ArrayDeque;

/**
 * Original layer and inverse displacement field shared by consecutive Liquify drags.
 * The document still contains finished, saveable pixels between drags. Only the
 * active session needs these maps, never a saved page or ordinary history edit.
 */
final class LiquifySession {
    static final int SIDE = 64, AREA = SIDE * SIDE;
    final ToneDocument.Layer original;
    final int columns;
    final float[][] tiles;
    private final ArrayDeque<Change> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private static final int CACHE_BYTES = 8 * 1024 * 1024;
    private int bytes;

    LiquifySession(ToneDocument.Layer layer, int width, int height) {
        original = layer.copy(); // The document detaches the live arrays before editing.
        columns = (width + SIDE - 1) / SIDE;
        tiles = new float[columns * ((height + SIDE - 1) / SIDE)][];
    }

    /** Keep just the previous arrays of tiles this drag changes. Swap them on undo/redo. */
    static final class Change {
        final float[][] previous;
        final java.util.BitSet touched = new java.util.BitSet();
        int bytes;
        Change(int length) {
            previous = new float[length][];
            bytes = length * 8 + 128;
        }
        void swap(float[][] current) {
            for (int key = touched.nextSetBit(0); key >= 0; key = touched.nextSetBit(key + 1)) {
                float[] temp = current[key];
                current[key] = previous[key];
                previous[key] = temp;
            }
        }
    }

    float[] writable(int key, Change change) {
        if (!change.touched.get(key)) {
            change.touched.set(key);
            change.previous[key] = tiles[key];
            change.bytes += AREA * 2 * Float.BYTES;
            tiles[key] = tiles[key] == null ? new float[AREA * 2] : tiles[key].clone();
        }
        return tiles[key];
    }

    void finish(Change change, boolean changed) {
        if (!changed) {
            change.swap(tiles);
            return;
        }
        while (!redo.isEmpty()) bytes -= redo.removeLast().bytes;
        undo.addLast(change);
        bytes += change.bytes;
        while (bytes > CACHE_BYTES) bytes -= undo.removeFirst().bytes;
    }

    /** Past the cache boundary, normal document history still restores the exact pixels. */
    boolean travel(boolean forward) {
        ArrayDeque<Change> from = forward ? redo : undo;
        if (from.isEmpty()) return false;
        Change change = from.removeLast();
        change.swap(tiles);
        (forward ? undo : redo).addLast(change);
        return true;
    }
}
