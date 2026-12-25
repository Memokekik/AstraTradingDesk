package com.astra.tradingdesk.core;

import java.util.Locale;

/**
 * On-device, deterministic agent router. No API key, cloud model, or subscription.
 * It converts natural-language requests into a small, permission-bounded tool set.
 */
public final class AstraAgentEngine {
    private AstraAgentEngine() {}

    public enum Intent { SCAN_1H, MARKET_STATUS, ANALYZE_SYMBOL, HELP }

    public static final class Request {
        public final Intent intent;
        public final String symbol;
        Request(Intent intent, String symbol) { this.intent=intent; this.symbol=symbol; }
    }

    private static boolean isCommonTurkishWord(String token) {
        return java.util.Arrays.asList("NASILSIN","MERHABA","SELAM","GUNAYDIN","IYI","AKSAM","TESSEKKUR","SAGOL","LUTFEN","ANLAT","ACIKLA","YARDIM","TAMAM","EVET","HAYIR","NEDEN","NASIL","NE","YAP","BANA","SEN","BEN","ASTRA","KARDES","BRO").contains(token);
    }

    public static Request understand(String message) {
        String q = message == null ? "" : message.trim().toUpperCase(Locale.ROOT)
                .replace("İ","I").replace("Ş","S").replace("Ğ","G")
                .replace("Ü","U").replace("Ö","O").replace("Ç","C");
        if (q.isEmpty() || q.contains("YARDIM") || q.contains("NE YAP") || q.equals("HELP"))
            return new Request(Intent.HELP, "");
        if (q.contains("TARA") || q.contains("FIRSAT") || q.contains("SINYAL") || q.contains("COIN BUL") || q.equals("BASLA") || (q.contains("IRIS") && q.contains("BASLA")))
            return new Request(Intent.SCAN_1H, "");
        if (q.contains("PIYASA") || q.contains("BTC") && q.contains("ETH") || q.contains("DURUM"))
            return new Request(Intent.MARKET_STATUS, "");
        String[] tokens=q.split("[^A-Z0-9]+");
        for (String token : tokens) {
            if (token.matches("[A-Z0-9]{2,15}USDT")) return new Request(Intent.ANALYZE_SYMBOL, token);
        }
        boolean explicitAnalysis = q.contains("ANALIZ") || q.contains("GRAFIK") || q.contains("PARITE");
        if (tokens.length == 1 && tokens[0].matches("[A-Z0-9]{2,12}") && !isCommonTurkishWord(tokens[0]))
            return new Request(Intent.ANALYZE_SYMBOL, tokens[0]+"USDT");
        if (explicitAnalysis) {
            for (String token : tokens) {
                if (token.matches("[A-Z0-9]{2,12}") && !token.equals("ANALIZ") && !token.equals("ET"))
                    return new Request(Intent.ANALYZE_SYMBOL, token+"USDT");
            }
        }
        return new Request(Intent.HELP, "");
    }
}
