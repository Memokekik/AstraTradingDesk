package com.astra.tradingdesk.core;

import org.junit.Test;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import static org.junit.Assert.*;

/**
 * Opt-in integration test using Binance's official public data archive.
 * Unlike the REST API, data.binance.vision serves downloadable historical files.
 * This validates retrieval and engine execution, never profitability.
 */
public class FuturesHistoricalBacktestLiveTest {
    private static final String ARCHIVE = "https://data.binance.vision/data/futures/um/";

    @Test public void runsRealBinanceHistoryForThirtySixtyAndNinetyDays() throws Exception {
        org.junit.Assume.assumeTrue("Live Binance archive test is opt-in",
                "true".equalsIgnoreCase(System.getenv("IRIS_RUN_LIVE_BACKTEST")));

        // Binance publishes fundingRate archives monthly; the current partial month may not exist.
        // Anchor all three windows to the latest completed calendar month for complete funding coverage.
        YearMonth lastArchivedMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
        long coverageEnd = lastArchivedMonth.atEndOfMonth().atTime(23, 59, 59, 999_000_000)
                .toInstant(ZoneOffset.UTC).toEpochMilli();
        long start = coverageEnd - 90L * 24L * 60L * 60L * 1000L;
        List<FuturesBacktestEngine.Candle> h1 = fetchKlines("1h", start, coverageEnd);
        List<FuturesBacktestEngine.Candle> m15 = fetchKlines("15m", start, coverageEnd);
        List<FuturesBacktestEngine.Candle> m5 = fetchKlines("5m", start, coverageEnd);
        List<FuturesHistoricalDataProvider.FundingRate> funding = fetchFunding(start, coverageEnd);

        assertTrue("90-day 1h archive is incomplete: " + h1.size(), h1.size() >= 2100);
        assertTrue("90-day 15m archive is incomplete: " + m15.size(), m15.size() >= 8400);
        assertTrue("90-day 5m archive is incomplete: " + m5.size(), m5.size() >= 25000);
        assertTrue("Historical funding archive is empty", !funding.isEmpty());

        for (int days : new int[]{30, 60, 90}) {
            long cutoff = coverageEnd - days * 24L * 60L * 60L * 1000L;
            List<FuturesBacktestEngine.Candle> a = candlesSince(h1, cutoff);
            List<FuturesBacktestEngine.Candle> b = candlesSince(m15, cutoff);
            List<FuturesBacktestEngine.Candle> c = candlesSince(m5, cutoff);
            List<FuturesHistoricalDataProvider.FundingRate> f = fundingSince(funding, cutoff);
            assertTrue(days + "d: insufficient 1h candles", a.size() >= days * 22L);
            assertTrue(days + "d: insufficient 15m candles", b.size() >= days * 88L);
            assertTrue(days + "d: insufficient 5m candles", c.size() >= days * 280L);
            assertTrue(days + "d: insufficient funding events", f.size() >= days * 2L);

            FuturesBacktestEngine.Result result = FuturesBacktestEngine.run(
                    "BTCUSDT", a, b, c,
                    FuturesBacktestEngine.Config.conservativeDefaults(), f);
            assertTrue(days + "d: ending equity must be finite", Double.isFinite(result.endingEquity));
            assertTrue(days + "d: drawdown must be finite and non-negative",
                    Double.isFinite(result.maxDrawdownPct) && result.maxDrawdownPct >= 0);
            assertTrue(days + "d: PnL must be finite", Double.isFinite(result.netPnl));
            System.out.println("IRIS_BINANCE_VISION_BACKTEST days=" + days
                    + " symbol=BTCUSDT candles_1h=" + a.size()
                    + " candles_15m=" + b.size() + " candles_5m=" + c.size()
                    + " funding_events=" + f.size() + " trades=" + result.trades.size()
                    + " win_rate_pct=" + result.winRatePct + " net_pnl_usdt=" + result.netPnl
                    + " profit_factor=" + result.profitFactor
                    + " max_drawdown_pct=" + result.maxDrawdownPct
                    + " ending_equity=" + result.endingEquity
                    + " window_end_utc=" + Instant.ofEpochMilli(coverageEnd));
            logTradeDiagnostics(days, result);
        }
    }

