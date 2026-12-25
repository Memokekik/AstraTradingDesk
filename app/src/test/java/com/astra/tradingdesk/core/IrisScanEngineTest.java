package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class IrisScanEngineTest {
    private double[][] flatCandles(int n) {
        double[][] x=new double[5][n];
        for(int i=0;i<n;i++){x[0][i]=100;x[1][i]=100.5;x[2][i]=99.5;x[3][i]=100;x[4][i]=10;}
        return x;
    }

    @Test public void flatMarketDoesNotProduceBuySignal() {
        double[][] x=flatCandles(80);
        IrisScanEngine.Result r=IrisScanEngine.analyze("ABCUSDT",x[0],x[1],x[2],x[3],x[4]);
        assertEquals("BEKLE",r.verdict);
        assertTrue(r.score<=70&&r.score>=-70);
    }

    @Test public void extendedMomentumIsBlockedFromFreshBuy() {
        int n=90;double[][] x=new double[5][n];
        for(int i=0;i<n;i++){
            double close=100+i*.25,open=i==0?100:100+(i-1)*.25;
            x[0][i]=open;x[1][i]=close+.35;x[2][i]=open-.35;x[3][i]=close;x[4][i]=20;
        }
        IrisScanEngine.Result r=IrisScanEngine.analyze("ABCUSDT",x[0],x[1],x[2],x[3],x[4]);
        assertTrue(r.overbought);
        assertNotEquals("AL",r.verdict);
    }

    @Test public void rankingIsDeterministicForEqualCandidates() {
        double[][] x=flatCandles(80);
        List<IrisScanEngine.Result> rows=new ArrayList<>();
        rows.add(IrisScanEngine.analyze("ZZZUSDT",x[0],x[1],x[2],x[3],x[4]));
        rows.add(IrisScanEngine.analyze("AAAUSDT",x[0],x[1],x[2],x[3],x[4]));
        IrisScanEngine.rank(rows);
        assertEquals("AAAUSDT",rows.get(0).symbol);
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsMismatchedOhlcvArrays() {
        double[][] x=flatCandles(80);
        IrisScanEngine.analyze("ABCUSDT",x[0],x[1],x[2],x[3],new double[79]);
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsNonUsdtSymbols() {
        double[][] x=flatCandles(80);
        IrisScanEngine.analyze("ABCUSDC",x[0],x[1],x[2],x[3],x[4]);
    }
}
