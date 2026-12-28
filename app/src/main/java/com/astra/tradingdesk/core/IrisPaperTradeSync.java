package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Queues closed spot demo trades locally and syncs them to the authenticated IRIS account. */
public final class IrisPaperTradeSync {
    private static final String PREFS = "iris_paper_trade_sync_v1";
    private static final String KEY = "pending";
    private static final int MAX_PENDING = 250;
    private final Context context;
    private final SharedPreferences queuePrefs;

    public IrisPaperTradeSync(Context context) {
        this.context = context.getApplicationContext();
        this.queuePrefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public synchronized void enqueue(JSONObject trade) throws Exception {
        if (trade == null || trade.optString("trade_id", "").trim().isEmpty()) {
            throw new IllegalArgumentException("Geçersiz demo işlem kaydı.");
        }
        JSONArray old = readQueue();
        for (int i = 0; i < old.length(); i++) {
            JSONObject item = old.optJSONObject(i);
            if (item != null && trade.optString("trade_id").equals(item.optString("trade_id"))) return;
        }
        old.put(new JSONObject(trade.toString()));
        JSONArray trimmed = new JSONArray();
        int start = Math.max(0, old.length() - MAX_PENDING);
        for (int i = start; i < old.length(); i++) trimmed.put(old.opt(i));
        if (!queuePrefs.edit().putString(KEY, trimmed.toString()).commit()) {
            throw new IllegalStateException("Demo öğrenme kuyruğu kaydedilemedi.");
        }
    }

    /** Call only from a background thread. Unsent records remain queued after network/auth errors. */
    public synchronized void flush() {
        try {
            IrisProviderKeyStore secrets = new IrisProviderKeyStore(context);
            String baseUrl = secrets.get("iris_server_url").trim().replaceAll("/+$", "");
            String token = secrets.get("iris_account_access_token").trim();
            String ownerId = context.getSharedPreferences("iris_multi_agent_settings", Context.MODE_PRIVATE)
                    .getString("iris_account_user_id", "").trim();
            if (!baseUrl.startsWith("https://") || token.isEmpty() || ownerId.isEmpty()) return;

            JSONArray queue = readQueue();
            int i = 0;
            while (i < queue.length()) {
                JSONObject item = queue.optJSONObject(i);
                if (item == null) { i++; continue; }
                String boundOwner = item.optString("owner_id", "").trim();
                if (!boundOwner.isEmpty() && !boundOwner.equalsIgnoreCase(ownerId)) { i++; continue; }
                item.put("owner_id", ownerId);
                if (!saveQueue(queue)) return;

                HttpURLConnection connection = null;
                int code;
                try {
                    connection = (HttpURLConnection) new URL(baseUrl + "/v1/learning/paper-trades").openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(12000);
                    connection.setReadTimeout(15000);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    connection.setRequestProperty("Accept", "application/json");
                    connection.setRequestProperty("Authorization", "Bearer " + token);
                    byte[] body = item.toString().getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(body.length);
                    try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                    code = connection.getResponseCode();
                    InputStream response = code >= 200 && code < 300
                            ? connection.getInputStream() : connection.getErrorStream();
                    if (response != null) {
                        byte[] buffer = new byte[1024];
                        while (response.read(buffer) != -1) { /* Drain response before disconnect. */ }
                        response.close();
                    }
                } catch (Exception networkError) {
                    return;
                } finally {
                    if (connection != null) connection.disconnect();
                }

                // 409 means the same idempotent trade was already stored.
                if ((code >= 200 && code < 300) || code == 409) {
                    JSONArray remaining = new JSONArray();
                    for (int j = 0; j < queue.length(); j++) {
                        JSONObject candidate = queue.optJSONObject(j);
                        if (candidate == null || !item.optString("trade_id").equals(candidate.optString("trade_id"))) {
                            remaining.put(candidate);
                        }
                    }
                    queue = remaining;
                    if (!saveQueue(queue)) return;
                } else if (code == 401 || code == 403) {
                    return;
                } else {
                    return;
                }
            }
        } catch (Exception ignored) {
            // Keep queued trades for the next foreground retry.
        }
    }

    public synchronized int pendingCount() { return readQueue().length(); }

    private JSONArray readQueue() {
        try { return new JSONArray(queuePrefs.getString(KEY, "[]")); }
        catch (Exception ignored) { return new JSONArray(); }
    }

    private boolean saveQueue(JSONArray queue) {
        return queuePrefs.edit().putString(KEY, queue.toString()).commit();
    }
}
