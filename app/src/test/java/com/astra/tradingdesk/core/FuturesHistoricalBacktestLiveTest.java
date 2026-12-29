package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

/**
 * Opt-in integration test against Binance public USDT-M market data.
 * It validates data retrieval and the real backtest execution path, not profitability.
 */
public class FuturesHistoricalBacktestLiveTest {
    @Test public void runsRealBinanceHistoryForThirtySixtyAndNinetyDays() throws Exception {
        org.junit.Assume.assumeTrue("Live Binance test is opt-in",
                "true".equalsIgnoreCase(System.getenv("IRIS_RUN_LIVE_BACKTEST")));

        long now = System.currentTimeMillis();
        long ninetyDays = 90L * 24L * 60L * 60L * 1000L;
        FuturesHistoricalDataProvider.Dataset data =
                FuturesHistoricalDataProvider.fetch("BTCUSDT", now - ninetyDays, now - 1L);

        assertEquals("BTCUSDT", data.symbol);
        assertTrue("90-day 5m history should span at least 89 days",
                data.toTime() - data.fromTime() >= 89L * 24L * 60L * 60L * 1000L);
        assertTrue("Funding history should be populated for BTCUSDT",
                !data.fundingRates.isEmpty());

        for (int days : new int[]{30, 60, 90}) {
            long cutoff = now - days * 24L * 60L * 60L * 1000L;
            List<FuturesBacktestEngine.Candle> h1 = candlesSince(data.oneHour, cutoff);
            List<FuturesBacktestEngine.Candle> m15 = candlesSince(data.fifteenMinutes, cutoff);
            List<FuturesBacktestEngine.Candle> m5 = candlesSince(data.fiveMinutes, cutoff);
            List<FuturesHistoricalDataProvider.FundingRate> funding = fundingSince(data.fundingRates, cutoff);

            assertTrue(days + "d: insufficient 1h candles", h1.size() >= 60);
            assertTrue(days + "d: insufficient 15m candles", m15.size() >= 60);
            assertTrue(days + "d: insufficient 5m candles", m5.size() >= 62);

            FuturesBacktestEngine.Result result = FuturesBacktestEngine.run(
                    "BTCUSDT", h1, m15, m5,
                    FuturesBacktestEngine.Config.conservativeDefaults(), funding);

            assertTrue(days + "d: ending equity must be finite",
                    Double.isFinite(result.endingEquity));
            assertTrue(days + "d: drawdown must be finite and non-negative",
                    Double.isFinite(result.maxDrawdownPct) && result.maxDrawdownPct >= 0);
            assertTrue(days + "d: PnL must be finite", Double.isFinite(result.netPnl));

            System.out.println("IRIS_LIVE_BACKTEST days=" + days
                    + " symbol=BTCUSDT candles_1h=" + h1.size()
                    + " candles_15m=" + m15.size()
                    + " candles_5m=" + m5.size()
                    + " funding_events=" + funding.size()
                    + " trades=" + result.trades.size()
                    + " win_rate_pct=" + result.winRatePct
                    + " net_pnl_usdt=" + result.netPnl
                    + " profit_factor=" + result.profitFactor
                    + " max_drawdown_pct=" + result.maxDrawdownPct
                    + " ending_equity=" + result.endingEquity);
        }
    }

    private static List<FuturesBacktestEngine.Candle> candlesSince(
            List<FuturesBacktestEngine.Candle> source, long cutoff) {
        ArrayList<FuturesBacktestEngine.Candle> result = new ArrayList<>();
        for (FuturesBacktestEngine.Candle candle : source) {
            if (candle.openTime >= cutoff) result.add(candle);
        }
        return result;
    }

    private static List<FuturesHistoricalDataProvider.FundingRate> fundingSince(
            List<FuturesHistoricalDataProvider.FundingRate> source, long cutoff) {
        ArrayList<FuturesHistoricalDataProvider.FundingRate> result = new ArrayList<>();
        for (FuturesHistoricalDataProvider.FundingRate rate : source) {
            if (rate.fundingTime > cutoff) result.add(rate);
        }
        return result;
    }
}
