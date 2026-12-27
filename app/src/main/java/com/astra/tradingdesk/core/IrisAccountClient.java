package com.astra.tradingdesk.core;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Account bootstrap client for the independent IRIS-AI service. */
public final class IrisAccountClient {
    public static final class Session {
        public final String accessToken;
        public final String userId;
        public final int expiresIn;
        Session(String accessToken, String userId, int expiresIn) {
            this.accessToken = accessToken;
            this.userId = userId;
            this.expiresIn = expiresIn;
        }
    }

    private final String baseUrl;

    public IrisAccountClient(String baseUrl) {
        String value = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        if (!value.startsWith("https://")) throw new IllegalArgumentException("IRIS sunucu adresi HTTPS olmalı.");
        if (value.length() > 240) throw new IllegalArgumentException("Sunucu adresi çok uzun.");
        this.baseUrl = value;
    }

    public Session login(String username, String password) throws Exception {
        JSONObject body = new JSONObject().put("username", username).put("password", password);
        return authenticate("/v1/auth/login", body);
    }

    public Session register(String username, String password, String registrationKey) throws Exception {
        JSONObject body = new JSONObject().put("username", username).put("password", password);
        if (registrationKey != null && !registrationKey.trim().isEmpty())
            body.put("registration_key", registrationKey.trim());
        return authenticate("/v1/auth/register", body);
    }

    private Session authenticate(String path, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(15000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            int code = connection.getResponseCode();
            String payload = read(code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream());
            if (code < 200 || code >= 300) {
                String detail = "HTTP " + code;
                try { detail = new JSONObject(payload).optString("detail", detail); } catch (Exception ignored) {}
                if (code == 403) detail += " Kayıt anahtarını kontrol et.";
                if (code == 503) detail += " Sunucu hesap kaydına henüz hazır olmayabilir.";
                throw new IllegalStateException(detail);
            }
            JSONObject response = new JSONObject(payload);
            String token = response.optString("access_token", "").trim();
            String userId = response.optString("user_id", "").trim();
            int expires = response.optInt("expires_in", 0);
            if (token.isEmpty() || userId.isEmpty() || expires <= 0)
                throw new IllegalStateException("Sunucunun oturum yanıtı eksik.");
            return new Session(token, userId, expires);
        } finally {
            connection.disconnect();
        }
    }

    private static String read(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                out.append(line);
                if (out.length() > 32000) throw new IllegalStateException("Sunucu yanıtı çok büyük.");
            }
        }
        return out.toString();
    }
}
