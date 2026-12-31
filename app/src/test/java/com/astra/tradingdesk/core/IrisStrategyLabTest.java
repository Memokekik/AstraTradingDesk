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

    @Test public void comparesFourProfilesAcrossAllThreeWindowsOnOneSnapshot() {
        long eightHours = 8L * 60L * 60L * 1000L;
        FuturesHistoricalDataProvider.Dataset snapshot =
                new FuturesHistoricalDataProvider.Dataset("BTCUSDT",
                        candles(270, eightHours), candles(270, eightHours),
                        candles(270, eightHours), new ArrayList<>(), 1_800_000_000_000L);

        List<IrisStrategyLab.ProfileResult> results = IrisStrategyLab.run(snapshot);

        assertEquals(4, results.size());
        assertEquals("DÜŞÜK RİSK", results.get(0).name);
        assertEquals(0.25, results.get(0).riskPct, 0.000001);
        assertEquals("REFERANS", results.get(1).name);
        assertEquals(0.50, results.get(1).riskPct, 0.000001);
        assertEquals("YÜKSEK RİSK", results.get(2).name);
        assertEquals(0.75, results.get(2).riskPct, 0.000001);
        assertEquals("MALİYET STRESİ", results.get(3).name);
        assertEquals(0.08, results.get(3).feePctPerSide, 0.000001);
        assertEquals(0.10, results.get(3).slippagePctPerSide, 0.000001);

        for (IrisStrategyLab.ProfileResult profile : results) {
            assertEquals(3, profile.windows.size());
            assertEquals(30, profile.windows.get(0).days);
            assertEquals(60, profile.windows.get(1).days);
            assertEquals(90, profile.windows.get(2).days);
            for (IrisStrategyLab.WindowResult window : profile.windows) {
                assertTrue(window.trades >= 0);
                assertTrue(Double.isFinite(window.netPnl));
                assertTrue(Double.isFinite(window.maxDrawdownPct));
            }
        }
    }

    @Test public void rejectsMissingHistoricalSnapshot() {
        try {
            IrisStrategyLab.run(null);
            fail("A historical snapshot is required");
        } catch (IllegalArgumentException expected) { }
    }
}
