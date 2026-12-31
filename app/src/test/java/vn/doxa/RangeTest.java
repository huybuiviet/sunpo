package vn.doxa;

import org.junit.Test;
import static org.junit.Assert.*;

public class RangeTest {
    @Test public void cameraOffsetAndThreeAxes() {
        assertEquals(3f, Range.distance(new float[]{5,4,3},new float[]{3,5,1}),.0001f);
    }
    @Test public void medianSuppressesNoise() {
        Range r = new Range();
        r.add(1f,"d"); r.add(1.05f,"d");
        assertEquals(1.01f,r.add(1.01f,"d"),.0001f);
    }
    @Test public void objectEdgeAndModeReset() {
        Range r = new Range();
        r.add(1f,"d");
        assertEquals(3f,r.add(3f,"d"),0f);
        assertEquals(3.04f,r.add(3.04f,"p"),0f);
    }
    @Test public void trackingLost() {
        Range r = new Range();
        r.add(1f,"d"); r.clear();
        assertEquals(1.02f,r.add(1.02f,"d"),0f);
        assertTrue(Float.isNaN(r.add(0f,"d")));
        assertTrue(Float.isNaN(r.add(Float.NaN,"d")));
    }
}
