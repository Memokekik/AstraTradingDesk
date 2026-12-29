package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class FuturesBacktestEngineTest {
    private List<FuturesBacktestEngine.Candle> series(int count, long stepMs) {
        List<FuturesBacktestEngine.Candle> out = new ArrayList<>();
        long start = 1_700_000_000_000L;
        for (int i = 0; i < count; i++) {
            double close = 100.0 + 0.08 * i + 0.5 * Math.sin(i * 1.3);
            double open = close - 0.30;
            out.add(new FuturesBacktestEngine.Candle(start + i * stepMs,
                    start + (i + 1L) * stepMs, open, close + 0.05,
                    open - 0.05, close, 1000));
        }
        return out;
    }

    @Test public void candleRejectsInvalidTimeAndOhlc() {
        try {
            new FuturesBacktestEngine.Candle(100, 100, 10, 11, 9, 10, 1);
            fail("Close time must be after open time");
        } catch (IllegalArgumentException expected) { }
        try {
            new FuturesBacktestEngine.Candle(100, 200, 10, 9, 8, 10, 1);
            fail("High cannot be below open");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void rejectsUnorderedHistoricalCandles() {
        List<FuturesBacktestEngine.Candle> h1 = series(60, 3_600_000L);
        List<FuturesBacktestEngine.Candle> m15 = series(60, 900_000L);
        List<FuturesBacktestEngine.Candle> m5 = series(62, 300_000L);
        m5.set(1, m5.get(0));
        try {
            FuturesBacktestEngine.run("BTCUSDT", h1, m15, m5,
                    FuturesBacktestEngine.Config.conservativeDefaults());
            fail("Duplicate candle times must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void executesOnNextFiveMinuteOpenAndReportsCosts() {
        List<FuturesBacktestEngine.Candle> h1 = series(70, 3_600_000L);
        List<FuturesBacktestEngine.Candle> m15 = series(280, 900_000L);
        List<FuturesBacktestEngine.Candle> m5 = series(850, 300_000L);
        FuturesBacktestEngine.Config config =
                new FuturesBacktestEngine.Config(1000, 0.5, 0.05, 0.05, 0.01);
        FuturesBacktestEngine.Result result =
                FuturesBacktestEngine.run("BTCUSDT", h1, m15, m5, config);

        assertFalse("Synthetic rising market should produce test signals", result.trades.isEmpty());
        FuturesBacktestEngine.Trade first = result.trades.get(0);
        FuturesBacktestEngine.Candle entryBar = null;
        for (FuturesBacktestEngine.Candle candle : m5) {
            if (candle.openTime == first.entryTime) { entryBar = candle; break; }
        }
        assertNotNull(entryBar);
        assertEquals(entryBar.open * 1.0005, first.entryPrice, 0.000001);
        assertTrue(result.maxDrawdownPct >= 0);
        assertTrue(result.endingEquity == result.startingEquity + result.netPnl);
    }

    @Test public void historicalProviderRejectsInvalidSymbolsAndFundingRecords() {
        try {
            FuturesHistoricalDataProvider.validateSymbol("BTCBUSD");
            fail("Only USDT-M symbols are accepted");
        } catch (IllegalArgumentException expected) { }
        try {
            new FuturesHistoricalDataProvider.FundingRate(0L, 0.0001);
            fail("Funding timestamp must be positive");
        } catch (IllegalArgumentException expected) { }
        try {
            new FuturesHistoricalDataProvider.FundingRate(1000L, Double.NaN);
            fail("Funding rate must be finite");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void rejectsDuplicateHistoricalFundingEvents() {
        List<FuturesHistoricalDataProvider.FundingRate> rates = new ArrayList<>();
        rates.add(new FuturesHistoricalDataProvider.FundingRate(2000L, 0.0001));
        rates.add(new FuturesHistoricalDataProvider.FundingRate(2000L, 0.0002));
        try {
            FuturesBacktestEngine.run("BTCUSDT", null, null, null,
                    FuturesBacktestEngine.Config.conservativeDefaults(), rates);
            fail("Duplicate funding event timestamps must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void historicalFundingUsesSignedExchangeRatesAtActualEventTimes() {
        List<FuturesHistoricalDataProvider.FundingRate> rates = new ArrayList<>();
        rates.add(new FuturesHistoricalDataProvider.FundingRate(2000L, 0.0001));
        rates.add(new FuturesHistoricalDataProvider.FundingRate(3000L, -0.0002));
        rates.add(new FuturesHistoricalDataProvider.FundingRate(4000L, 0.0003));

        // Position is open only for the first two events: long pays +0.01% then receives 0.02%.
        double longFunding = FuturesBacktestEngine.calculateHistoricalFunding(
                1000.0, 2.0, true, 1500L, 3500L, rates);
        assertEquals(-0.2, longFunding, 0.000001);

        // A short has the opposite cashflow for the same events.
        double shortFunding = FuturesBacktestEngine.calculateHistoricalFunding(
                1000.0, 2.0, false, 1500L, 3500L, rates);
        assertEquals(0.2, shortFunding, 0.000001);

        // An event at the exact entry timestamp is excluded; the exit boundary is included.
        double boundaryFunding = FuturesBacktestEngine.calculateHistoricalFunding(
                1000.0, 1.0, true, 2000L, 3000L, rates);
        assertEquals(-0.2, boundaryFunding, 0.000001);
    }


    @Test public void historicalFundingUsesEventMarkPriceAndFallsBackWhenMissing() {
        List<FuturesHistoricalDataProvider.FundingRate> withMark = new ArrayList<>();
        withMark.add(new FuturesHistoricalDataProvider.FundingRate(2000L, 0.001, 1200.0));
        double marked = FuturesBacktestEngine.calculateHistoricalFunding(
                1000.0, 2.0, true, 1500L, 2500L, withMark);
        assertEquals(2.4, marked, 0.000001);

        List<FuturesHistoricalDataProvider.FundingRate> withoutMark = new ArrayList<>();
        withoutMark.add(new FuturesHistoricalDataProvider.FundingRate(2000L, 0.001));
        double fallback = FuturesBacktestEngine.calculateHistoricalFunding(
                1000.0, 2.0, true, 1500L, 2500L, withoutMark);
        assertEquals(2.0, fallback, 0.000001);
    }

    @Test public void conservativeDefaultsIncludeFeesSlippageAndFunding() {
        FuturesBacktestEngine.Config c =
                FuturesBacktestEngine.Config.conservativeDefaults();
        assertEquals(0.05, c.feePctPerSide, 0.000001);
        assertEquals(0.05, c.slippagePctPerSide, 0.000001);
        assertEquals(0.01, c.fundingRatePer8h, 0.000001);
        FuturesBacktestEngine.Config negativeFunding =
                new FuturesBacktestEngine.Config(1000, 0.5, 0.05, 0.05, -0.01);
        assertEquals(-0.01, negativeFunding.fundingRatePer8h, 0.000001);
    }
}
