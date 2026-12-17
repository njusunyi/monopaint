package io.github.mpdairy.monopaint;

public final class StrokeStabilizerChecks {
    private static final class Trace implements DrawingStroke {
        float x, y, pressure, tiltX, tiltY;
        int count;
        public void sample(float x, float y, float pressure, float tx, float ty) {
            this.x = x; this.y = y; this.pressure = pressure; tiltX = tx; tiltY = ty;
            count++;
        }
        public boolean finish() { return true; }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        ToolSettings pencil = ToolSettings.defaults(ToolSettings.Tool.PENCIL);
        check(pencil.smoothing == 0 && pencil.pressureSmoothing == 0 && pencil.adaptive, "Defaults");
        Trace trace = new Trace();
        StrokeStabilizer tap = new StrokeStabilizer(trace, pencil.smoothing(100), 1);
        tap.sample(1, 15, 13, .4f, 1, 2);
        tap.finish();
        check(trace.count == 1 && trace.x == 15 && trace.y == 13, "Immediate single dab");

        StrokeStabilizer line = new StrokeStabilizer(trace, pencil.smoothing(50), 1);
        for (int i = 0; i < 40; i++) {
            line.sample(i * 8, i, i % 2 == 0 ? 1 : -1, i / 50f, -3, 5);
            if (i > 10) check(Math.abs(trace.y) < .4, "Reduce oscillation");
            check(trace.pressure == i / 50f, "Position alone leaves pressure intact");
        }
        line.finish();
        check(trace.x == 39 && trace.y == -1 && trace.tiltX == -3 && trace.tiltY == 5, "Last contact and tilt");

        StrokeStabilizer pressure = new StrokeStabilizer(trace, pencil.pressureSmoothing(60), 1);
        pressure.sample(0, 0, 0, .1f, 0, 0);
        pressure.sample(0, 4, 12, .9f, 0, 0);
        check(trace.x == 4 && trace.y == 12 && trace.pressure > .1 && trace.pressure < .9, "Pressure alone");
        pressure.sample(2, Float.NaN, 12, .4f, 0, 0);
        pressure.sample(4, 9, 12, .7f, 0, 0);
        check(Float.isFinite(trace.pressure) && trace.x == 9, "Recover after invalid input");

        ToolSettings smooth = pencil.smoothing(65).pressureSmoothing(15);
        float fast = lag(smooth, 10, 1);
        check(fast < lag(smooth.adaptive(false), 10, 1), "Fast motion reduces delay");
        check(fast / 10 < lag(smooth, 1, 1), "Less relative delay at speed");
        check(Math.abs(fast - lag(smooth, 5, 2)) < .001, "Zoom independent");

        ToolLibrary library = new ToolLibrary();
        library.select(ToolSettings.Tool.PENCIL);
        library.edit(smooth.adaptive(false).size(35));
        library.add("Ink");
        ToolLibrary restored = ToolLibrary.decode(library.encode());
        check(restored.current().equals(library.current()) && restored.presets().get(0).settings.equals(library.current())
                && restored.current().smoothing == 65 && restored.current().pressureSmoothing == 15
                && !restored.current().adaptive, "Preset persists after size edit and reload");
        System.out.println("Stroke stabilization checks passed");
    }

    private static float lag(ToolSettings settings, int step, int zoom) {
        Trace trace = new Trace();
        StrokeStabilizer line = new StrokeStabilizer(trace, settings, zoom);
        for (int i = 0; i <= 30; i++) line.sample(i * 8, i * step, 0, .3f, 0, 0);
        return (30 * step - trace.x) * zoom;
    }
}
