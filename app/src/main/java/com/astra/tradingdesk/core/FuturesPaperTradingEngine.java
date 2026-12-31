package com.astra.tradingdesk.core;

import java.util.*;

/** Local-only USDT-M futures paper simulator. It never submits exchange orders. */
public final class FuturesPaperTradingEngine {
    public static final double SIMULATED_FUNDING_RATE_PER_8H = 0.0001; // 0.01%, illustrative only
    public static final double MAINTENANCE_MARGIN_RATE = 0.005; // simplified 0.5% liquidation model
    private static final long FUNDING_INTERVAL_MS = 8L * 60L * 60L * 1000L;

    public static final class Position {
        public final String symbol, direction;
        public final double quantity, entryPrice, stopPrice, targetPrice, leverage;
        private final double feeRate, slippageRate;
        private final long entryTime;
        private long nextFundingTime;
        private double markPrice, realizedPnl, fundingPaid;
        private boolean closed;
        private String exitReason = "";

        private Position(String symbol, String direction, double quantity, double entry,
                         double stop, double target, double feePct, double slipPct,
                         double leverage, long now) {
            this.symbol = symbol; this.direction = direction; this.quantity = quantity;
            this.entryPrice = entry; this.stopPrice = stop; this.targetPrice = target;
            this.feeRate = feePct / 100.0; this.slippageRate = slipPct / 100.0;
            this.leverage = leverage; this.markPrice = entry; this.entryTime = now;
            this.nextFundingTime = ((now / FUNDING_INTERVAL_MS) + 1L) * FUNDING_INTERVAL_MS;
        }

        public boolean isClosed() { return closed; }
        public double getMarkPrice() { return markPrice; }
        public double getRealizedPnl() { return realizedPnl; }
        public String getExitReason() { return exitReason; }
        /** Initial isolated margin estimate; not a Binance account margin value. */
        public double getMargin() { return quantity * entryPrice / leverage; }
        public double getFundingPaid() { return fundingPaid; }
        public long getEntryTime() { return entryTime; }
        public double getFeesPaid() { return (entryPrice + markPrice) * quantity * feeRate; }
        public double getSlippageCost() { return (entryPrice + markPrice) * quantity * slippageRate; }
        long getNextFundingTimeForTest() { return nextFundingTime; }
        public double getLiquidationPrice() {
            double buffer = 1.0 / leverage - MAINTENANCE_MARGIN_RATE;
            return "LONG".equals(direction) ? entryPrice * (1.0 - buffer)
                    : entryPrice * (1.0 + buffer);
        }
        public double getStopRisk() {
            return closed ? 0 : (Math.abs(entryPrice - stopPrice)
                    + entryPrice * 2.0 * (feeRate + slippageRate)) * quantity;
        }
        public double getUnrealizedPnl() {
            if (closed) return 0;
            double gross = ("LONG".equals(direction) ? markPrice - entryPrice
                    : entryPrice - markPrice) * quantity;
            return gross - (entryPrice + markPrice) * quantity * (feeRate + slippageRate)
                    - fundingPaid;
        }
    }

    public static final class OpenResult {
        public final Position position;
        public final String message;
        private OpenResult(Position p, String message) { this.position = p; this.message = message; }
        public boolean opened() { return position != null; }
    }

    private final ArrayList<Position> positions = new ArrayList<>();
    private double realizedTotal;

    public synchronized OpenResult open(FuturesSignalEngine.Result signal, double equity,
            double dailyPnl, int maxPositions, double riskPct, double totalRiskPct,
            double leverage, double feePct, double slipPct, double maxMarginPct) {
        return openAt(signal, equity, dailyPnl, maxPositions, riskPct, totalRiskPct,
                leverage, feePct, slipPct, maxMarginPct, System.currentTimeMillis());
    }

