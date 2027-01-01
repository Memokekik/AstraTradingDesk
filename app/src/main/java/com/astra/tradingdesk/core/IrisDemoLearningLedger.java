package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bounded, local-only ledger for closed demo outcomes.
 * It survives clearing the visible position history and app restarts.
 */
public final class IrisDemoLearningLedger {
    public static final int MAX_RECORDS = 2000;
    private final LinkedHashMap<String, IrisDemoAdaptiveLearning.Trade> records = new LinkedHashMap<>();

    public synchronized boolean record(IrisDemoAdaptiveLearning.Trade trade) {
        if (!valid(trade)) return false;
        boolean added = !records.containsKey(trade.id);
        records.put(trade.id, trade);
        while (records.size() > MAX_RECORDS) {
            String oldest = records.keySet().iterator().next();
            records.remove(oldest);
        }
        return added;
    }

    public synchronized void recordAll(List<IrisDemoAdaptiveLearning.Trade> trades) {
        if (trades == null) return;
        for (IrisDemoAdaptiveLearning.Trade trade : trades) record(trade);
    }

    public synchronized List<IrisDemoAdaptiveLearning.Trade> getTrades() {
        return new ArrayList<>(records.values());
    }

    public synchronized int size() {
        return records.size();
    }

    /** Compact SharedPreferences-safe snapshot; no credentials or network data are stored. */
    public synchronized String exportState() {
        StringBuilder out = new StringBuilder();
        for (IrisDemoAdaptiveLearning.Trade t : records.values()) {
            if (out.length() > 0) out.append('\n');
            out.append(field(t.id)).append('|').append(t.market).append('|').append(t.direction)
                    .append('|').append(field(t.exitReason)).append('|')
                    .append(Double.toString(t.netPnl)).append('|')
                    .append(Double.toString(t.costs)).append('|')
                    .append(Double.toString(t.leverage));
        }
        return out.toString();
    }

    /** Invalid or legacy rows are skipped without discarding valid records. */
    public synchronized void restoreState(String snapshot) {
        records.clear();
        if (snapshot == null || snapshot.trim().isEmpty()) return;
        for (String row : snapshot.split("\\n")) {
            try {
                String[] v = row.split("\\|", -1);
                if (v.length != 7) continue;
                IrisDemoAdaptiveLearning.Trade trade = new IrisDemoAdaptiveLearning.Trade(
                        v[0], v[1], v[2], v[3],
                        Double.parseDouble(v[4]), Double.parseDouble(v[5]), Double.parseDouble(v[6]));
                record(trade);
            } catch (RuntimeException ignored) {
                // Ignore malformed persisted rows and keep the remaining ledger usable.
            }
        }
    }

    private static boolean valid(IrisDemoAdaptiveLearning.Trade t) {
        return t != null && !t.id.isEmpty()
                && ("SPOT".equals(t.market) || "FUTURES".equals(t.market))
                && ("LONG".equals(t.direction) || "SHORT".equals(t.direction))
                && !t.exitReason.isEmpty()
                && Double.isFinite(t.netPnl)
                && Double.isFinite(t.costs) && t.costs >= 0
                && Double.isFinite(t.leverage) && t.leverage >= 1 && t.leverage <= 10;
    }

    private static String field(String value) {
        return value == null ? "" : value.replace('|', '/').replace('\n', ' ').replace('\r', ' ').trim();
    }
}
