package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Deterministic, offline Futures backtest. Signals are evaluated only on candles
 * closed by decisionTime; entries occur at the following 5m candle open.
 * If stop and target are both touched in one candle, stop is assumed first.
 */
public final class FuturesBacktestEngine {
    private static final long FUNDING_INTERVAL_MS = 8L * 60L * 60L * 1000L;

    private FuturesBacktestEngine() {}

    public static final class Candle {
        public final long openTime, closeTime;
        public final double open, high, low, close, volume;

        public Candle(long openTime, long closeTime, double open, double high, double low,
                      double close, double volume) {
            if (openTime <= 0 || closeTime <= openTime || !positive(open) || !positive(high) || !positive(low)
                    || !positive(close) || !Double.isFinite(volume) || volume < 0
                    || high < Math.max(open, close) || low > Math.min(open, close)) {
                throw new IllegalArgumentException("Geçersiz tarihsel mum.");
            }
            this.openTime = openTime; this.closeTime = closeTime;
            this.open = open; this.high = high; this.low = low;
            this.close = close; this.volume = volume;
        }
    }

    public static final class Config {
        public final double startingEquity, riskPct, feePctPerSide,
                slippagePctPerSide, fundingRatePer8h, maxLeverage;
        public Config(double startingEquity, double riskPct, double feePctPerSide,
                      double slippagePctPerSide, double fundingRatePer8h) {
            this(startingEquity, riskPct, feePctPerSide, slippagePctPerSide,
                    fundingRatePer8h, 3.0);
        }
        public Config(double startingEquity, double riskPct, double feePctPerSide,
                      double slippagePctPerSide, double fundingRatePer8h, double maxLeverage) {
            if (!positive(startingEquity) || !positive(riskPct) || riskPct > 2
                    || !validRate(feePctPerSide, 0.5)
                    || !validRate(slippagePctPerSide, 1.0)
                    || !Double.isFinite(fundingRatePer8h) || Math.abs(fundingRatePer8h) > 1.0
                    || !positive(maxLeverage) || maxLeverage > 20.0) {
                throw new IllegalArgumentException("Backtest ayarları geçersiz.");
            }
            this.startingEquity = startingEquity; this.riskPct = riskPct;
            this.feePctPerSide = feePctPerSide;
            this.slippagePctPerSide = slippagePctPerSide;
            this.fundingRatePer8h = fundingRatePer8h;
            this.maxLeverage = maxLeverage;
        }
        public static Config conservativeDefaults() {
            return new Config(1000.0, 0.5, 0.05, 0.05, 0.01, 10.0);
        }
    }

    public static final class Trade {
        public final String direction, exitReason;
        public final long entryTime, exitTime;
        public final double entryPrice, exitPrice, quantity, netPnl, leverage;
        private Trade(String direction, long entryTime, long exitTime, double entryPrice,
                      double exitPrice, double quantity, double netPnl, double leverage, String exitReason) {
            this.direction = direction; this.entryTime = entryTime; this.exitTime = exitTime;
            this.entryPrice = entryPrice; this.exitPrice = exitPrice;
            this.quantity = quantity; this.netPnl = netPnl; this.leverage = leverage;
            this.exitReason = exitReason;
        }
    }

    public static final class Result {
        public final List<Trade> trades;
        public final int wins, losses;
        public final double startingEquity, endingEquity, netPnl, winRatePct,
                maxDrawdownPct, profitFactor;
        /** Realized equity plus closed-candle unrealized equity; not tick-level intrabar drawdown. */
        public final String maxDrawdownBasis = "REALIZED_AND_CLOSED_CANDLE_MARK_TO_MARKET";
        private Result(List<Trade> trades, int wins, int losses, double start,
                       double end, double maxDd, double grossWin, double grossLoss) {
            this.trades = Collections.unmodifiableList(new ArrayList<>(trades));
            this.wins = wins; this.losses = losses; this.startingEquity = start;
            this.endingEquity = end; this.netPnl = end - start;
            this.winRatePct = trades.isEmpty() ? 0 : wins * 100.0 / trades.size();
            this.maxDrawdownPct = maxDd;
            this.profitFactor = grossLoss == 0 ? (grossWin > 0 ? Double.POSITIVE_INFINITY : 0)
                    : grossWin / grossLoss;
        }
    }

    public static Result run(String symbol, List<Candle> h1, List<Candle> m15,
                             List<Candle> m5, Config config) {
        return run(symbol, h1, m15, m5, config, null);
    }

