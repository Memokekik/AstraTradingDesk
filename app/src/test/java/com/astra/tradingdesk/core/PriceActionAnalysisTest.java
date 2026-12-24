package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class PriceActionAnalysisTest {
    private double[][] flatData(int n) {
        double[][] d=new double[5][n];
        for(int i=0;i<n;i++){d[0][i]=100;d[1][i]=101;d[2][i]=99;d[3][i]=100;d[4][i]=1000;}
        return d;
    }
    @Test public void detectsBullishEngulfing() {
        double[][] d=flatData(40);
        d[0][38]=101;d[3][38]=100;d[1][38]=101.5;d[2][38]=99.5;
        d[0][39]=99.5;d[3][39]=101.2;d[1][39]=101.5;d[2][39]=99.0;
        PriceActionAnalysis.Result r=PriceActionAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
        assertEquals("BOĞA YUTMASI",r.candleSignal);
        assertTrue(r.score>0);
    }
    @Test public void detectsInsideBarWithoutDirectionalBias() {
        double[][] d=flatData(40);
        d[1][38]=103;d[2][38]=97;d[0][38]=100;d[3][38]=100;
        d[1][39]=102;d[2][39]=98;d[0][39]=100;d[3][39]=100;
        PriceActionAnalysis.Result r=PriceActionAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
        assertEquals("INSIDE BAR",r.candleSignal);
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsMismatchedOhlcv() {
        PriceActionAnalysis.analyze(new double[30],new double[30],new double[30],new double[29],new double[30]);
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsInvalidCandleRange() {
        double[][] d=flatData(30);d[1][10]=98;
        PriceActionAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
    }
}