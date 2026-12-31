package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Retrospective demo-trade intelligence. Produces evidence-qualified lessons only;
 * it never changes strategy, signals, leverage, risk limits, or order permissions.
 */
public final class IrisLearningIntelligence {
    public static final int MIN_GROUP_SAMPLES = 5;

    public static final class Trade {
        public final String market, symbol, direction, exitReason;
        public final double netPnl, costs;

        public Trade(String market, String symbol, String direction, String exitReason,
                     double netPnl, double costs) {
            this.market=clean(market);
            this.symbol=clean(symbol);
            this.direction=clean(direction);
            this.exitReason=clean(exitReason);
            this.netPnl=netPnl;
            this.costs=costs;
        }
    }

    private static final class Stats {
        int count, wins, stops;
        double net, costs, grossWins, grossLosses;
        void add(Trade t) {
            count++;
            if (t.netPnl > 0) { wins++; grossWins += t.netPnl; }
            else if (t.netPnl < 0) grossLosses += Math.abs(t.netPnl);
            if ("STOP".equals(t.exitReason)) stops++;
            net += t.netPnl;
            costs += t.costs;
        }
        double winRate() { return count == 0 ? 0 : 100.0 * wins / count; }
        double profitFactor() {
            if (grossLosses == 0) return grossWins > 0 ? Double.POSITIVE_INFINITY : 0;
            return grossWins / grossLosses;
        }
    }

    private IrisLearningIntelligence() {}

    public static String summarize(List<Trade> source) {
        ArrayList<Trade> trades = new ArrayList<>();
        if (source != null) for (Trade t : source) if (valid(t)) trades.add(t);
        if (trades.isEmpty())
            return "Henüz analiz edilecek kapanmış demo işlemi yok. IRIS işlem sonuçları geldikçe öğrenme raporunu oluşturacak.";

        Stats total = new Stats();
        Map<String, Stats> marketDirection = new LinkedHashMap<>();
        Map<String, Stats> symbolDirection = new LinkedHashMap<>();
        Map<String, Stats> exits = new LinkedHashMap<>();
        for (Trade t : trades) {
            total.add(t);
            add(marketDirection, t.market + " " + t.direction, t);
            add(symbolDirection, t.market + " " + t.symbol + " " + t.direction, t);
            add(exits, t.market + " " + t.direction + " " + t.exitReason, t);
        }

        StringBuilder out = new StringBuilder("IRIS ÖĞRENME ZEKÂSI\n");
        out.append(String.format(Locale.US,
                "Toplam %d kapanan demo • Net P/L %+.2f USDT • Pozitif %.1f%% • Maliyet %.2f USDT\n",
                total.count, total.net, total.winRate(), total.costs));
        out.append("PİYASA / YÖN DERSLERİ\n");
        boolean supported = false;
        for (Map.Entry<String, Stats> entry : marketDirection.entrySet()) {
            Stats s = entry.getValue();
            if (s.count < MIN_GROUP_SAMPLES) continue;
            supported = true;
            out.append(String.format(Locale.US, "%s: %d işlem, ort. %+.2f USDT, pozitif %.1f%%, PF %s. ",
                    entry.getKey(), s.count, s.net / s.count, s.winRate(), pf(s.profitFactor())));
            if (s.net < 0 && s.stops >= Math.ceil(s.count * 0.6))
                out.append("Tekrarlayan stop-kayıp kümesi; koşullar ayrıca incelenmeli.\n");
            else if (s.net < 0) out.append("Negatif geçmiş örneklem; dikkat.\n");
            else if (s.net > 0) out.append("Pozitif geçmiş örneklem; bağımsız doğrulama gerekli.\n");
            else out.append("Başa baş geçmiş örneklem.\n");
        }
        if (!supported)
            out.append("Yön/piyasa gruplarında sonuç çıkarmak için grup başına en az 5 kapanmış işlem gerekiyor.\n");

        ArrayList<Map.Entry<String, Stats>> symbolRows = new ArrayList<>(symbolDirection.entrySet());
        symbolRows.removeIf(e -> e.getValue().count < MIN_GROUP_SAMPLES);
        symbolRows.sort(Comparator.comparingDouble(e -> e.getValue().net / e.getValue().count));
        if (!symbolRows.isEmpty()) {
            out.append("SEMBOL BAZLI TEKRARLAR\n");
            int shown = 0;
            for (Map.Entry<String, Stats> e : symbolRows) {
                if (shown++ == 3) break;
                Stats s = e.getValue();
                out.append(String.format(Locale.US, "%s: %d işlem, net %+.2f USDT, pozitif %.1f%%. ",
                        e.getKey(), s.count, s.net, s.winRate()));
                out.append(s.net < 0 ? "Zayıf geçmiş küme.\n" : "Geçmiş sonuç pozitif/başa baş.\n");
            }
        }

        out.append("ÇIKIŞ NEDENİ DAĞILIMI\n");
        boolean exitSupported = false;
        for (Map.Entry<String, Stats> e : exits.entrySet()) {
            Stats s = e.getValue();
            if (s.count < MIN_GROUP_SAMPLES) continue;
            exitSupported = true;
            out.append(String.format(Locale.US, "%s: %d işlem, net %+.2f USDT.\n",
                    e.getKey(), s.count, s.net));
        }
        if (!exitSupported) out.append("Çıkış nedeni gruplarında henüz 5 örnek yok.\n");
        out.append("Not: Net P/L işlem maliyetlerini zaten içerir; maliyet ayrıca bilgi amaçlı gösterilir. Bu rapor geçmiş demo verisidir, gelecek kârı tahmin etmez ve otomatik strateji/risk değişikliği yapmaz.");
        return out.toString();
    }

    private static void add(Map<String, Stats> map, String key, Trade trade) {
        Stats stats = map.get(key);
        if (stats == null) { stats = new Stats(); map.put(key, stats); }
        stats.add(trade);
    }

    private static String pf(double value) {
        return Double.isInfinite(value) ? "∞" : String.format(Locale.US, "%.2f", value);
    }

    private static boolean valid(Trade t) {
        return t != null && ("SPOT".equals(t.market) || "FUTURES".equals(t.market))
                && !t.symbol.isEmpty()
                && ("LONG".equals(t.direction) || "SHORT".equals(t.direction))
                && !t.exitReason.isEmpty()
                && Double.isFinite(t.netPnl) && Double.isFinite(t.costs) && t.costs >= 0;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
