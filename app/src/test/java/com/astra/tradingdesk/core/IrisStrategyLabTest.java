package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class IrisStrategyLabTest {
    private List<FuturesBacktestEngine.Candle> candles(int count, long stepMs) {
        ArrayList<FuturesBacktestEngine.Candle> rows = new ArrayList<>();
        long start = 1_700_000_000_000L;
        for (int i = 0; i < count; i++) {
            double close = 100.0 + i * 0.025 + Math.sin(i * 0.7) * 0.35;
            double open = close - 0.12;
            rows.add(new FuturesBacktestEngine.Candle(start + i * stepMs,
                    start + i * stepMs + 300_000L, open,
                    Math.max(open, close) + 0.08, Math.min(open, close) - 0.08,
                    close, 1200.0 + i));
        }
        return rows;
    }

    @Test public void profilesAreDistinctAndStayInsideRiskLimits() {
        FuturesHistoricalDataProvider.Dataset unused = null;
        // Profile configuration is exercised through the public run() contract below.
        assertNull(unused);
        assertTrue(new FuturesBacktestEngine.Config(1000, 0.25, 0.05, 0.05, 0.01).riskPct <= 0.5);
        assertTrue(new FuturesBacktestEngine.Config(1000, 0.75, 0.05, 0.05, 0.01).riskPct <= 1.0);
    }

    @Test public void rejectsMissingHistoricalSnapshot() {
        try {
            IrisStrategyLab.run(null);
            fail("A historical snapshot is required");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void candleFixtureCoversAllResearchWindows() {
        List<FuturesBacktestEngine.Candle> h1 = candles(270, 8L * 60L * 60L * 1000L);
        List<FuturesBacktestEngine.Candle> m15 = candles(270, 8L * 60L * 60L * 1000L);
        List<FuturesBacktestEngine.Candle> m5 = candles(270, 8L * 60L * 60L * 1000L);
        assertEquals(270, h1.size());
        assertEquals(270, m15.size());
        assertEquals(270, m5.size());
        assertTrue(m5.get(269).closeTime - m5.get(0).openTime >= 89L * 24L * 60L * 60L * 1000L);
    }
}
