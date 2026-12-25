package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class FuturesSignalEngineTest {
    private double[][] market(boolean rising) {
        int n=100; double[] o=new double[n],h=new double[n],l=new double[n],c=new double[n],v=new double[n];
        for(int i=0;i<n;i++){
            double base=100.0+(rising?1:-1)*(0.08*i+0.5*Math.sin(i*1.3));
            c[i]=base;
            o[i]=base-(rising?0.30:-0.30);
            h[i]=Math.max(o[i],c[i])+0.05;
            l[i]=Math.min(o[i],c[i])-0.05;
            v[i]=1000;
        }
        v[n-1]=1500;
        return new double[][]{o,h,l,c,v};
    }

    @Test public void risingMarketProducesLongWithDefinedRiskLevels() {
        double[][] x=market(true);
        FuturesSignalEngine.Result r=FuturesSignalEngine.analyze("BTCUSDT",x[0],x[1],x[2],x[3],x[4]);
        assertNotNull(r);
        assertEquals("LONG",r.direction);
        assertTrue(r.stop<r.entry);
        assertTrue(r.target>r.entry);
        assertEquals(1.8,r.rewardRisk,0.000001);
    }

    @Test public void fallingMarketProducesShortWithDefinedRiskLevels() {
        double[][] x=market(false);
        FuturesSignalEngine.Result r=FuturesSignalEngine.analyze("ETHUSDT",x[0],x[1],x[2],x[3],x[4]);
        assertNotNull(r);
        assertEquals("SHORT",r.direction);
        assertTrue(r.stop>r.entry);
        assertTrue(r.target<r.entry);
    }

    @Test public void rejectsInvalidSymbolAndMalformedCandles() {
        double[][] x=market(true);
        try {
            FuturesSignalEngine.analyze("BTCBUSD",x[0],x[1],x[2],x[3],x[4]);
            fail("Unsupported quote should be rejected");
        } catch(IllegalArgumentException expected) { }
        x[2][99]=Double.NaN;
        try {
            FuturesSignalEngine.analyze("BTCUSDT",x[0],x[1],x[2],x[3],x[4]);
            fail("Non-finite candle should be rejected");
        } catch(IllegalArgumentException expected) { }
    }
}
