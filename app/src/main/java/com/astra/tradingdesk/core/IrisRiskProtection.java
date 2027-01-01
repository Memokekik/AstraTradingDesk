package com.astra.tradingdesk.core;

/**
 * Persistent local demo-trading circuit breaker.
 * It never interacts with exchange accounts or submits orders.
 */
public final class IrisRiskProtection {
    public static final double DAILY_LOSS_LIMIT_PERCENT = 3.0;
    public static final double MAX_DRAWDOWN_PERCENT = 6.0;
    public static final double MAX_SINGLE_TRADE_RISK_PERCENT = 1.0;
    public static final double MAX_AGGREGATE_RISK_PERCENT = 3.0;
    public static final double MAX_LEVERAGE = 10.0;

    private String day = "";
    private double dayStartEquity;
    private double peakEquity;
    private boolean dailyLocked;
    private boolean drawdownLocked;
    private boolean emergencyStop;
    private String lockReason = "";

    public synchronized boolean canOpen(String currentDay, double equity, double dailyPnl) {
        update(currentDay, equity, dailyPnl);
        return !emergencyStop && !dailyLocked && !drawdownLocked;
    }

    public synchronized void update(String currentDay, double equity, double dailyPnl) {
        if (currentDay == null || currentDay.trim().isEmpty()
                || !positive(equity) || !Double.isFinite(dailyPnl)) return;
        if (!currentDay.equals(day)) {
            day = currentDay;
            dayStartEquity = equity;
            dailyLocked = false;
            if (lockReason.startsWith("GÜNLÜK")) lockReason = "";
        }
        if (!positive(dayStartEquity)) dayStartEquity = equity;
        if (!positive(peakEquity)) peakEquity = equity;
        if (equity > peakEquity) peakEquity = equity;
        if (dailyPnl <= -dayStartEquity * DAILY_LOSS_LIMIT_PERCENT / 100.0) {
            dailyLocked = true;
            lockReason = "GÜNLÜK ZARAR SINIRI (%3) DOLDU";
        }
        if (peakEquity > 0 && equity <= peakEquity * (1.0 - MAX_DRAWDOWN_PERCENT / 100.0)) {
            drawdownLocked = true;
            lockReason = "MAKSİMUM DÜŞÜŞ SINIRI (%6) DOLDU";
        }
    }

    public synchronized void setEmergencyStop(boolean enabled) {
        emergencyStop = enabled;
        if (enabled) lockReason = "ACİL DURDURMA ETKİN";
        else if (!dailyLocked && !drawdownLocked) lockReason = "";
    }

    /** Explicit operator reset; caller must ensure no open positions remain. */
    public synchronized void reset(String currentDay, double equity) {
        if (!positive(equity)) throw new IllegalArgumentException("Sıfırlama özkaynağı geçersiz.");
        day = currentDay == null ? "" : currentDay;
        dayStartEquity = equity;
        peakEquity = equity;
        dailyLocked = false;
        drawdownLocked = false;
        emergencyStop = false;
        lockReason = "";
    }

    public synchronized boolean isLocked() {
        return emergencyStop || dailyLocked || drawdownLocked;
    }
    public synchronized boolean isEmergencyStop() { return emergencyStop; }
    public synchronized boolean isDailyLocked() { return dailyLocked; }
    public synchronized boolean isDrawdownLocked() { return drawdownLocked; }
    public synchronized double getPeakEquity() { return peakEquity; }
    public synchronized double getDayStartEquity() { return dayStartEquity; }
    public synchronized double getDrawdownPercent(double equity) {
        if (!positive(peakEquity) || !Double.isFinite(equity)) return 0;
        return Math.max(0, (peakEquity - equity) / peakEquity * 100.0);
    }
    public synchronized String getLockReason() { return lockReason; }

    public synchronized String exportState() {
        return day + "|" + dayStartEquity + "|" + peakEquity + "|" + dailyLocked
                + "|" + drawdownLocked + "|" + emergencyStop + "|" + lockReason.replace("|", "/");
    }

    public synchronized void restoreState(String snapshot) {
        day = ""; dayStartEquity = 0; peakEquity = 0;
        dailyLocked = false; drawdownLocked = false; emergencyStop = false; lockReason = "";
        if (snapshot == null || snapshot.trim().isEmpty()) return;
        try {
            String[] v = snapshot.split("\\|", -1);
            if (v.length != 7) return;
            double start = Double.parseDouble(v[1]), peak = Double.parseDouble(v[2]);
            if (!Double.isFinite(start) || start < 0 || !Double.isFinite(peak) || peak < 0) return;
            day = v[0]; dayStartEquity = start; peakEquity = peak;
            dailyLocked = Boolean.parseBoolean(v[3]);
            drawdownLocked = Boolean.parseBoolean(v[4]);
            emergencyStop = Boolean.parseBoolean(v[5]);
            lockReason = v[6];
        } catch (RuntimeException ignored) {
            day = ""; dayStartEquity = 0; peakEquity = 0;
            dailyLocked = false; drawdownLocked = false; emergencyStop = false; lockReason = "";
        }
    }

    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
