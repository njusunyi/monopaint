package io.github.mpdairy.monopaint;

/** One pen gesture. Filter before brush interpolation so live ink and saved marks agree. */
final class StrokeStabilizer {
    private final DrawingStroke stroke;
    private final float positionMs, pressureMs, screenScale;
    private final boolean adaptive;
    private boolean started;
    private long time;
    private float x, y, pressure, vx, vy, rawX, rawY, tiltX, tiltY;

    StrokeStabilizer(DrawingStroke stroke, ToolSettings settings, float screenScale) {
        this.stroke = stroke;
        this.screenScale = screenScale;
        adaptive = settings.adaptive;
        // Time constants in milliseconds. Reserve the strongest filtering for the top of the slider.
        positionMs = settings.smoothing * (0.2f + 0.005f * settings.smoothing);
        pressureMs = settings.pressureSmoothing * 0.5f;
    }

    void sample(long now, float px, float py, float force, float tx, float ty) {
        if (!Float.isFinite(px) || !Float.isFinite(py) || !Float.isFinite(force)) return;
        if (!started || now - time > 100) {
            // No delay on contact, or after a gap in the pen stream.
            x = px; y = py; pressure = force;
            vx = vy = 0;
            started = true;
        } else {
            float dt = Math.max(1, now - time);
            float lag = positionMs;
            if (adaptive && lag > 0) {
                // One Euro filter: smooth velocity components so back-and-forth jitter cancels.
                // Measure speed on the panel to keep the feel consistent when zoomed.
                float weight = dt / (dt + 24);
                vx += weight * ((px - rawX) / dt - vx);
                vy += weight * ((py - rawY) / dt - vy);
                float speed = screenScale * (float)Math.hypot(vx, vy);
                lag /= 1 + speed * lag / 18;
            }
            float weight = dt / (dt + lag);
            x = lag == 0 ? px : x + weight * (px - x);
            y = lag == 0 ? py : y + weight * (py - y);
            pressure = pressureMs == 0 ? force : pressure + dt / (dt + pressureMs) * (force - pressure);
        }
        time = now;
        rawX = px; rawY = py; tiltX = tx; tiltY = ty;
        stroke.sample(x, y, pressure, tx, ty);
    }

    /** Reach the last contact point without stamping a stationary tap twice or using hover pressure. */
    void finish() {
        if (started && (x != rawX || y != rawY)) stroke.sample(rawX, rawY, pressure, tiltX, tiltY);
    }
}
