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
    @Test public void multiTimeframeRequiresAlignedTrendAndStructure() {
        double[][] h1=market(true),m15=market(true),m5=market(true);
        FuturesSignalEngine.Result aligned=FuturesSignalEngine.analyzeMultiTimeframe(
                "BTCUSDT",h1[0],h1[1],h1[2],h1[3],h1[4],
                m15[0],m15[1],m15[2],m15[3],m15[4],
                m5[0],m5[1],m5[2],m5[3],m5[4]);
        assertNotNull(aligned);
        assertEquals("LONG",aligned.direction);
        assertTrue(aligned.rewardRisk>=1.5);
        assertTrue(aligned.stop<aligned.entry&&aligned.target>aligned.entry);

        double[][] opposite=market(false);
        FuturesSignalEngine.Result rejected=FuturesSignalEngine.analyzeMultiTimeframe(
                "BTCUSDT",opposite[0],opposite[1],opposite[2],opposite[3],opposite[4],
                opposite[0],opposite[1],opposite[2],opposite[3],opposite[4],
                m5[0],m5[1],m5[2],m5[3],m5[4]);
        assertNull(rejected);
    }

}
