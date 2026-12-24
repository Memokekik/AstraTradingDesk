package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class SmartMoneyAnalysisTest {
    private double[][] flat(int n) {
        double[][] d=new double[5][n];
        for(int i=0;i<n;i++){d[0][i]=100;d[1][i]=101;d[2][i]=99;d[3][i]=100;d[4][i]=1000;}
        return d;
    }
    @Test public void detectsBullishFairValueGap() {
        double[][] d=flat(30);
        d[2][29]=102;d[1][27]=101;d[0][29]=103;d[3][29]=104;
        SmartMoneyAnalysis.Result r=SmartMoneyAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
        assertTrue(r.bullishFvg);assertTrue(r.fvgHigh>r.fvgLow);
    }
    @Test public void detectsBearishFairValueGap() {
        double[][] d=flat(30);
        d[1][29]=98;d[2][27]=99;d[0][29]=97;d[3][29]=96;
        SmartMoneyAnalysis.Result r=SmartMoneyAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
        assertTrue(r.bearishFvg);assertTrue(r.fvgHigh>r.fvgLow);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsMismatchedArrays() {
        SmartMoneyAnalysis.analyze(new double[20],new double[20],new double[20],new double[19],new double[20]);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsInvalidOhlc() {
        double[][] d=flat(20);d[1][4]=98;
        SmartMoneyAnalysis.analyze(d[0],d[1],d[2],d[3],d[4]);
    }
}