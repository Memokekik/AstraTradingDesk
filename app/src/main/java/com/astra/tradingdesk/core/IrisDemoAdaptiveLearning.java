package com.astra.tradingdesk.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * L-stage feedback engine for closed demo trades.
 * It groups observed outcomes and emits conservative review suggestions only.
 * It never changes risk, strategy parameters, leverage, or order permissions.
 */
public final class IrisDemoAdaptiveLearning {
    public static final int MIN_GROUP_SAMPLES = 5;

    public static final class Trade {
        public final String id, market, direction, exitReason;
        public final double netPnl, costs, leverage;

        public Trade(String id, String market, String direction, String exitReason,
                     double netPnl, double costs, double leverage) {
            this.id = clean(id);
            this.market = clean(market);
            this.direction = clean(direction);
            this.exitReason = clean(exitReason);
            this.netPnl = netPnl;
            this.costs = costs;
            this.leverage = leverage;
        }
    }

    private static final class Group {
        int count, wins;
        double netPnl, costs;
        void add(Trade t) {
            count++;
            if (t.netPnl > 0) wins++;
            netPnl += t.netPnl;
            costs += t.costs;
        }
    }

    private IrisDemoAdaptiveLearning() {}

    public static String summarize(List<Trade> source) {
        Map<String, Trade> unique = new LinkedHashMap<>();
        if (source != null) for (Trade t : source) if (valid(t)) unique.put(t.id, t);
        if (unique.isEmpty()) {
            return "IRIS L • DEMO ADAPTİF ÖĞRENME\nHenüz kapanmış demo işlemi yok. "
                    + "Spot ve Futures demo sonuçları kapandıkça öğrenme değerlendirmesine alınır.";
        }

        int wins = 0;
        double totalNet = 0, totalCosts = 0;
        Map<String, Group> groups = new LinkedHashMap<>();
        for (Trade t : unique.values()) {
            if (t.netPnl > 0) wins++;
            totalNet += t.netPnl;
            totalCosts += t.costs;
            String leverageBand = t.leverage >= 8.0 ? "8-10x"
                    : t.leverage >= 4.0 ? "4-5x" : "1-2x";
            String key = t.market + " " + t.direction + " • " + t.exitReason + " • " + leverageBand;
            Group group = groups.get(key);
            if (group == null) { group = new Group(); groups.put(key, group); }
            group.add(t);
        }

        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.US,
                "Kapanan demo: %d • Pozitif: %d/%d (%.1f%%) • Net P/L: %+.2f USDT • Maliyet: %.2f USDT\n",
                unique.size(), wins, unique.size(), 100.0 * wins / unique.size(), totalNet, totalCosts));
        out.append("ÖĞRENİLEN GRUPLAR / GERİ BİLDİRİM\n");
        boolean enough = false;
        for (Map.Entry<String, Group> entry : groups.entrySet()) {
            Group g = entry.getValue();
            if (g.count < MIN_GROUP_SAMPLES) continue;
            enough = true;
            double average = g.netPnl / g.count;
            out.append(String.format(Locale.US,
                    "%s: %d işlem • net %+.2f USDT • ort. %+.3f USDT • pozitif %d/%d. ",
                    entry.getKey(), g.count, g.netPnl, average, g.wins, g.count));
            if (g.netPnl < 0) {
                out.append("GERİ BİLDİRİM: Bu grupta yeni demo riskini gözden geçir; testte risk büyüklüğünü yarıya indirerek ayrıca karşılaştır. Otomatik uygulanmadı.\n");
            } else {
                out.append("GERİ BİLDİRİM: Mevcut demo riskini artırma; aynı koşullarda gözlem toplamaya devam et.\n");
            }
        }
        if (!enough) {
            out.append("Gruplar için en az 5 kapanmış örnek gerekir; henüz otomatik veya sayısal uyarlama önerisi yok.\n");
        }
        out.append("Güvenlik: Bu motor yalnızca demo geçmişini değerlendirir. Canlı strateji, kaldıraç, risk limiti veya emir ayarını değiştirmez.");
        return out.toString();
    }

    private static boolean valid(Trade t) {
        return t != null && !t.id.isEmpty()
                && ("SPOT".equals(t.market) || "FUTURES".equals(t.market))
                && ("LONG".equals(t.direction) || "SHORT".equals(t.direction))
                && !t.exitReason.isEmpty()
                && Double.isFinite(t.netPnl) && Double.isFinite(t.costs) && t.costs >= 0
                && Double.isFinite(t.leverage) && t.leverage >= 1 && t.leverage <= 10;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
