package com.astra.tradingdesk.core;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Downloads up to 90+ days of closed USDT-M Futures candles and the exchange's historical
 * funding-rate events. Uses public Binance endpoints; no API key is required.
 * Call from a worker thread, never the Android main thread.
 */
public final class FuturesHistoricalDataProvider {
    private static final String BASE = "https://fapi.binance.com";
    private static final int KLINE_LIMIT = 1500;
    private static final int MAX_CANDLES_PER_INTERVAL = 30000;
    private static final int FUNDING_LIMIT = 1000;
    private static final int MAX_FUNDING_EVENTS = 10000;
    private static final int CONNECT_TIMEOUT_MS = 12000;
    private static final int READ_TIMEOUT_MS = 20000;

    private FuturesHistoricalDataProvider() {}

    public static final class FundingRate {
        public final long fundingTime;
        /** Binance rate as a decimal fraction, e.g. 0.0001 means 0.01%. */
        public final double rate;
        /** Exchange mark price at the funding timestamp; zero means unavailable. */
        public final double markPrice;

        /** Backward-compatible constructor for fixtures without mark-price data. */
        public FundingRate(long fundingTime, double rate) {
            this(fundingTime, rate, 0.0);
        }

        public FundingRate(long fundingTime, double rate, double markPrice) {
            if (fundingTime <= 0 || !Double.isFinite(rate) || Math.abs(rate) > 0.1
                    || !Double.isFinite(markPrice) || markPrice < 0
                    || markPrice > 0 && !Double.isFinite(markPrice)) {
                throw new IllegalArgumentException("Geçersiz fonlama kaydı.");
            }
            this.fundingTime = fundingTime;
            this.rate = rate;
            this.markPrice = markPrice;
        }
    }

    public static final class Dataset {
        public final String symbol;
        public final List<FuturesBacktestEngine.Candle> oneHour;
        public final List<FuturesBacktestEngine.Candle> fifteenMinutes;
        public final List<FuturesBacktestEngine.Candle> fiveMinutes;
        public final List<FundingRate> fundingRates;
        public final long fetchedAt;
        Dataset(String symbol, List<FuturesBacktestEngine.Candle> h1,
                        List<FuturesBacktestEngine.Candle> m15,
                        List<FuturesBacktestEngine.Candle> m5,
                        List<FundingRate> funding, long fetchedAt) {
            this.symbol = symbol;
            this.oneHour = Collections.unmodifiableList(h1);
            this.fifteenMinutes = Collections.unmodifiableList(m15);
            this.fiveMinutes = Collections.unmodifiableList(m5);
            this.fundingRates = Collections.unmodifiableList(funding);
            this.fetchedAt = fetchedAt;
        }
        public long fromTime() { return fiveMinutes.get(0).openTime; }
        public long toTime() { return fiveMinutes.get(fiveMinutes.size() - 1).closeTime; }

        /**
         * Creates a trailing closed-candle window from this 90-day download.
         * This lets IRIS compare 30/60/90 days from one consistent data snapshot.
         */
        public Dataset windowDays(int days) {
            if (days != 30 && days != 60 && days != 90) {
                throw new IllegalArgumentException("Yalnızca 30, 60 veya 90 günlük pencere desteklenir.");
            }
            long cutoff = toTime() - days * 24L * 60L * 60L * 1000L;
            ArrayList<FuturesBacktestEngine.Candle> h1 = candlesFrom(oneHour, cutoff);
            ArrayList<FuturesBacktestEngine.Candle> m15 = candlesFrom(fifteenMinutes, cutoff);
            ArrayList<FuturesBacktestEngine.Candle> m5 = candlesFrom(fiveMinutes, cutoff);
            if (h1.size() < 60 || m15.size() < 60 || m5.size() < 62) {
                throw new IllegalStateException(days + " günlük karşılaştırma için yeterli kapanmış mum yok.");
            }
            long first = m5.get(0).openTime;
            long last = m5.get(m5.size() - 1).closeTime;
            ArrayList<FundingRate> funding = new ArrayList<>();
            for (FundingRate rate : fundingRates) {
                if (rate.fundingTime >= first && rate.fundingTime <= last) funding.add(rate);
            }
            return new Dataset(symbol, h1, m15, m5, funding, fetchedAt);
        }

