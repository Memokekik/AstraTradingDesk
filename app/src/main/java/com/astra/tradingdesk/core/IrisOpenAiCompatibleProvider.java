package com.astra.tradingdesk.core;

import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Bounded HTTPS adapter for providers exposing the OpenAI chat-completions shape. */
public abstract class IrisOpenAiCompatibleProvider implements IrisAiProvider {
    private final IrisProviderKeyStore keys;
    private final String endpoint;
    private final String model;

    protected IrisOpenAiCompatibleProvider(IrisProviderKeyStore keys, String endpoint, String model) {
        this.keys = keys; this.endpoint = endpoint; this.model = model;
    }

    @Override public boolean isConfigured() {
        try { return !keys.get(id()).isEmpty(); } catch (Exception e) { return false; }
    }

    @Override public String generate(String prompt) throws Exception {
        String key = keys.get(id());
        if (key.isEmpty()) throw new IllegalStateException(id() + " API anahtarı tanımlı değil.");
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("temperature", 0.2);
        body.put("max_tokens", 450);
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content",
                "You are an independent analyst for IRIS. Do not invent market data, do not execute trades. State uncertainty."));
        messages.put(new JSONObject().put("role", "user").put("content", prompt));
        body.put("messages", messages);
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(endpoint).openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(25000);
            c.setDoOutput(true); c.setRequestProperty("Authorization", "Bearer " + key);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            int code = c.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String response = read(stream);
            if (code < 200 || code >= 300) throw new IllegalStateException(id() + " HTTP " + code + ": " + response);
            JSONObject json = new JSONObject(response);
            JSONArray choices = json.optJSONArray("choices");
            if (choices == null || choices.length() == 0) throw new IllegalStateException(id() + " boş yanıt verdi.");
            String result = choices.getJSONObject(0).optJSONObject("message").optString("content", "").trim();
            if (result.isEmpty()) throw new IllegalStateException(id() + " metin yanıtı üretmedi.");
            return result;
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
