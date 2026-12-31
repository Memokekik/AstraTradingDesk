package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class IrisWalkForwardValidatorTest {
    private List<FuturesBacktestEngine.Candle> series(int count, long stepMs) {
        ArrayList<FuturesBacktestEngine.Candle> rows = new ArrayList<>();
        long start = 1_700_000_000_000L;
        for (int i = 0; i < count; i++) {
            double close = 100.0 + i * 0.025 + Math.sin(i * 0.7) * 0.35;
            double open = close - 0.12;
            rows.add(new FuturesBacktestEngine.Candle(start + i * stepMs,
                    start + (i + 1L) * stepMs, open,
                    Math.max(open, close) + 0.08, Math.min(open, close) - 0.08,
                    close, 1200.0 + i));
        }
        return rows;
    }

    @Test public void forwardTestDoesNotOpenBeforeValidationStartOrExitAfterBoundary() {
        long fiveMinutes = 300_000L;
        List<FuturesBacktestEngine.Candle> h1 = series(100, 3_600_000L);
        List<FuturesBacktestEngine.Candle> m15 = series(400, 900_000L);
        List<FuturesBacktestEngine.Candle> m5 = series(1200, fiveMinutes);
        FuturesHistoricalDataProvider.Dataset snapshot = new FuturesHistoricalDataProvider.Dataset(
                "BTCUSDT", h1, m15, m5, new ArrayList<>(), m5.get(m5.size() - 1).closeTime);
        long start = m5.get(500).closeTime;
        long end = m5.get(1100).closeTime;
        FuturesBacktestEngine.Result result = snapshot.runBacktestFrom(start, end,
                new FuturesBacktestEngine.Config(1000, 0.5, 0.05, 0.05, 0.01));
        for (FuturesBacktestEngine.Trade trade : result.trades) {
            assertTrue("No trade may begin in the warm-up period", trade.entryTime >= start);
            assertTrue("No trade may use candles beyond the test boundary", trade.exitTime <= end);
        }
    }

    @Test public void foldsAreChronologicalAndNonOverlapping() {
        int[] starts = IrisWalkForwardValidator.validationStartDaysForTest();
        assertArrayEquals(new int[]{30, 45, 60, 75}, starts);
        for (int i = 1; i < starts.length; i++) {
            assertEquals(15, starts[i] - starts[i - 1]);
        }
    }

    @Test public void rejectsMissingSnapshot() {
        try {
            IrisWalkForwardValidator.run(null);
            fail("A historical snapshot is required");
        } catch (IllegalArgumentException expected) { }
    }
}
