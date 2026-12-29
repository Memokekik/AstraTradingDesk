package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class FuturesLeveragePolicyTest {
    @Test public void assignsTwoFiveAndTenXOnlyAtIncreasingSignalQuality() {
        assertEquals(2.0, FuturesLeveragePolicy.select(5, 1.8, 2.0), 0.000001);
        assertEquals(5.0, FuturesLeveragePolicy.select(6, 1.6, 1.2), 0.000001);
        assertEquals(10.0, FuturesLeveragePolicy.select(7, 1.8, 1.5), 0.000001);
    }

    @Test public void rejectsTenXWhenAnyHighQualityConditionIsMissing() {
        assertEquals(5.0, FuturesLeveragePolicy.select(7, 1.7, 2.0), 0.000001);
        assertEquals(5.0, FuturesLeveragePolicy.select(7, 2.0, 1.4), 0.000001);
        assertEquals(2.0, FuturesLeveragePolicy.select(5, 1.5, 2.0), 0.000001);
        assertEquals(2.0, FuturesLeveragePolicy.select(7, Double.NaN, 2.0), 0.000001);
    }
}
