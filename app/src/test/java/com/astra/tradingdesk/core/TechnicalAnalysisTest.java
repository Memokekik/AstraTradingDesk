package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class TechnicalAnalysisTest {
    @Test public void flatMarketRsiIsNeutral() {
        double[] x=new double[30]; java.util.Arrays.fill(x,100.0);
        assertEquals(50.0,TechnicalAnalysis.rsiWilder(x,14),0.0001);
    }
    @Test public void risingMarketRsiIsOneHundred() {
        double[] x=new double[30]; for(int i=0;i<x.length;i++)x[i]=100+i;
        assertEquals(100.0,TechnicalAnalysis.rsiWilder(x,14),0.0001);
    }
    @Test public void emaTracksIncreasingSeries() {
        double[] x={1,2,3,4,5};
        assertTrue(TechnicalAnalysis.ema(x,3)>3.0);
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsInsufficientCandles() {
        TechnicalAnalysis.analyze(new double[20],new double[20]);
    }
}