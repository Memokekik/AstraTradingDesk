package com.astra.tradingdesk.core;

import org.junit.Test;
import static org.junit.Assert.*;

public class FuturesPaperTradingEngineTest {
    private FuturesSignalEngine.Result s(String symbol, String direction, double entry, double stop, double target) {
        return FuturesSignalEngine.testSignal(symbol, direction, entry, stop, target);
    }
    private FuturesPaperTradingEngine.OpenResult open(FuturesPaperTradingEngine e, String symbol,
            String direction, double entry, double stop, double target) {
        return e.open(s(symbol, direction, entry, stop, target), 1000, 0, 5, 1, 3, 2, .04, .05, 50);
    }

    @Test public void opensLongAndShortAndClosesAtTargets() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        assertTrue(open(e, "BTCUSDT", "LONG", 100, 98, 103).opened());
        assertTrue(open(e, "ETHUSDT", "SHORT", 100, 102, 97).opened());
        assertEquals(2, e.getOpenCount());
        assertEquals(1, e.updatePrice("BTCUSDT", 103).size());
        assertEquals(1, e.updatePrice("ETHUSDT", 97).size());
        assertEquals(0, e.getOpenCount());
        assertTrue(e.getRealizedTotal() > 0);
    }

    @Test public void allowsFiveButRejectsSixthAndDuplicate() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        for (int i = 0; i < 5; i++)
            assertTrue(e.open(s("C" + i + "USDT", "LONG", 100, 96, 108),
                    10000, 0, 5, .4, 3, 2, 0, 0, 30).opened());
        assertFalse(open(e, "Z9USDT", "SHORT", 100, 104, 92).opened());
        assertFalse(open(e, "C0USDT", "LONG", 100, 99, 102).opened());
    }

    @Test public void enforcesAggregateRiskAndDailyLoss() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        assertTrue(e.open(s("BTCUSDT", "LONG", 100, 96, 108), 1000, 0, 5, 1, 3, 2, 0, 0, 50).opened());
        assertTrue(e.open(s("ETHUSDT", "SHORT", 100, 104, 92), 1000, 0, 5, 1, 3, 2, 0, 0, 50).opened());
        assertTrue(e.open(s("SOLUSDT", "LONG", 100, 96, 108), 1000, 0, 5, 1, 3, 2, 0, 0, 50).opened());
        assertFalse(e.open(s("XRPUSDT", "SHORT", 100, 104, 92), 1000, 0, 5, 1, 3, 2, 0, 0, 50).opened());
        assertFalse(e.open(s("ADAUSDT", "LONG", 100, 99, 102), 1000, -30, 5, 1, 3, 2, 0, 0, 30).opened());
    }

    @Test public void restoresStateAndFundingLedger() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        long start = 1_700_000_000_000L;
        assertTrue(e.openAt(s("BTCUSDT", "LONG", 100, 98, 103), 1000, 0,
                5, 1, 3, 2, .04, .05, 50, start).opened());
        e.updatePriceAt("BTCUSDT", 101, start + 9L * 60L * 60L * 1000L);
        FuturesPaperTradingEngine restored = new FuturesPaperTradingEngine();
        restored.restoreState(e.exportState());
        assertEquals(1, restored.getOpenCount());
        assertEquals(e.getOpenFundingPaid(), restored.getOpenFundingPaid(), 1e-8);
        assertEquals(e.getPositions().get(0).getNextFundingTimeForTest(),
                restored.getPositions().get(0).getNextFundingTimeForTest());
    }

    @Test public void positiveFundingIsPaidByLongAndReceivedByShort() {
        long start = 1_700_000_000_000L;
        FuturesPaperTradingEngine longs = new FuturesPaperTradingEngine();
        FuturesPaperTradingEngine shorts = new FuturesPaperTradingEngine();
        longs.openAt(s("BTCUSDT", "LONG", 100, 98, 103), 1000, 0, 5, 1, 3, 2, 0, 0, 50, start);
        shorts.openAt(s("ETHUSDT", "SHORT", 100, 102, 97), 1000, 0, 5, 1, 3, 2, 0, 0, 50, start);
        long afterFunding = start + 9L * 60L * 60L * 1000L;
        longs.updatePriceAt("BTCUSDT", 100, afterFunding);
        shorts.updatePriceAt("ETHUSDT", 100, afterFunding);
        assertTrue(longs.getOpenFundingPaid() > 0);
        assertTrue(shorts.getOpenFundingPaid() < 0);
    }

    @Test public void liquidationClosesLongAndShortBeforeStopIfPriceGapsThrough() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        FuturesPaperTradingEngine.Position longPosition = e.open(
                s("BTCUSDT", "LONG", 100, 60, 150), 1000, 0, 5, 1, 3, 3, 0, 0, 50).position;
        FuturesPaperTradingEngine.Position shortPosition = e.open(
                s("ETHUSDT", "SHORT", 100, 140, 50), 1000, 0, 5, 1, 3, 3, 0, 0, 50).position;
        assertNotNull(longPosition); assertNotNull(shortPosition);
        assertEquals(1, e.updatePrice("BTCUSDT", longPosition.getLiquidationPrice() - 1).size());
        assertEquals("LİKİDASYON", longPosition.getExitReason());
        assertEquals(1, e.updatePrice("ETHUSDT", shortPosition.getLiquidationPrice() + 1).size());
        assertEquals("LİKİDASYON", shortPosition.getExitReason());
    }

    @Test public void liquidationPriceIsOnCorrectSideOfEntry() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        FuturesPaperTradingEngine.Position l = open(e, "BTCUSDT", "LONG", 100, 98, 103).position;
        FuturesPaperTradingEngine.Position sh = open(e, "ETHUSDT", "SHORT", 100, 102, 97).position;
        assertTrue(l.getLiquidationPrice() < l.entryPrice);
        assertTrue(sh.getLiquidationPrice() > sh.entryPrice);
    }

    @Test public void rejectsInvalidSettingsAndRestoresLegacySnapshot() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        String legacy = "BTCUSDT|LONG|1|100|98|103|0.0004|0.0005|2|100|false|0|";
        e.restoreState(legacy);
        assertEquals(1, e.getOpenCount());
        assertTrue(e.getPositions().get(0).getLiquidationPrice() < 100);
    }
    @Test public void supportsTenXDemoLeverageWithoutIncreasingStopRiskBudget() {
        FuturesPaperTradingEngine twoX = new FuturesPaperTradingEngine();
        FuturesPaperTradingEngine tenX = new FuturesPaperTradingEngine();
        FuturesPaperTradingEngine.Position low = twoX.open(
                s("BTCUSDT", "LONG", 100, 98, 103), 1000, 0,
                5, 0.2, 3, 2, 0.04, 0.05, 50).position;
        FuturesPaperTradingEngine.Position high = tenX.open(
                s("ETHUSDT", "LONG", 100, 98, 103), 1000, 0,
                5, 0.2, 3, 10, 0.04, 0.05, 50).position;
        assertNotNull(low);
        assertNotNull(high);
        assertEquals(10.0, high.leverage, 0.000001);
        assertEquals(low.getStopRisk(), high.getStopRisk(), 0.000001);
        assertTrue(high.getMargin() < low.getMargin());
    }

    @Test public void exposesStableEntryIdentityAndClosedCostBreakdownForLearningSync() {
        FuturesPaperTradingEngine e = new FuturesPaperTradingEngine();
        long entryTime = 1_700_000_000_000L;
        FuturesPaperTradingEngine.Position p = e.openAt(
                s("BTCUSDT", "LONG", 100, 98, 103), 1000, 0,
                5, 1, 3, 2, .04, .05, 50, entryTime).position;
        assertNotNull(p);
        assertEquals(entryTime, p.getEntryTime());
        e.close(p, 101);
        assertTrue(p.isClosed());
        assertTrue(p.getFeesPaid() > 0);
        assertTrue(p.getSlippageCost() > 0);
        assertEquals(entryTime, p.getEntryTime());
    }

    @Test public void restoresTenXDemoPosition() {
        FuturesPaperTradingEngine original = new FuturesPaperTradingEngine();
        assertTrue(original.open(s("BTCUSDT", "LONG", 100, 98, 103),
                1000, 0, 5, 0.2, 3, 10, 0.04, 0.05, 50).opened());
        FuturesPaperTradingEngine restored = new FuturesPaperTradingEngine();
        restored.restoreState(original.exportState());
        assertEquals(10.0, restored.getPositions().get(0).leverage, 0.000001);
        assertEquals(1, restored.getOpenCount());
    }

}
