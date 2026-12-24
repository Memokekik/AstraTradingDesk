package com.astra.tradingdesk.core;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;

/** Downloads and tracks the optional offline Turkish GGUF model in app-specific storage. */
public final class AstraModelManager {
    public static final String MODEL_NAME = "qwen2.5-1.5b-instruct-q4_k_m.gguf";
    private static final String MODEL_URL =
            "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf";
    private static final String PREFS = "astra_local_model";
    private static final String KEY_DOWNLOAD_ID = "download_id";
    private static final long MIN_FREE_BYTES = 1_700_000_000L;

    private final Context context;
    private final DownloadManager manager;

    public static final class Status {
        public final boolean downloaded;
        public final boolean active;
        public final int percent;
        public final String message;

        Status(boolean downloaded, boolean active, int percent, String message) {
            this.downloaded = downloaded;
            this.active = active;
            this.percent = percent;
            this.message = message;
        }
    }

    public AstraModelManager(Context context) {
        this.context = context.getApplicationContext();
        this.manager = (DownloadManager) this.context.getSystemService(Context.DOWNLOAD_SERVICE);\n        removeIncompatibleLegacyModel();
    }

    private void removeIncompatibleLegacyModel() {\n        File base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);\n        if (base == null) return;\n        File legacy = new File(new File(base, "ASTRA"), "Qwen3.5-2B.Q4_K_M.gguf");\n        if (legacy.exists()) legacy.delete();\n    }\n\n    public long startDownload() {
        Status current = getStatus();
        if (current.downloaded) return -1L;
        if (current.active) return getSavedId();

        File base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (base == null) throw new IllegalStateException("Uygulama depolama alanına erişemiyor.");
        StatFs stat = new StatFs(base.getAbsolutePath());
        if (stat.getAvailableBytes() < MIN_FREE_BYTES) {
            throw new IllegalStateException("Yeni model için en az 1,7 GB boş alan gerekli.");
        }

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(MODEL_URL));
        request.setTitle("ASTRA Türkçe yapay zekâ modeli");
        request.setDescription("Qwen2.5-1.5B çok dilli Türkçe destekli model indiriliyor (yaklaşık 1,12 GB).");
        request.setMimeType("application/octet-stream");
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI | DownloadManager.Request.NETWORK_MOBILE);
        request.setAllowedOverRoaming(false);
        request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS,
                "ASTRA/" + MODEL_NAME);

        long id = manager.enqueue(request);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_DOWNLOAD_ID, id).apply();
        return id;
    }

    public Status getStatus() {
        File file = getModelFile();
        if (file.exists() && file.length() > 1_000_000_000L) {
            return new Status(true, false, 100, "Model dosyası indirildi • " + formatMb(file.length()));
        }

        long id = getSavedId();
        if (id == 0L || manager == null) {
            return new Status(false, false, 0, "Türkçe dil modeli henüz indirilmedi.");
        }

        DownloadManager.Query query = new DownloadManager.Query().setFilterById(id);
        Cursor cursor = manager.query(query);
        if (cursor == null) return new Status(false, false, 0, "İndirme durumu okunamadı.");
        try {
            if (!cursor.moveToFirst()) {
                return new Status(false, false, 0, "İndirme kaydı bulunamadı. Yeniden başlatabilirsin.");
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            long soFar = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
            long total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
            int percent = total > 0 ? (int) Math.min(100, (soFar * 100L) / total) : 0;
            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                return new Status(false, false, 100, "İndirme tamamlandı; model dosyası doğrulanıyor.");
            }
            if (status == DownloadManager.STATUS_FAILED) {
                int reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));
                return new Status(false, false, 0, "İndirme başarısız (kod " + reason + "). Tekrar deneyebilirsin.");
            }
            if (status == DownloadManager.STATUS_PAUSED) {
                return new Status(false, true, percent, "İndirme duraklatıldı • " + percent + "%");
            }
            return new Status(false, true, percent, "Türkçe model indiriliyor • " + percent + "%");
        } finally {
            cursor.close();
        }
    }

    public File getModelFile() {
        File base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        return new File(new File(base == null ? context.getFilesDir() : base, "ASTRA"), MODEL_NAME);
    }

    private long getSavedId() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_DOWNLOAD_ID, 0L);
    }

    private String formatMb(long bytes) {
        return String.format(java.util.Locale.US, "%.2f GB", bytes / 1_073_741_824.0);
    }
}
