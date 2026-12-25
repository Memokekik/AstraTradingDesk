package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class BacktestEngineTest {
    @Test public void executesSignalOnNextOpenAndClosesAtTarget() {
        double[] o={100,100,100,104},h={101,101,106,105},l={99,99,99,103},c={100,100,104,104};
        int[] s={1,0,0,0};
        BacktestEngine.Result r=BacktestEngine.run(o,h,l,c,s,1000,1,2,2,0,0);
        assertEquals(1,r.trades);
        assertEquals("TARGET",r.tradeList.get(0).exitReason);
        assertTrue(r.finalCapital>1000);
    }
    @Test public void stopWinsWhenStopAndTargetTouchSameCandle() {
        double[] o={100,100,100},h={101,101,105},l={99,99,95},c={100,100,100};
        int[] s={1,0,0};
        BacktestEngine.Result r=BacktestEngine.run(o,h,l,c,s,1000,1,2,2,0,0);
        assertEquals("STOP",r.tradeList.get(0).exitReason);
        assertTrue(r.finalCapital<1000);
    }
    @Test public void feesAndSlippageReduceProfit() {
        double[] o={100,100,100,104},h={101,101,106,105},l={99,99,99,103},c={100,100,104,104};
        int[] s={1,0,0,0};
        BacktestEngine.Result clean=BacktestEngine.run(o,h,l,c,s,1000,1,2,2,0,0);
        BacktestEngine.Result costly=BacktestEngine.run(o,h,l,c,s,1000,1,2,2,0.1,0.1);
        assertTrue(costly.finalCapital<clean.finalCapital);
    }

    @Test public void doesNotReenterOnSameCandleAfterTargetExit() {
        double[] o={100,100,100},h={101,101,105},l={99,99,99},c={100,100,104};
        int[] s={1,1,0};
        BacktestEngine.Result r=BacktestEngine.run(o,h,l,c,s,1000,1,2,2,0,0);
        assertEquals("Aynı mumda ikinci pozisyon açılmamalı",1,r.trades);
        assertEquals("TARGET",r.tradeList.get(0).exitReason);
    }

    @Test(expected=IllegalArgumentException.class)
    public void rejectsRiskAboveFivePercent() {
        double[] x={100,100,100};
        BacktestEngine.run(x,x,x,x,new int[3],1000,6,2,2,0.1,0.1);
    }
}