        private static ArrayList<FuturesBacktestEngine.Candle> candlesFrom(
                List<FuturesBacktestEngine.Candle> source, long cutoff) {
            ArrayList<FuturesBacktestEngine.Candle> result = new ArrayList<>();
            for (FuturesBacktestEngine.Candle candle : source) {
                if (candle.openTime >= cutoff) result.add(candle);
            }
            return result;
        }

        /** Runs the offline backtest with the exact historical funding events in this dataset. */
        public FuturesBacktestEngine.Result runBacktest(FuturesBacktestEngine.Config config) {
            return FuturesBacktestEngine.run(symbol, oneHour, fifteenMinutes, fiveMinutes,
                    config, fundingRates);
        }


        /**
         * Runs a strictly forward test. Pre-start candles are retained for indicator warm-up,
         * but only entries after testStartTime are allowed; all series are clipped at testEndTime.
         */
        public FuturesBacktestEngine.Result runBacktestFrom(long testStartTime, long testEndTime,
                FuturesBacktestEngine.Config config) {
            if (testStartTime <= fromTime() || testEndTime <= testStartTime || testEndTime > toTime()) {
                throw new IllegalArgumentException("İleri test tarih aralığı veri kümesinin dışında.");
            }
            ArrayList<FuturesBacktestEngine.Candle> h1 = candlesUntil(oneHour, testEndTime);
            ArrayList<FuturesBacktestEngine.Candle> m15 = candlesUntil(fifteenMinutes, testEndTime);
            ArrayList<FuturesBacktestEngine.Candle> m5 = candlesUntil(fiveMinutes, testEndTime);
            if (h1.size() < 60 || m15.size() < 60 || m5.size() < 62) {
                throw new IllegalStateException("İleri test için yeterli kapanmış mum yok.");
            }
            ArrayList<FundingRate> funding = new ArrayList<>();
            for (FundingRate rate : fundingRates) {
                if (rate.fundingTime > testStartTime && rate.fundingTime <= testEndTime) funding.add(rate);
            }
            return FuturesBacktestEngine.run(symbol, h1, m15, m5, config, funding, testStartTime);
        }

        private static ArrayList<FuturesBacktestEngine.Candle> candlesUntil(
                List<FuturesBacktestEngine.Candle> source, long endTime) {
            ArrayList<FuturesBacktestEngine.Candle> result = new ArrayList<>();
            for (FuturesBacktestEngine.Candle candle : source) {
                if (candle.closeTime <= endTime) result.add(candle);
            }
            return result;
        }
    }

    /** Fetches up to 1500 closed candles per interval and all funding events in the 5m window. */
    public static Dataset fetch(String symbol, long startTime, long endTime) throws Exception {
        validateSymbol(symbol);
        if (startTime <= 0 || endTime <= startTime) {
            throw new IllegalArgumentException("Tarih aralığı geçersiz.");
        }
        long now = System.currentTimeMillis();
        long safeEnd = Math.min(endTime, now - 1);
        if (safeEnd <= startTime) throw new IllegalArgumentException("Seçilen aralıkta kapanmış mum yok.");

        List<FuturesBacktestEngine.Candle> h1 = fetchKlines(symbol, "1h", startTime, safeEnd, now);
        List<FuturesBacktestEngine.Candle> m15 = fetchKlines(symbol, "15m", startTime, safeEnd, now);
        List<FuturesBacktestEngine.Candle> m5 = fetchKlines(symbol, "5m", startTime, safeEnd, now);
        if (h1.size() < 60 || m15.size() < 60 || m5.size() < 62) {
            throw new IllegalStateException("Backtest için yeterli kapanmış mum alınamadı. Aralığı genişletin.");
        }
        long fundingStart = m5.get(0).openTime;
        long fundingEnd = m5.get(m5.size() - 1).closeTime;
        List<FundingRate> funding = fetchFundingRates(symbol, fundingStart, fundingEnd);
        return new Dataset(symbol, h1, m15, m5, funding, now);
    }

