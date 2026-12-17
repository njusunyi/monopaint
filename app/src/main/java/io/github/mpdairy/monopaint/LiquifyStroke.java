package io.github.mpdairy.monopaint;

import java.util.BitSet;
import static io.github.mpdairy.monopaint.LiquifySession.SIDE;

/**
 * Push the active layer. Each drag step composes an inverse displacement with the
 * preceding steps. Only the displacement is resampled repeatedly: the visible
 * pixels always come from the layer as it was before the first push.
 */
final class LiquifyStroke implements DrawingStroke {
    private final ToneDocument doc;
    private final ToolSettings settings;
    private final float radius, feather, spacing;
    private final LiquifySession session;
    private final LiquifySession.Change change;
    private final BitSet[] changedPixels;
    private final float[] wx = new float[4], wy = new float[4];
    private boolean started;
    private float x, y, lastX, lastY, strength;

    LiquifyStroke(ToneDocument doc, ToolSettings settings) {
        this.doc = doc;
        this.settings = settings;
        radius = settings.maximum * .5f;
        feather = radius * (.2f + .008f * settings.softness);
        spacing = Math.max(.5f, radius / 16);
        session = doc.beginLiquify();
        change = new LiquifySession.Change(session.tiles.length);
        changedPixels = new BitSet[session.tiles.length];
    }

    @Override public void sample(float px, float py, float pressure, float tx, float ty) {
        if (!Float.isFinite(px) || !Float.isFinite(py) || !Float.isFinite(pressure)) return;
        lastX = Math.max(-radius, Math.min(doc.width + radius, px));
        lastY = Math.max(-radius, Math.min(doc.height + radius, py));
        strength = settings.pushStrength(pressure);
        if (!started) {
            x = lastX; y = lastY; started = true;
        } else if (Math.hypot(lastX - x, lastY - y) >= spacing) {
            move();
        }
    }

    @Override public boolean finish() {
        move();
        // Refine only pixels previewed during this drag, even on long diagonal sweeps.
        for (int key = change.touched.nextSetBit(0); key >= 0; key = change.touched.nextSetBit(key + 1)) {
            int left = key % session.columns * SIDE, top = key / session.columns * SIDE;
            float[] tile = session.tiles[key];
            BitSet pixels = changedPixels[key];
            for (int i = pixels.nextSetBit(0); i >= 0; i = pixels.nextSetBit(i + 1)) {
                int px = left + i % SIDE, py = top + i / SIDE;
                refine(px, py, px + tile[2*i], py + tile[2*i+1]);
            }
        }
        boolean changed = doc.finish();
        session.finish(change, changed);
        return changed;
    }

    private void move() {
        float dx = lastX - x, dy = lastY - y;
        if (strength > 0 && (dx != 0 || dy != 0)) {
            // Subdivide long jumps so the brush sweeps a continuous path.
            int steps = (int)Math.ceil(Math.hypot(dx, dy) / (radius * .125f));
            dx /= steps; dy /= steps;
            for (int i = 1; i <= steps; i++)
                push(x + i * dx, y + i * dy, dx * strength, dy * strength);
        }
        x = lastX; y = lastY;
    }

    private void push(float cx, float cy, float dx, float dy) {
        int left = Math.max(0, (int)(cx - radius)), right = Math.min(doc.width, (int)Math.ceil(cx + radius));
        int top = Math.max(0, (int)(cy - radius)), bottom = Math.min(doc.height, (int)Math.ceil(cy + radius));
        // Walk against motion: every source offset (including its bilinear neighbours)
        // is still the one from before this step. No copy of the field is needed.
        int sx = dx > 0 ? -1 : 1, sy = dy > 0 ? -1 : 1;
        for (int row = top; row < bottom; row++) {
            int py = sy > 0 ? row : bottom - 1 - (row - top);
            float ry = py + .5f - cy;
            for (int col = left; col < right; col++) {
                int px = sx > 0 ? col : right - 1 - (col - left);
                float rx = px + .5f - cx, d2 = rx * rx + ry * ry;
                if (d2 >= radius * radius) continue;
                float t = Math.min(1, (radius - (float)Math.sqrt(d2)) / feather);
                float weight = t * t * (3 - 2 * t);
                displace(px, py, -dx * weight, -dy * weight);
            }
        }
    }

