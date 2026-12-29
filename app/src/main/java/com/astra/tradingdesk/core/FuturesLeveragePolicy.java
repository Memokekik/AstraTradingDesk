package com.astra.tradingdesk.core;

/**
 * Conservative, signal-quality-based leverage selection for the local Futures demo.
 * Leverage changes required margin only; position size remains bounded by the
 * same fixed stop-risk budget in FuturesPaperTradingEngine.
 */
public final class FuturesLeveragePolicy {
    private FuturesLeveragePolicy() {}

    public static double forSignal(FuturesSignalEngine.Result signal) {
        if (signal == null) return 2.0;
        return select(Math.abs(signal.score), signal.rewardRisk, signal.volumeRatio);
    }

    static double select(int absoluteScore, double rewardRisk, double volumeRatio) {
        if (!Double.isFinite(rewardRisk) || !Double.isFinite(volumeRatio)
                || rewardRisk <= 0 || volumeRatio < 0) return 2.0;
        if (absoluteScore >= 7 && rewardRisk >= 1.8 && volumeRatio >= 1.5) return 10.0;
        if (absoluteScore >= 6 && rewardRisk >= 1.6 && volumeRatio >= 1.2) return 5.0;
        return 2.0;
    }
}