    /** Uses exchange-reported funding events when supplied; null keeps the explicit estimate fallback. */
    public static Result run(String symbol, List<Candle> h1, List<Candle> m15,
                             List<Candle> m5, Config config,
                             List<FuturesHistoricalDataProvider.FundingRate> historicalFundingRates) {
        return run(symbol, h1, m15, m5, config, historicalFundingRates, Long.MIN_VALUE);
    }

    /**
     * Runs signals only from tradingStartTime onward while retaining earlier candles
     * solely as indicator warm-up. The supplied series must already end at the test boundary.
     */
    public static Result run(String symbol, List<Candle> h1, List<Candle> m15,
                             List<Candle> m5, Config config,
                             List<FuturesHistoricalDataProvider.FundingRate> historicalFundingRates,
                             long tradingStartTime) {
        validateFundingRates(historicalFundingRates);
        if (symbol == null || !symbol.matches("[A-Z0-9]{2,20}USDT")
                || config == null) throw new IllegalArgumentException("Sembol veya ayarlar geçersiz.");
        validateSeries(h1); validateSeries(m15); validateSeries(m5);
        if (h1.size() < 60 || m15.size() < 60 || m5.size() < 62) {
            throw new IllegalArgumentException("Her zaman diliminde en az 60 mum gerekli.");
        }

        double equity = config.startingEquity, peak = equity, maxDd = 0;
        double grossWin = 0, grossLoss = 0;
        int wins = 0, losses = 0;
        ArrayList<Trade> trades = new ArrayList<>();
        int h = 0, q = 0;
        for (int i = 1; i < m5.size(); i++) {
            long decisionTime = m5.get(i - 1).closeTime;
            while (h + 1 < h1.size() && h1.get(h + 1).closeTime <= decisionTime) h++;
            while (q + 1 < m15.size() && m15.get(q + 1).closeTime <= decisionTime) q++;
            // Earlier candles are indicator warm-up only; they cannot create test trades.
            if (decisionTime < tradingStartTime || h < 59 || q < 59) continue;

            double[][] a = arrays(h1, h), b = arrays(m15, q), c = arrays(m5, i - 1);
            FuturesSignalEngine.Result signal = FuturesSignalEngine.analyzeMultiTimeframe(
                    symbol, a[0], a[1], a[2], a[3], a[4],
                    b[0], b[1], b[2], b[3], b[4],
                    c[0], c[1], c[2], c[3], c[4]);
            if (signal == null) continue;

            Candle entryCandle = m5.get(i);
            boolean isLong = "LONG".equals(signal.direction);
            double slip = config.slippagePctPerSide / 100.0;
            double entry = entryCandle.open * (isLong ? 1 + slip : 1 - slip);
            double stop = signal.stop, target = signal.target;
            if ((isLong && (stop >= entry || target <= entry))
                    || (!isLong && (stop <= entry || target >= entry))) continue;
            double stopDistance = Math.abs(entry - stop);
            double roundTripCostPerUnit = entry * 2.0
                    * (config.feePctPerSide + config.slippagePctPerSide) / 100.0;
            double riskPerUnit = stopDistance + roundTripCostPerUnit;
            double riskSizedQuantity = equity * config.riskPct / 100.0 / riskPerUnit;
            // Never simulate exposure above the configured account-equity leverage cap.
            double leverage = Math.min(config.maxLeverage, FuturesLeveragePolicy.forSignal(signal));
            double maxNotionalQuantity = equity * leverage / entry;
            double quantity = Math.min(riskSizedQuantity, maxNotionalQuantity);
            if (!positive(quantity)) continue;

            double exit = m5.get(m5.size() - 1).close;
            long exitTime = m5.get(m5.size() - 1).closeTime;
            String reason = "VERİ SONU";
            int exitIndex = m5.size() - 1;
            long entryTime = entryCandle.openTime;
            for (int j = i; j < m5.size(); j++) {
                Candle bar = m5.get(j);
                boolean stopHit = isLong ? bar.low <= stop : bar.high >= stop;
                boolean targetHit = isLong ? bar.high >= target : bar.low <= target;
                if (stopHit) {
                    exit = isLong ? Math.min(bar.open, stop) : Math.max(bar.open, stop);
                    reason = "STOP"; exitTime = bar.closeTime; exitIndex = j; break;
                }
                if (targetHit) {
                    exit = isLong ? Math.max(bar.open, target) : Math.min(bar.open, target);
                    reason = "HEDEF"; exitTime = bar.closeTime; exitIndex = j; break;
                }

                // Track equity at each fully closed candle while the position is open.
                // This captures unrealized drawdown without assuming an intrabar price path.
                double markGross = (bar.close - entry) * quantity * (isLong ? 1.0 : -1.0);
                double markFees = (entry + bar.close) * quantity * config.feePctPerSide / 100.0;
                double markFunding = historicalFundingRates == null
                        ? entry * quantity * config.fundingRatePer8h / 100.0
                            * Math.max(0, bar.closeTime / FUNDING_INTERVAL_MS
                                - entryTime / FUNDING_INTERVAL_MS) * (isLong ? 1.0 : -1.0)
                        : calculateHistoricalFunding(entry, quantity, isLong, entryTime,
                            bar.closeTime, historicalFundingRates);
                double markedEquity = equity + markGross - markFees - markFunding;
                peak = Math.max(peak, markedEquity);
                if (peak > 0) maxDd = Math.max(maxDd,
                        (peak - markedEquity) * 100.0 / peak);
            }
            exit *= isLong ? 1 - slip : 1 + slip;
            double gross = (isLong ? exit - entry : entry - exit) * quantity;
            double fees = (entry + exit) * quantity * config.feePctPerSide / 100.0;
            double funding = historicalFundingRates == null
                    ? entry * quantity * config.fundingRatePer8h / 100.0
                        * Math.max(0, exitTime / FUNDING_INTERVAL_MS - entryTime / FUNDING_INTERVAL_MS)
                        * (isLong ? 1.0 : -1.0)
                    : calculateHistoricalFunding(entry, quantity, isLong, entryTime, exitTime,
                        historicalFundingRates);
            double net = gross - fees - funding;
            equity += net;
            if (net > 0) { wins++; grossWin += net; }
            else { losses++; grossLoss += -net; }
            peak = Math.max(peak, equity);
            if (peak > 0) maxDd = Math.max(maxDd, (peak - equity) * 100.0 / peak);
            trades.add(new Trade(signal.direction, entryCandle.openTime, exitTime,
                    entry, exit, quantity, net, leverage, reason));
            i = Math.max(i, exitIndex);
            if (equity <= 0) break;
        }
        return new Result(trades, wins, losses, config.startingEquity, equity,
                maxDd, grossWin, grossLoss);
    }