    private void displace(int px, int py, float u, float v) {
        float qx = px + u, qy = py + v;
        int x0 = (int)Math.floor(qx), y0 = (int)Math.floor(qy);
        float fx = qx - x0, fy = qy - y0;
        for (int j = 0; j < 2; j++) for (int i = 0; i < 2; i++) {
            int ax = x0 + i, ay = y0 + j;
            if (ax < 0 || ay < 0 || ax >= doc.width || ay >= doc.height) continue;
            float[] tile = session.tiles[(ay / SIDE) * session.columns + ax / SIDE];
            if (tile == null) continue;
            float w = (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fy : fy);
            int k = ((ay % SIDE) * SIDE + ax % SIDE) * 2;
            u += w * tile[k]; v += w * tile[k + 1];
        }
        int key = (py / SIDE) * session.columns + px / SIDE;
        float[] tile = session.writable(key, change);
        if (changedPixels[key] == null) changedPixels[key] = new BitSet(LiquifySession.AREA);
        int offset = (py % SIDE) * SIDE + px % SIDE;
        changedPixels[key].set(offset);
        int k = offset * 2;
        tile[k] = u; tile[k + 1] = v;
        render(px, py, px + u, py + v);
    }

    /** Interpolate premultiplied pigment to keep transparent edges free of white halos. */
    private void render(int px, int py, float qx, float qy) {
        int x0 = (int)Math.floor(qx), y0 = (int)Math.floor(qy);
        float fx = qx - x0, fy = qy - y0, alpha = 0, pigment = 0;
        for (int j = 0; j < 2; j++) for (int i = 0; i < 2; i++) {
            int ax = x0 + i, ay = y0 + j;
            if (ax < 0 || ay < 0 || ax >= doc.width || ay >= doc.height) continue;
            float w = (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fy : fy);
            if (w == 0) continue;
            int index = ay * doc.width + ax;
            float a = (session.original.alpha[index] & 255) * w;
            alpha += a; pigment += (session.original.tones[index] & 255) * a;
        }
        int coverage = Math.round(alpha);
        doc.paintTone(px, py, coverage == 0 ? 255 : Math.round(pigment / alpha), coverage);
    }

    /** Catmull-Rom weights at fractional position t, for neighbours -1 through +2. */
    private static void weights(float t, float[] w) {
        float s = 1 - t;
        w[0] = -.5f * t * s * s;
        w[1] = 1 - t*t * (2.5f - 1.5f*t);
        w[2] = t * (.5f + t * (2 - 1.5f*t));
        w[3] = -.5f * s * t * t;
    }

    /** Bicubic in premultiplied tones. Bound overshoot by the central four
     * neighbours so negative lobes cannot draw halos on uniform paper. */
    private void refine(int px, int py, float qx, float qy) {
        int x0 = (int)Math.floor(qx), y0 = (int)Math.floor(qy);
        weights(qx - x0, wx);
        weights(qy - y0, wy);
        float alpha = 0, pigment = 0, centerAlpha = 0, centerPigment = 0;
        int minAlpha = 255, maxAlpha = 0, minTone = 255, maxTone = 0;
        for (int j = 0; j < 4; j++) for (int i = 0; i < 4; i++) {
            int ax = x0 + i - 1, ay = y0 + j - 1;
            int a = 0, tone = 0;
            if (ax >= 0 && ay >= 0 && ax < doc.width && ay < doc.height) {
                int index = ay * doc.width + ax;
                a = session.original.alpha[index] & 255;
                tone = session.original.tones[index] & 255;
            }
            if (i >= 1 && i <= 2 && j >= 1 && j <= 2) {
                centerAlpha += a; centerPigment += a * tone;
                minAlpha = Math.min(minAlpha, a); maxAlpha = Math.max(maxAlpha, a);
                if (a > 0) {
                    minTone = Math.min(minTone, tone); maxTone = Math.max(maxTone, tone);
                }
            }
            float amount = a * wx[i] * wy[j];
            alpha += amount; pigment += tone * amount;
        }
        int coverage = Math.max(minAlpha, Math.min(maxAlpha, Math.round(alpha)));
        int tone = 255;
        if (coverage > 0) {
            float gray = alpha > 0 ? pigment / alpha : centerPigment / centerAlpha;
            tone = Math.max(minTone, Math.min(maxTone, Math.round(gray)));
        }
        doc.paintTone(px, py, tone, coverage);
    }
}
