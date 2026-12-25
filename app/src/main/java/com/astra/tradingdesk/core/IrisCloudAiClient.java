package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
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
import java.security.KeyStore;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Optional cloud reasoning provider for IRIS.
 * API credentials are encrypted at rest with a non-exportable Android Keystore AES key.
 * A mobile client cannot fully protect a user-owned API credential from a compromised device;
 * production deployments should proxy requests through a server-side secret manager.
 */
public final class IrisCloudAiClient {
    private static final String PREFS = "iris_cloud_ai";
    private static final String KEY_CIPHER = "api_key_cipher";
    private static final String KEY_IV = "api_key_iv";
    private static final String KEY_MODEL = "model";
    private static final String KEY_ALIAS = "iris_cloud_ai_aes_v1";
    private static final String DEFAULT_MODEL = "gpt-6.3-astra";
    private static final String ENDPOINT = "https://api.openai.com/v1/responses";
    private final SharedPreferences prefs;

    public IrisCloudAiClient(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized void saveApiKey(String apiKey) throws Exception {
        String value = apiKey == null ? "" : apiKey.trim();
        if (value.length() < 20 || value.contains(" ")) {
            throw new IllegalArgumentException("Geçerli bir API anahtarı gir.");
        }
        byte[] iv;
        byte[] encrypted;
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        iv = cipher.getIV();
        encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
        prefs.edit()
                .putString(KEY_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .apply();
    }

    public synchronized void clearApiKey() {
        prefs.edit().remove(KEY_CIPHER).remove(KEY_IV).apply();
    }

    public synchronized boolean isConfigured() {
        try { return !readApiKey().isEmpty(); }
        catch (Exception ignored) { return false; }
    }

    public synchronized void setModel(String model) {
        String value = model == null ? "" : model.trim();
        if (value.isEmpty() || value.length() > 100) throw new IllegalArgumentException("Model adı geçersiz.");
        prefs.edit().putString(KEY_MODEL, value).apply();
    }

    public synchronized String getModel() {
        return prefs.getString(KEY_MODEL, DEFAULT_MODEL);
    }

    public String askBlocking(String prompt) throws Exception {
        String apiKey = readApiKey();
        if (apiKey.isEmpty()) throw new IllegalStateException("Bulut GPT anahtarı ayarlanmamış.");
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(45000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");

            JSONObject body = new JSONObject();
            body.put("model", getModel());
            body.put("instructions", "Sen IRIS adlı Türkçe piyasa analiz asistanısın. Yalnızca verilen araç çıktısına dayan. Veri, fiyat, emir veya performans uydurma. Teknik sinyalleri kesinlik ya da yatırım garantisi gibi sunma. Gerçek emir gönderme; yalnızca analiz ve demo işlem bağlamında yardımcı ol.");
            body.put("input", prompt == null ? "" : prompt);
            body.put("store", false);
            body.put("max_output_tokens", 500);

            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(bytes);
                output.flush();
            }

            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = readAll(stream);
            JSONObject json = new JSONObject(response);
            if (status < 200 || status >= 300) {
                String message = json.optJSONObject("error") == null
                        ? "HTTP " + status
                        : json.optJSONObject("error").optString("message", "HTTP " + status);
                throw new Exception("Bulut GPT yanıtı: " + message);
            }
            String text = extractOutputText(json);
            if (text.trim().isEmpty()) throw new Exception("Bulut GPT boş yanıt döndürdü.");
            return text.trim();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private synchronized String readApiKey() throws Exception {
        String encryptedText = prefs.getString(KEY_CIPHER, "");
        String ivText = prefs.getString(KEY_IV, "");
        if (encryptedText.isEmpty() || ivText.isEmpty()) return "";
        byte[] encrypted = Base64.decode(encryptedText, Base64.NO_WRAP);
        byte[] iv = Base64.decode(ivText, Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String extractOutputText(JSONObject response) {
        StringBuilder out = new StringBuilder();
        JSONArray items = response.optJSONArray("output");
        if (items == null) return "";
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null || !"message".equals(item.optString("type"))) continue;
            JSONArray content = item.optJSONArray("content");
            if (content == null) continue;
            for (int j = 0; j < content.length(); j++) {
                JSONObject part = content.optJSONObject(j);
                if (part == null) continue;
                String type = part.optString("type");
                if ("output_text".equals(type) || "text".equals(type)) {
                    String value = part.optString("text", "");
                    if (!value.isEmpty()) {
                        if (out.length() > 0) out.append("\n");
                        out.append(value);
                    }
                }
            }
        }
        return out.toString();
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) out.append(line);
        }
        return out.toString();
    }
}