    /**
     * Positive result is a funding debit; negative result is a funding credit.
     * Uses Binance's mark price for each event when present; older fixtures fall back to entry.
     */
    static double calculateHistoricalFunding(double entryPrice, double quantity, boolean isLong,
            long entryTime, long exitTime,
            List<FuturesHistoricalDataProvider.FundingRate> rates) {
        double total = 0;
        double direction = isLong ? 1.0 : -1.0;
        for (FuturesHistoricalDataProvider.FundingRate rate : rates) {
            // Funding is charged only while the position is open at the exchange event time.
            if (rate.fundingTime > entryTime && rate.fundingTime <= exitTime) {
                double fundingNotionalPrice = rate.markPrice > 0
                        ? rate.markPrice : entryPrice;
                total += fundingNotionalPrice * quantity * rate.rate * direction;
            }
        }
        return total;
    }

    private static void validateFundingRates(
            List<FuturesHistoricalDataProvider.FundingRate> rates) {
        if (rates == null) return;
        long previous = 0;
        for (FuturesHistoricalDataProvider.FundingRate rate : rates) {
            if (rate == null || rate.fundingTime <= previous) {
                throw new IllegalArgumentException("Fonlama kayıtları zaman sırasına göre ve tekrarsız olmalı.");
            }
            previous = rate.fundingTime;
        }
    }

    private static void validateSeries(List<Candle> candles) {
        if (candles == null) throw new IllegalArgumentException("Mum listesi eksik.");
        long previous = 0;
        for (Candle c : candles) {
            if (c == null || c.closeTime <= previous)
                throw new IllegalArgumentException("Mumlar zaman sırasına göre ve tekrarsız olmalı.");
            previous = c.closeTime;
        }
    }

    // Bound per-candle indicator input to keep a 30-day (8,640 x 5m) run
    // memory-safe on Android. 250 bars provide a long EMA-50 warm-up while
    // keeping the repeated multi-timeframe array copies bounded.
    private static final int MAX_SIGNAL_LOOKBACK = 250;

    private static double[][] arrays(List<Candle> candles, int end) {
        int start = Math.max(0, end + 1 - MAX_SIGNAL_LOOKBACK);
        int n = end - start + 1;
        double[][] out = new double[5][n];
        for (int i = 0; i < n; i++) {
            Candle c = candles.get(start + i);
            out[0][i] = c.open; out[1][i] = c.high; out[2][i] = c.low;
            out[3][i] = c.close; out[4][i] = c.volume;
        }
        return out;
    }

    private static boolean validRate(double value, double max) {
        return Double.isFinite(value) && value >= 0 && value <= max;
    }
    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
