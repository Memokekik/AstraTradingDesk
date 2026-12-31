package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Expanding-history walk-forward validation. The strategy is fixed in advance:
 * earlier candles warm indicators, while each fold can trade only in its later
 * 15-day validation segment. No parameter fitting or order placement occurs.
 */
public final class IrisWalkForwardValidator {
    private static final long DAY = 24L * 60L * 60L * 1000L;
    private static final int[] VALIDATION_START_DAYS = {30, 45, 60, 75};
    private static final int VALIDATION_DAYS = 15;

    private IrisWalkForwardValidator() {}

    public static final class FoldResult {
        public final int startDay, endDay, trades, wins;
        public final double netPnl, winRatePct, maxDrawdownPct;
        private FoldResult(int startDay, int endDay, FuturesBacktestEngine.Result result) {
            this.startDay = startDay;
            this.endDay = endDay;
            this.trades = result.trades.size();
            this.wins = result.wins;
            this.netPnl = result.netPnl;
            this.winRatePct = result.winRatePct;
            this.maxDrawdownPct = result.maxDrawdownPct;
        }
    }

    public static final class ProfileResult {
        public final String name;
        public final double riskPct, feePctPerSide, slippagePctPerSide;
        public final List<FoldResult> folds;
        public final int totalTrades, totalWins;
        public final double totalNetPnl, maxFoldDrawdownPct, combinedWinRatePct;
        private ProfileResult(String name, FuturesBacktestEngine.Config config, List<FoldResult> folds) {
            this.name = name;
            this.riskPct = config.riskPct;
            this.feePctPerSide = config.feePctPerSide;
            this.slippagePctPerSide = config.slippagePctPerSide;
            this.folds = Collections.unmodifiableList(new ArrayList<>(folds));
            int trades = 0, wins = 0;
            double pnl = 0, drawdown = 0;
            for (FoldResult fold : folds) {
                trades += fold.trades;
                wins += fold.wins;
                pnl += fold.netPnl;
                drawdown = Math.max(drawdown, fold.maxDrawdownPct);
            }
            this.totalTrades = trades;
            this.totalWins = wins;
            this.totalNetPnl = pnl;
            this.maxFoldDrawdownPct = drawdown;
            this.combinedWinRatePct = trades == 0 ? 0 : wins * 100.0 / trades;
        }
    }

    private static final class Profile {
        final String name;
        final FuturesBacktestEngine.Config config;
        Profile(String name, double risk, double fee, double slippage, double leverage) {
            this.name = name;
            this.config = new FuturesBacktestEngine.Config(1000.0, risk, fee, slippage, 0.01, leverage);
        }
    }

    private static List<Profile> profiles() {
        ArrayList<Profile> values = new ArrayList<>();
        values.add(new Profile("DÜŞÜK RİSK", 0.25, 0.05, 0.05, 5.0));
        values.add(new Profile("REFERANS", 0.50, 0.05, 0.05, 10.0));
        values.add(new Profile("YÜKSEK RİSK", 0.75, 0.05, 0.05, 10.0));
        values.add(new Profile("MALİYET STRESİ", 0.50, 0.08, 0.10, 5.0));
        return Collections.unmodifiableList(values);
    }

    /** Four consecutive 15-day out-of-sample folds after a 30-day warm-up period. */
    public static List<ProfileResult> run(FuturesHistoricalDataProvider.Dataset snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("90 günlük tarihsel veri gerekli.");
        if (snapshot.toTime() - snapshot.fromTime() < 89L * DAY) {
            throw new IllegalArgumentException("Walk-forward için en az 89 günlük kesintisiz veri gerekli.");
        }
        ArrayList<ProfileResult> results = new ArrayList<>();
        long origin = snapshot.fromTime();
        for (Profile profile : profiles()) {
            ArrayList<FoldResult> folds = new ArrayList<>();
            for (int startDay : VALIDATION_START_DAYS) {
                long start = origin + startDay * DAY;
                long end = origin + (startDay + VALIDATION_DAYS) * DAY;
                end = Math.min(end, snapshot.toTime());
                if (end <= start) continue;
                FuturesBacktestEngine.Result result = snapshot.runBacktestFrom(start, end, profile.config);
                folds.add(new FoldResult(startDay, startDay + VALIDATION_DAYS, result));
            }
            if (folds.size() != VALIDATION_START_DAYS.length) {
                throw new IllegalStateException("Dört ileri test penceresi tamamlanamadı.");
            }
            results.add(new ProfileResult(profile.name, profile.config, folds));
        }
        return Collections.unmodifiableList(results);
    }

    static int[] validationStartDaysForTest() {
        return VALIDATION_START_DAYS.clone();
    }
}
