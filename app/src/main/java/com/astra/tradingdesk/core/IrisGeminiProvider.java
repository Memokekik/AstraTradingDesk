package com.astra.tradingdesk.core;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Gemini REST adapter. API usage is subject to Google's current free-tier limits and terms. */
public final class IrisGeminiProvider implements IrisAiProvider {
    private final IrisProviderKeyStore keys;
    public IrisGeminiProvider(IrisProviderKeyStore keys) { this.keys = keys; }
    @Override public String id() { return "gemini"; }
    @Override public String role() { return "Kripto teknik analiz ve formasyon uzmanı; kripto dışı görevlerde araştırma uzmanı"; }
    @Override public boolean isConfigured() { try { return !keys.get(id()).isEmpty(); } catch (Exception e) { return false; } }

    @Override public String generate(String prompt) throws Exception {
        String key = keys.get(id());
        if (key.isEmpty()) throw new IllegalStateException("Gemini API anahtarı tanımlı değil.");
        URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent");
        JSONObject part = new JSONObject().put("text", "IRIS için bağımsız analiz yap. Piyasa verisi uydurma, işlem gerçekleştirme, belirsizliği açıkla.\n\n" + prompt);
        JSONObject body = new JSONObject().put("contents", new JSONArray().put(new JSONObject().put("parts", new JSONArray().put(part))));
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) url.openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(25000);
            c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8"); c.setRequestProperty("x-goog-api-key", key);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            int code = c.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String response = read(stream);
            if (code < 200 || code >= 300) throw new IllegalStateException("Gemini HTTP " + code + ": " + response);
            JSONArray candidates = new JSONObject(response).optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) throw new IllegalStateException("Gemini boş yanıt verdi.");
            JSONArray parts = candidates.getJSONObject(0).optJSONObject("content").optJSONArray("parts");
            StringBuilder result = new StringBuilder();
            if (parts != null) for (int i = 0; i < parts.length(); i++) result.append(parts.getJSONObject(i).optString("text", ""));
            if (result.toString().trim().isEmpty()) throw new IllegalStateException("Gemini metin yanıtı üretmedi.");
            return result.toString().trim();
        } finally { if (c != null) c.disconnect(); }
    }

    private static String read(InputStream stream) throws Exception {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder b = new StringBuilder(); String line;
            while ((line = reader.readLine()) != null) { b.append(line); if (b.length() > 60000) throw new IllegalStateException("Yanıt boyutu sınırı aşıldı."); }
            return b.toString();
        }
    }
}