    synchronized OpenResult openAt(FuturesSignalEngine.Result signal, double equity,
            double dailyPnl, int maxPositions, double riskPct, double totalRiskPct,
            double leverage, double feePct, double slipPct, double maxMarginPct, long now) {
        if (signal == null || !positive(equity) || !Double.isFinite(dailyPnl)
                || maxPositions < 1 || maxPositions > 5 || !positive(riskPct) || riskPct > 1
                || !positive(totalRiskPct) || totalRiskPct > 3 || !positive(leverage) || leverage > 10
                || !Double.isFinite(feePct) || feePct < 0 || feePct > 0.5
                || !Double.isFinite(slipPct) || slipPct < 0 || slipPct > 1
                || !positive(maxMarginPct) || maxMarginPct > 50 || now <= 0)
            throw new IllegalArgumentException("Futures demo risk ayarları geçersiz.");
        if (dailyPnl <= -equity * 0.03) return new OpenResult(null, "Günlük %3 zarar sınırı doldu.");

        int count = 0; double riskUsed = 0, marginUsed = 0;
        for (Position p : positions) if (!p.closed) {
            count++; riskUsed += p.getStopRisk(); marginUsed += p.getMargin();
            if (p.symbol.equalsIgnoreCase(signal.symbol)) return new OpenResult(null, "Bu coinde açık pozisyon var.");
        }
        if (count >= maxPositions) return new OpenResult(null, "En fazla 5 açık pozisyon olabilir.");
        if (!positive(signal.entry) || !positive(Math.abs(signal.entry - signal.stop)))
            return new OpenResult(null, "Sinyal stop mesafesi geçersiz.");

        double lossPerUnit = Math.abs(signal.entry - signal.stop)
                + signal.entry * 2.0 * (feePct + slipPct) / 100.0;
        double riskBudget = equity * riskPct / 100.0;
        double remainingRisk = equity * totalRiskPct / 100.0 - riskUsed;
        double remainingMargin = equity * maxMarginPct / 100.0 - marginUsed;
        double quantity = Math.min(riskBudget / lossPerUnit, remainingRisk / lossPerUnit);
        quantity = Math.min(quantity, remainingMargin * leverage / signal.entry);
        if (!positive(quantity) || quantity * signal.entry < 5)
            return new OpenResult(null, "Toplam risk/teminat sınırı yeni pozisyonu engelledi.");

        Position p = new Position(signal.symbol, signal.direction, quantity, signal.entry,
                signal.stop, signal.target, feePct, slipPct, leverage, now);
        positions.add(p);
        return new OpenResult(p, String.format(Locale.US,
                "%s %s demo açıldı • tahmini stop riski %.2f USDT",
                p.symbol, p.direction, p.getStopRisk()));
    }

    public synchronized List<Position> updatePrice(String symbol, double price) {
        return updatePriceAt(symbol, price, System.currentTimeMillis());
    }

    synchronized List<Position> updatePriceAt(String symbol, double price, long now) {
        if (symbol == null || !positive(price) || now <= 0) return Collections.emptyList();
        ArrayList<Position> closedNow = new ArrayList<>();
        for (Position p : positions) if (!p.closed && p.symbol.equalsIgnoreCase(symbol)) {
            accrueFunding(p, now);
            p.markPrice = price;
            double liquidation = p.getLiquidationPrice();
            boolean liquidated = "LONG".equals(p.direction) ? price <= liquidation : price >= liquidation;
            boolean stop = "LONG".equals(p.direction) ? price <= p.stopPrice : price >= p.stopPrice;
            boolean target = "LONG".equals(p.direction) ? price >= p.targetPrice : price <= p.targetPrice;
            if (liquidated) {
                double exit = liquidation * (1.0 + ("LONG".equals(p.direction)
                        ? -p.slippageRate : p.slippageRate));
                closeInternal(p, exit, "LİKİDASYON");
                closedNow.add(p);
            } else if (stop || target) {
                double exit = price * (1.0 + ("LONG".equals(p.direction)
                        ? -p.slippageRate : p.slippageRate));
                closeInternal(p, exit, stop ? "STOP" : "HEDEF");
                closedNow.add(p);
            }
        }
        return Collections.unmodifiableList(closedNow);
    }

    private static void accrueFunding(Position p, long now) {
        while (p.nextFundingTime > 0 && p.nextFundingTime <= now) {
            double payment = p.markPrice * p.quantity * SIMULATED_FUNDING_RATE_PER_8H;
            p.fundingPaid += "LONG".equals(p.direction) ? payment : -payment;
            p.nextFundingTime += FUNDING_INTERVAL_MS;
        }
    }

    public synchronized double close(Position p, double price) {
        if (p == null || !positions.contains(p) || p.closed || !positive(price))
            throw new IllegalArgumentException("Açık demo pozisyon bulunamadı.");
        accrueFunding(p, System.currentTimeMillis());
        double exit = price * (1.0 + ("LONG".equals(p.direction)
                ? -p.slippageRate : p.slippageRate));
        closeInternal(p, exit, "MANUEL");
        return p.realizedPnl;
    }

    private void closeInternal(Position p, double exit, String reason) {
        double gross = ("LONG".equals(p.direction) ? exit - p.entryPrice
                : p.entryPrice - exit) * p.quantity;
        p.realizedPnl = gross - (p.entryPrice + exit) * p.quantity * p.feeRate
                - p.entryPrice * p.quantity * p.slippageRate - p.fundingPaid;
        p.markPrice = exit; p.closed = true; p.exitReason = reason;
        realizedTotal += p.realizedPnl;
    }

