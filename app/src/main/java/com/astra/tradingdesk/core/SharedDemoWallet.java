package com.astra.tradingdesk.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One local-only cash ledger shared by Spot and Futures paper trading.
 * Reservations lock capital/margin; closing releases the reservation and
 * records the position's net realized PnL exactly once.
 */
public final class SharedDemoWallet {
    public enum Market { SPOT, FUTURES }

    private static final class Reservation {
        final Market market;
        final double amount;
        Reservation(Market market, double amount) { this.market = market; this.amount = amount; }
    }

    private final Map<String, Reservation> reservations = new LinkedHashMap<>();
    private double initialBalance = 1000.0;
    private double realizedPnl;

    public SharedDemoWallet() { }

    public synchronized boolean reserveSpot(String positionId, double cashRequired) {
        return reserve(Market.SPOT, positionId, cashRequired);
    }

    public synchronized boolean reserveFutures(String positionId, double marginRequired) {
        return reserve(Market.FUTURES, positionId, marginRequired);
    }

    private boolean reserve(Market market, String positionId, double amount) {
        if (!validId(positionId) || !positive(amount) || reservations.containsKey(positionId))
            return false;
        if (amount > getAvailableBalance() + 1e-8) return false;
        reservations.put(positionId, new Reservation(market, amount));
        return true;
    }

    public synchronized boolean closeSpot(String positionId, double netRealizedPnl) {
        return settle(Market.SPOT, positionId, netRealizedPnl);
    }

    public synchronized boolean closeFutures(String positionId, double netRealizedPnl) {
        return settle(Market.FUTURES, positionId, netRealizedPnl);
    }

    private boolean settle(Market market, String positionId, double netRealizedPnl) {
        Reservation reservation = reservations.get(positionId);
        if (reservation == null || reservation.market != market || !Double.isFinite(netRealizedPnl))
            return false;
        double nextRealized = realizedPnl + netRealizedPnl;
        if (!Double.isFinite(nextRealized) || initialBalance + nextRealized < -1e-8)
            return false;
        reservations.remove(positionId);
        realizedPnl = nextRealized;
        return true;
    }

    public synchronized boolean hasReservation(String positionId) {
        return reservations.containsKey(positionId);
    }

    public synchronized double getReservedSpot() { return reserved(Market.SPOT); }
    public synchronized double getReservedFutures() { return reserved(Market.FUTURES); }
    public synchronized double getTotalReserved() { return getReservedSpot() + getReservedFutures(); }
    private double reserved(Market market) {
        double total = 0;
        for (Reservation r : reservations.values()) if (r.market == market) total += r.amount;
        return total;
    }

    public synchronized double getAvailableBalance() {
        return Math.max(0, initialBalance + realizedPnl - getTotalReserved());
    }

    public synchronized double getEquity(double unrealizedPnl) {
        if (!Double.isFinite(unrealizedPnl)) throw new IllegalArgumentException("Gerçekleşmemiş P/L geçersiz.");
        return initialBalance + realizedPnl + unrealizedPnl;
    }

    public synchronized double getInitialBalance() { return initialBalance; }
    public synchronized double getRealizedPnl() { return realizedPnl; }
    public synchronized int getOpenReservationCount() { return reservations.size(); }

    public synchronized void reset(double balance) {
        if (!positive(balance) || balance > 1_000_000_000.0)
            throw new IllegalArgumentException("Ortak demo kasa bakiyesi geçersiz.");
        if (!reservations.isEmpty())
            throw new IllegalStateException("Ortak demo kasada açık işlem varken sıfırlama yapılamaz.");
        initialBalance = balance;
        realizedPnl = 0;
    }

    /** Stable, credential-free local snapshot. */
    public synchronized String exportState() {
        StringBuilder out = new StringBuilder();
        out.append("@SHARED|").append(initialBalance).append('|').append(realizedPnl);
        for (Map.Entry<String, Reservation> entry : reservations.entrySet()) {
            Reservation r = entry.getValue();
            out.append('\n').append(r.market.name()).append('|').append(entry.getKey())
                    .append('|').append(r.amount);
        }
        return out.toString();
    }

    /** Restores valid rows only and rejects duplicate reservation identifiers. */
    public synchronized void restoreState(String snapshot) {
        reservations.clear();
        initialBalance = 1000.0;
        realizedPnl = 0;
        if (snapshot == null || snapshot.trim().isEmpty()) return;
        boolean header = false;
        for (String row : snapshot.split("\\n")) {
            try {
                String[] fields = row.split("\\|", -1);
                if (fields.length == 3 && "@SHARED".equals(fields[0])) {
                    double initial = Double.parseDouble(fields[1]);
                    double realized = Double.parseDouble(fields[2]);
                    if (positive(initial) && initial <= 1_000_000_000.0
                            && Double.isFinite(realized) && initial + realized >= 0) {
                        initialBalance = initial;
                        realizedPnl = realized;
                        header = true;
                    }
                    continue;
                }
                if (!header || fields.length != 3) continue;
                Market market = Market.valueOf(fields[0]);
                String id = fields[1];
                double amount = Double.parseDouble(fields[2]);
                if (validId(id) && positive(amount) && !reservations.containsKey(id)
                        && amount <= initialBalance + realizedPnl + 1e-8)
                    reservations.put(id, new Reservation(market, amount));
            } catch (Exception ignored) { /* Ignore malformed local snapshot rows. */ }
        }
        if (getTotalReserved() > initialBalance + realizedPnl + 1e-8) {
            reservations.clear();
        }
    }

    private static boolean validId(String id) {
        return id != null && id.matches("[A-Za-z0-9._:-]{1,100}");
    }
    private static boolean positive(double value) {
        return Double.isFinite(value) && value > 0;
    }
}