    private static List<FuturesBacktestEngine.Candle> fetchKlines(
            String interval, long start, long end) throws Exception {
        ArrayList<FuturesBacktestEngine.Candle> out = new ArrayList<>();
        YearMonth month = YearMonth.from(Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC));
        YearMonth last = YearMonth.from(Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC));
        while (!month.isAfter(last)) {
            String file = "BTCUSDT-" + interval + "-" + month + ".zip";
            String path = "monthly/klines/BTCUSDT/" + interval + "/" + file;
            List<String> rows = downloadCsv(path, true);
            if (rows == null) {
                // The current month's monthly archive may not have been published yet.
                for (int day = 1; day <= month.lengthOfMonth(); day++) {
                    long dayStart = month.atDay(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
                    if (dayStart > end) break;
                    String date = month + "-" + String.format(java.util.Locale.US, "%02d", day);
                    rows = downloadCsv("daily/klines/BTCUSDT/" + interval
                            + "/BTCUSDT-" + interval + "-" + date + ".zip", false);
                    if (rows != null) addKlines(out, rows, start, end);
                }
            } else {
                addKlines(out, rows, start, end);
            }
            month = month.plusMonths(1);
        }
        Collections.sort(out, (x, y) -> Long.compare(x.openTime, y.openTime));
        return out;
    }

    private static void addKlines(List<FuturesBacktestEngine.Candle> out,
                                  List<String> rows, long start, long end) {
        for (String line : rows) {
            String[] p = line.split(",", -1);
            if (p.length < 7 || !isLong(p[0])) continue; // header, if present
            long open = Long.parseLong(p[0]);
            long close = Long.parseLong(p[6]);
            if (open < start || close > end || close >= System.currentTimeMillis()) continue;
            out.add(new FuturesBacktestEngine.Candle(open, close,
                    Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                    Double.parseDouble(p[3]), Double.parseDouble(p[4]),
                    Double.parseDouble(p[5])));
        }
    }

    private static List<FuturesHistoricalDataProvider.FundingRate> fetchFunding(
            long start, long end) throws Exception {
        ArrayList<FuturesHistoricalDataProvider.FundingRate> out = new ArrayList<>();
        YearMonth month = YearMonth.from(Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC));
        YearMonth last = YearMonth.from(Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC));
        while (!month.isAfter(last)) {
            String file = "BTCUSDT-fundingRate-" + month + ".zip";
            List<String> rows = downloadCsv("monthly/fundingRate/BTCUSDT/" + file, false);
            if (rows != null) {
                addFundingRows(out, rows, start, end);
            } else {
                // Some months are not published as a monthly bundle. Fall back to official daily archives.
                int foundDays = 0;
                for (int day = 1; day <= month.lengthOfMonth(); day++) {
                    long dayStart = month.atDay(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
                    if (dayStart > end) break;
                    String date = month + "-" + String.format(java.util.Locale.US, "%02d", day);
                    List<String> daily = downloadCsv("daily/fundingRate/BTCUSDT/"
                            + "BTCUSDT-fundingRate-" + date + ".zip", false);
                    if (daily != null) {
                        foundDays++;
                        addFundingRows(out, daily, start, end);
                    }
                }
                if (foundDays == 0) {
                    throw new IllegalStateException("Binance Vision aylık/günlük fonlama arşivi bulunamadı: " + file);
                }
            }
            month = month.plusMonths(1);
        }
        Collections.sort(out, (x, y) -> Long.compare(x.fundingTime, y.fundingTime));
        return out;
    }

    private static void addFundingRows(
            List<FuturesHistoricalDataProvider.FundingRate> out,
            List<String> rows, long start, long end) {
        for (String line : rows) {
            String[] p = line.split(",", -1);
            if (p.length < 3 || !isLong(p[0])) continue; // CSV header
            long time = Long.parseLong(p[0]);
            if (time >= start && time <= end) {
                out.add(new FuturesHistoricalDataProvider.FundingRate(
                        time, Double.parseDouble(p[2])));
            }
        }
    }

    /** Returns null only for HTTP 404; other failures are surfaced with URL and status. */
    private static List<String> downloadCsv(String relativePath, boolean dailyFallback) throws Exception {
        String url = ARCHIVE + relativePath;
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "IRIS-Backtest/1.0");
        try {
            int status = connection.getResponseCode();
            if (status == 404) return null;
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Binance Vision HTTP " + status + " for " + url);
            }
            byte[] bytes;
            try (java.io.InputStream in = connection.getInputStream();
                 java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream()) {
                byte[] chunk = new byte[16384];
                int n;
                while ((n = in.read(chunk)) != -1) buffer.write(chunk, 0, n);
                bytes = buffer.toByteArray();
            }
            ArrayList<String> rows = new ArrayList<>();
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
                ZipEntry entry = zip.getNextEntry();
                if (entry == null) throw new IllegalStateException("Boş Binance ZIP arşivi: " + url);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                        zip, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) rows.add(line);
                }
            }
            return rows;
        } finally {
            connection.disconnect();
        }
    }

    private static boolean isLong(String value) {
        try { Long.parseLong(value); return true; } catch (Exception ignored) { return false; }
    }

    private static List<FuturesBacktestEngine.Candle> candlesSince(
            List<FuturesBacktestEngine.Candle> source, long cutoff) {
        ArrayList<FuturesBacktestEngine.Candle> result = new ArrayList<>();
        for (FuturesBacktestEngine.Candle candle : source) if (candle.openTime >= cutoff) result.add(candle);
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

    /** Adds direction and exit-reason attribution for diagnosing losing backtests. */
    private static void logTradeDiagnostics(int days, FuturesBacktestEngine.Result result) {
        int longs = 0, shorts = 0, stops = 0, targets = 0, dataEnd = 0;
        int twoX = 0, fiveX = 0, tenX = 0;
        double longPnl = 0, shortPnl = 0, stopPnl = 0, targetPnl = 0, dataEndPnl = 0;
        for (FuturesBacktestEngine.Trade trade : result.trades) {
            if (trade.leverage == 2.0) twoX++;
            else if (trade.leverage == 5.0) fiveX++;
            else if (trade.leverage == 10.0) tenX++;
            else throw new AssertionError("Unexpected adaptive leverage: " + trade.leverage);
            if ("LONG".equals(trade.direction)) { longs++; longPnl += trade.netPnl; }
            else if ("SHORT".equals(trade.direction)) { shorts++; shortPnl += trade.netPnl; }
            if ("STOP".equals(trade.exitReason)) { stops++; stopPnl += trade.netPnl; }
            else if ("HEDEF".equals(trade.exitReason)) { targets++; targetPnl += trade.netPnl; }
            else if ("VERİ SONU".equals(trade.exitReason)) { dataEnd++; dataEndPnl += trade.netPnl; }
        }
        System.out.println("IRIS_BACKTEST_DIAGNOSTICS days=" + days
                + " long_trades=" + longs + " long_net_pnl_usdt=" + longPnl
                + " short_trades=" + shorts + " short_net_pnl_usdt=" + shortPnl
                + " stop_exits=" + stops + " stop_net_pnl_usdt=" + stopPnl
                + " target_exits=" + targets + " target_net_pnl_usdt=" + targetPnl
                + " data_end_exits=" + dataEnd + " data_end_net_pnl_usdt=" + dataEndPnl
                + " leverage_2x=" + twoX + " leverage_5x=" + fiveX + " leverage_10x=" + tenX);
        if (longs + shorts != result.trades.size() || stops + targets + dataEnd != result.trades.size()) {
            throw new AssertionError("Trade diagnostics do not reconcile with total trades");
        }
    }
}
