package vn.doxa;

import java.util.Arrays;

final class Range {
    private final float[] samples = new float[5];
    private int count, cursor;
    private float last;
    private String source = "";

    static float distance(float[] a, float[] b) {
        float x=a[0]-b[0], y=a[1]-b[1], z=a[2]-b[2];
        return (float)Math.sqrt(x*x + y*y + z*z);
    }

    void clear() { count = cursor = 0; }

    // Avoid dragging old readings across an object edge or a change of hit type.
    float add(float meters, String type) {
        if (!Float.isFinite(meters) || meters <= 0) {
            clear();
            return Float.NaN;
        }
        if (!source.equals(type) || Math.abs(last-meters) > Math.max(0.08f, meters*0.05f)) clear();
        source = type;
        last = meters;
        samples[cursor] = meters;
        cursor = (cursor+1) % samples.length;
        count = Math.min(count+1, samples.length);
        float[] sorted = Arrays.copyOf(samples, count);
        Arrays.sort(sorted);
        return (sorted[(count-1)/2] + sorted[count/2])/2;
    }
}
