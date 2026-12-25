package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class PaperPerformanceStatsTest {
    @Test public void calculatesWinRateProfitFactorExpectancyAndDrawdown() {
        PaperTradingEngine engine = new PaperTradingEngine();
        PaperTradingEngine.Position winOne = engine.openLong("BTCUSDT", 1, 100, 90, 130, 0);
        PaperTradingEngine.Position loss = engine.openLong("ETHUSDT", 1, 100, 90, 130, 0);
        PaperTradingEngine.Position winTwo = engine.openLong("SOLUSDT", 1, 100, 90, 130, 0);
        engine.close(winOne, 110);
        engine.close(loss, 95);
        engine.close(winTwo, 120);

        PaperPerformanceStats stats = PaperPerformanceStats.calculate(engine.getPositions(), 1000);
        assertEquals(3, stats.closedTrades);
        assertEquals(2, stats.wins);
        assertEquals(1, stats.losses);
        assertEquals(25, stats.netPnl, 0.000001);
        assertEquals(200.0 / 3.0, stats.winRatePercent, 0.000001);
        assertEquals(15, stats.averageWin, 0.000001);
        assertEquals(-5, stats.averageLoss, 0.000001);
        assertEquals(6, stats.profitFactor, 0.000001);
        assertEquals(25.0 / 3.0, stats.expectancy, 0.000001);
        assertTrue(stats.maxDrawdownPercent > 0);
    }

    @Test public void drawdownUsesActualCloseSequenceNotOpenOrder() {
        PaperTradingEngine engine = new PaperTradingEngine();
        PaperTradingEngine.Position openedFirst = engine.openLong("BTCUSDT", 1, 100, 90, 130, 0);
        PaperTradingEngine.Position openedSecond = engine.openLong("ETHUSDT", 1, 100, 90, 130, 0);
        engine.close(openedSecond, 90);
        engine.close(openedFirst, 120);

        PaperPerformanceStats stats = PaperPerformanceStats.calculate(engine.getPositions(), 1000);
        assertEquals(1, stats.losses);
        assertEquals(1, stats.wins);
        assertEquals(1.0, stats.maxDrawdownPercent, 0.000001);
    }

    @Test public void breakEvenTradesCountInClosedTradesButNotWinsOrLosses() {
        PaperTradingEngine engine = new PaperTradingEngine();
        PaperTradingEngine.Position flat = engine.openLong("BTCUSDT", 1, 100, 90, 130, 0);
        engine.close(flat, 100);
        PaperPerformanceStats stats = PaperPerformanceStats.calculate(engine.getPositions(), 1000);
        assertEquals(1, stats.closedTrades);
        assertEquals(0, stats.wins);
        assertEquals(0, stats.losses);
        assertEquals(0, stats.winRatePercent, 0.000001);
        assertEquals(0, stats.expectancy, 0.000001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidStartingCapital() {
        PaperPerformanceStats.calculate(new PaperTradingEngine().getPositions(), 0);
    }
}