    static void validateSymbol(String symbol) {
        if (symbol == null || !symbol.matches("[A-Z0-9]{2,20}USDT")) {
            throw new IllegalArgumentException("Yalnızca geçerli USDT pariteleri desteklenir.");
        }
    }

    private static List<FuturesBacktestEngine.Candle> fetchKlines(
            String symbol, String interval, long start, long end, long now) throws Exception {
        ArrayList<FuturesBacktestEngine.Candle> out = new ArrayList<>();
        long cursor = start;
        while (cursor <= end && out.size() < MAX_CANDLES_PER_INTERVAL) {
            String path = "/fapi/v1/klines?symbol=" + symbol + "&interval=" + interval
                    + "&startTime=" + cursor + "&endTime=" + end + "&limit=" + KLINE_LIMIT;
            JSONArray page = new JSONArray(request(path));
            if (page.length() == 0) break;
            long lastOpen = -1;
            for (int i = 0; i < page.length(); i++) {
                JSONArray row = page.getJSONArray(i);
                long openTime = row.getLong(0);
                long closeTime = row.getLong(6);
                if (closeTime >= now || closeTime > end) continue; // discard live/incomplete candles
                out.add(new FuturesBacktestEngine.Candle(openTime, closeTime,
                        row.getDouble(1), row.getDouble(2), row.getDouble(3),
                        row.getDouble(4), row.getDouble(5)));
                lastOpen = Math.max(lastOpen, openTime);
            }
            if (page.length() < KLINE_LIMIT || lastOpen < 0) break;
            long next = lastOpen + 1;
            if (next <= cursor) throw new IllegalStateException("Binance mum sayfalaması ilerlemedi.");
            cursor = next;
        }
        return out;
    }

    private static List<FundingRate> fetchFundingRates(String symbol, long start, long end)
            throws Exception {
        ArrayList<FundingRate> out = new ArrayList<>();
        long cursor = start;
        while (cursor <= end && out.size() < MAX_FUNDING_EVENTS) {
            String path = "/fapi/v1/fundingRate?symbol=" + symbol + "&startTime=" + cursor
                    + "&endTime=" + end + "&limit=" + FUNDING_LIMIT;
            JSONArray page = new JSONArray(request(path));
            if (page.length() == 0) break;
            long lastTime = -1;
            for (int i = 0; i < page.length(); i++) {
                JSONObject row = page.getJSONObject(i);
                long time = row.getLong("fundingTime");
                if (time < start || time > end) continue;
                double markPrice = row.has("markPrice") && !row.isNull("markPrice")
                        ? row.getDouble("markPrice") : 0.0;
                out.add(new FundingRate(time, row.getDouble("fundingRate"), markPrice));
                lastTime = Math.max(lastTime, time);
            }
            if (page.length() < FUNDING_LIMIT || lastTime < 0) break;
            long next = lastTime + 1;
            if (next <= cursor) throw new IllegalStateException("Binance fonlama sayfalaması ilerlemedi.");
            cursor = next;
        }
        Collections.sort(out, (a, b) -> Long.compare(a.fundingTime, b.fundingTime));
        return out;
    }

    private static String request(String path) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(BASE + path).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "IRIS-Backtest/1.0");
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            StringBuilder body = new StringBuilder();
            if (stream != null) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
            }
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Binance API HTTP " + status + ": "
                        + body.substring(0, Math.min(body.length(), 240)));
            }
            return body.toString();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
