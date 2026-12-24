package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class PatternDetectorTest {
    @Test public void detectsDoubleTop() {
        double[] h={10,10,10,10,10,10,10,12,10,9,8,9,10,11.9,10,10,10,10,10};
        double[] l={9,9,9,9,9,9,9,11,9,8,7,8,9,10.9,9,9,9,9,9};
        PatternDetector.Result r=PatternDetector.detect(h,l,2.0,10.0);
        assertNotNull(r);assertEquals("ÇİFT TEPE",r.name);
    }
    @Test public void detectsDoubleBottom() {
        double[] l={10,10,10,10,10,10,10,8,10,11,12,11,10,8.05,10,10,10,10,10};
        double[] h={11,11,11,11,11,11,11,9,11,12,13,12,11,9.05,11,11,11,11,11};
        PatternDetector.Result r=PatternDetector.detect(h,l,2.0,10.0);
        assertNotNull(r);assertEquals("ÇİFT DİP",r.name);
    }
    @Test public void noPatternForFlatSeries() {
        double[] h=new double[20],l=new double[20];
        java.util.Arrays.fill(h,10.0);java.util.Arrays.fill(l,9.0);
        assertNull(PatternDetector.detect(h,l,1.5,3));
    }
}