    public synchronized List<Position> getPositions() {
        return Collections.unmodifiableList(new ArrayList<>(positions));
    }
    public synchronized int getOpenCount() {
        int count = 0; for (Position p : positions) if (!p.closed) count++; return count;
    }
    public synchronized double getRealizedTotal() { return realizedTotal; }
    public synchronized double getOpenRisk() {
        double total = 0; for (Position p : positions) total += p.getStopRisk(); return total;
    }
    public synchronized double getUsedMargin() {
        double total = 0; for (Position p : positions) if (!p.closed) total += p.getMargin(); return total;
    }
    public synchronized double getOpenFundingPaid() {
        double total = 0; for (Position p : positions) if (!p.closed) total += p.getFundingPaid(); return total;
    }

    /** New snapshots include funding clocks; legacy 13-field snapshots remain readable. */
    public synchronized String exportState() {
        StringBuilder out = new StringBuilder();
        for (Position p : positions) {
            if (out.length() > 0) out.append('\n');
            out.append(p.symbol).append('|').append(p.direction).append('|').append(p.quantity)
                    .append('|').append(p.entryPrice).append('|').append(p.stopPrice).append('|')
                    .append(p.targetPrice).append('|').append(p.feeRate).append('|')
                    .append(p.slippageRate).append('|').append(p.leverage).append('|')
                    .append(p.markPrice).append('|').append(p.closed).append('|')
                    .append(p.realizedPnl).append('|').append(p.exitReason).append('|')
                    .append(p.entryTime).append('|').append(p.nextFundingTime).append('|')
                    .append(p.fundingPaid);
        }
        return out.toString();
    }

    public synchronized void restoreState(String snapshot) {
        positions.clear(); realizedTotal = 0;
        if (snapshot == null || snapshot.trim().isEmpty()) return;
        HashSet<String> openSymbols = new HashSet<>(); int openCount = 0;
        for (String row : snapshot.split("\\n")) try {
            String[] v = row.split("\\|", -1);
            if ((v.length != 13 && v.length != 16)
                    || !v[0].matches("[A-Z0-9]{2,20}USDT")
                    || !("LONG".equals(v[1]) || "SHORT".equals(v[1]))) continue;
            double quantity = Double.parseDouble(v[2]), entry = Double.parseDouble(v[3]);
            double stop = Double.parseDouble(v[4]), target = Double.parseDouble(v[5]);
            double fee = Double.parseDouble(v[6]) * 100, slip = Double.parseDouble(v[7]) * 100;
            double leverage = Double.parseDouble(v[8]), mark = Double.parseDouble(v[9]);
            double pnl = Double.parseDouble(v[11]);
            if (!("true".equalsIgnoreCase(v[10]) || "false".equalsIgnoreCase(v[10]))) continue;
            boolean closed = Boolean.parseBoolean(v[10]);
            long entryTime = v.length == 16 ? Long.parseLong(v[13]) : System.currentTimeMillis();
            long nextFunding = v.length == 16 ? Long.parseLong(v[14])
                    : ((entryTime / FUNDING_INTERVAL_MS) + 1L) * FUNDING_INTERVAL_MS;
            double fundingPaid = v.length == 16 ? Double.parseDouble(v[15]) : 0;
            if (!positive(quantity) || !positive(entry) || !positive(stop) || !positive(target)
                    || !positive(mark) || !positive(leverage) || leverage > 10
                    || !Double.isFinite(pnl) || !Double.isFinite(fee) || fee < 0 || fee > 0.5
                    || !Double.isFinite(slip) || slip < 0 || slip > 1
                    || entryTime <= 0 || nextFunding <= 0 || !Double.isFinite(fundingPaid)) continue;
            if (("LONG".equals(v[1]) && (stop >= entry || target <= entry))
                    || ("SHORT".equals(v[1]) && (stop <= entry || target >= entry))) continue;
            if (closed && v[12].isEmpty()) continue;
            if (!closed && (pnl != 0 || !v[12].isEmpty())) continue;
            if (!closed && (openCount >= 5 || !openSymbols.add(v[0]))) continue;
            Position p = new Position(v[0], v[1], quantity, entry, stop, target,
                    fee, slip, leverage, entryTime);
            p.markPrice = mark; p.closed = closed; p.realizedPnl = pnl;
            p.exitReason = v[12]; p.nextFundingTime = nextFunding; p.fundingPaid = fundingPaid;
            positions.add(p);
            if (closed) realizedTotal += pnl; else openCount++;
        } catch (Exception ignored) { /* Ignore malformed local records. */ }
    }

    private static boolean positive(double value) { return Double.isFinite(value) && value > 0; }
}
