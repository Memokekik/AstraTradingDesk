package com.astra.tradingdesk.core;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class IrisBackupManagerTest {
    private JSONObject validBackup() throws Exception {
        JSONObject files = new JSONObject();
        String[] names = {"astra_local", "iris_learning_journal", "iris_futures_research", "iris_paper_trade_sync_v1"};
        for (String name : names) {
            JSONObject values = new JSONObject();
            values.put("enabled", true);
            values.put("count", 3);
            values.put("balance", 12.5d);
            values.put("label", "demo");
            JSONArray tags = new JSONArray();
            tags.put("spot");
            tags.put("futures");
            values.put("tags", tags);
            files.put(name, values);
        }
        JSONObject root = new JSONObject();
        root.put("format", "IRIS_DEMO_BACKUP");
        root.put("version", 1);
        root.put("createdAt", 123456789L);
        root.put("preferences", files);
        return root;
    }

    @Test public void acceptsSupportedPreferenceValueTypes() throws Exception {
        IrisBackupManager.validate(validBackup());
    }

    @Test public void rejectsWrongFormatOrVersion() throws Exception {
        JSONObject wrongFormat = validBackup();
        wrongFormat.put("format", "OTHER");
        try {
            IrisBackupManager.validate(wrongFormat);
            fail("Wrong format must be rejected");
        } catch (IllegalArgumentException expected) { }
        JSONObject wrongVersion = validBackup();
        wrongVersion.put("version", 99);
        try {
            IrisBackupManager.validate(wrongVersion);
            fail("Unknown version must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void rejectsMissingPreferenceSection() throws Exception {
        JSONObject backup = validBackup();
        backup.getJSONObject("preferences").remove("iris_futures_research");
        try {
            IrisBackupManager.validate(backup);
            fail("Missing section must be rejected");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void rejectsUnsupportedValueBeforeRestoreCanStart() throws Exception {
        JSONObject backup = validBackup();
        backup.getJSONObject("preferences")
                .getJSONObject("iris_paper_trade_sync_v1")
                .put("unexpected", new JSONObject().put("nested", "value"));
        try {
            IrisBackupManager.validate(backup);
            fail("Nested objects must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("unexpected"));
        }
    }

    @Test public void rejectsNonStringSetEntries() throws Exception {
        JSONObject backup = validBackup();
        JSONArray invalidSet = new JSONArray();
        invalidSet.put("valid");
        invalidSet.put(42);
        backup.getJSONObject("preferences")
                .getJSONObject("astra_local")
                .put("watchlist", invalidSet);
        try {
            IrisBackupManager.validate(backup);
            fail("Non-string set entries must be rejected");
        } catch (IllegalArgumentException expected) { }
    }
}
