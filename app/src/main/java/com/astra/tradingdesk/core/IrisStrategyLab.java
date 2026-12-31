package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Reproducible Futures risk/cost scenario comparison over one historical snapshot.
 * It never changes the live/demo strategy or places orders.
 */
public final class IrisStrategyLab {
    private IrisStrategyLab() {}

    public static final class WindowResult {
        public final int days;
        public final int trades;
        public final double netPnl, winRatePct, maxDrawdownPct, profitFactor;
        private WindowResult(int days, FuturesBacktestEngine.Result result) {
            this.days = days;
            this.trades = result.trades.size();
            this.netPnl = result.netPnl;
            this.winRatePct = result.winRatePct;
            this.maxDrawdownPct = result.maxDrawdownPct;
            this.profitFactor = result.profitFactor;
        }
    }

    public static final class ProfileResult {
        public final String name, description;
        public final double riskPct, feePctPerSide, slippagePctPerSide;
        public final List<WindowResult> windows;
        private ProfileResult(Profile profile, List<WindowResult> windows) {
            this.name = profile.name;
            this.description = profile.description;
            this.riskPct = profile.config.riskPct;
            this.feePctPerSide = profile.config.feePctPerSide;
            this.slippagePctPerSide = profile.config.slippagePctPerSide;
            this.windows = Collections.unmodifiableList(new ArrayList<>(windows));
        }
    }

    private static final class Profile {
        final String name, description;
        final FuturesBacktestEngine.Config config;
        Profile(String name, String description, double riskPct,
                double feePctPerSide, double slippagePctPerSide, double maxLeverage) {
            this.name = name;
            this.description = description;
            this.config = new FuturesBacktestEngine.Config(
                    1000.0, riskPct, feePctPerSide, slippagePctPerSide, 0.01, maxLeverage);
        }
    }

    private static List<Profile> profiles() {
        ArrayList<Profile> values = new ArrayList<>();
        values.add(new Profile("DÜŞÜK RİSK", "İşlem başı %0,25 risk", 0.25, 0.05, 0.05, 5.0));
        values.add(new Profile("REFERANS", "İşlem başı %0,50 risk", 0.50, 0.05, 0.05, 10.0));
        values.add(new Profile("YÜKSEK RİSK", "İşlem başı %0,75 risk", 0.75, 0.05, 0.05, 10.0));
        values.add(new Profile("MALİYET STRESİ", "Komisyon %0,08 + kayma %0,10 / taraf", 0.50, 0.08, 0.10, 5.0));
        return Collections.unmodifiableList(values);
    }

    /**
     * Runs every profile against the same downloaded candles and exchange funding events.
     * The 30/60/90-day windows are trailing slices of that single snapshot.
     */
    public static List<ProfileResult> run(FuturesHistoricalDataProvider.Dataset snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("Tarihsel veri seti gerekli.");
        ArrayList<ProfileResult> results = new ArrayList<>();
        for (Profile profile : profiles()) {
            ArrayList<WindowResult> windows = new ArrayList<>();
            for (int days : new int[]{30, 60, 90}) {
                FuturesBacktestEngine.Result result =
                        snapshot.windowDays(days).runBacktest(profile.config);
                windows.add(new WindowResult(days, result));
            }
            results.add(new ProfileResult(profile, windows));
        }
        return Collections.unmodifiableList(results);
    }
}
