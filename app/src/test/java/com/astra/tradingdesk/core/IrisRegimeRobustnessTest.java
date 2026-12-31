package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class IrisRegimeRobustnessTest {
    private List<FuturesBacktestEngine.Candle> series(double hourlyReturn,int count) {
        ArrayList<FuturesBacktestEngine.Candle> rows=new ArrayList<>();
        long start=1_700_000_000_000L;double price=100;
        for(int i=0;i<count;i++){
            double next=price*Math.exp(hourlyReturn);
            rows.add(new FuturesBacktestEngine.Candle(start+i*3_600_000L,
                    start+(i+1L)*3_600_000L,price,Math.max(price,next)*1.001,
                    Math.min(price,next)*0.999,next,1000));
            price=next;
        }
        return rows;
    }
    @Test public void classifiesClearUpAndDownTrends(){
        long start=1_700_000_000_000L;
        assertEquals(IrisRegimeRobustness.Regime.YUKSELEN,
                IrisRegimeRobustness.classify(series(0.002,180),start,start+180L*3_600_000L));
        assertEquals(IrisRegimeRobustness.Regime.DUSEN,
                IrisRegimeRobustness.classify(series(-0.002,180),start,start+180L*3_600_000L));
    }
    @Test public void returnsNullForInsufficientCandles(){
        long start=1_700_000_000_000L;
        assertNull(IrisRegimeRobustness.classify(series(0.0,20),start,start+20L*3_600_000L));
    }
}
