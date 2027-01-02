package com.astra.tradingdesk.core;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Offline backup for IRIS demo and learning state. */
public final class IrisBackupManager {
    private static final int FORMAT_VERSION = 1;
    private static final List<String> PREF_FILES = Collections.unmodifiableList(Arrays.asList("astra_local", "iris_learning_journal", "iris_futures_research", "iris_paper_trade_sync_v1"));
    private IrisBackupManager() {}
    public static JSONObject create(Context context) throws Exception {
        JSONObject root = new JSONObject(); root.put("format", "IRIS_DEMO_BACKUP"); root.put("version", FORMAT_VERSION); root.put("createdAt", System.currentTimeMillis());
        JSONObject files = new JSONObject();
        for (String name : PREF_FILES) {
            JSONObject values = new JSONObject();
            for (Map.Entry<String, ?> e : context.getSharedPreferences(name, Context.MODE_PRIVATE).getAll().entrySet()) {
                Object v=e.getValue();
                if (v instanceof java.util.Set) { JSONArray a=new JSONArray(); for(Object x:(java.util.Set<?>)v)a.put(String.valueOf(x)); values.put(e.getKey(),a); }
                else if(v instanceof String || v instanceof Boolean || v instanceof Integer || v instanceof Long || v instanceof Float || v instanceof Double) values.put(e.getKey(),v);
            }
            files.put(name,values);
        }
        root.put("preferences",files); return root;
    }
    /** Validates the complete payload before any preference file is modified. */
    static void validate(JSONObject root) throws Exception {
        if(root==null || !"IRIS_DEMO_BACKUP".equals(root.optString("format")) || root.optInt("version",-1)!=FORMAT_VERSION) throw new IllegalArgumentException("IRIS yedek biçimi veya sürümü geçersiz.");
        JSONObject files=root.optJSONObject("preferences");
        if(files==null)throw new IllegalArgumentException("Yedek içeriği eksik.");
        for(String name:PREF_FILES){
            JSONObject values=files.optJSONObject(name);
            if(values==null)throw new IllegalArgumentException("Yedekte eksik bölüm: "+name);
            java.util.Iterator<String> keys=values.keys();
            while(keys.hasNext()){
                String key=keys.next();
                Object value=values.get(key);
                if(value instanceof Boolean || value instanceof Integer || value instanceof Long || value instanceof Double || value instanceof String) continue;
                if(value instanceof JSONArray){
                    JSONArray array=(JSONArray)value;
                    for(int i=0;i<array.length();i++) if(!(array.get(i) instanceof String)) throw new IllegalArgumentException("Geçersiz metin kümesi: "+key);
                    continue;
                }
                throw new IllegalArgumentException("Desteklenmeyen yedek alanı: "+key);
            }
        }
    }
    public static int restore(Context context, JSONObject root) throws Exception {
        validate(root);
        JSONObject files=root.getJSONObject("preferences");
        int restored=0;
        for(String name:PREF_FILES){
            JSONObject values=files.getJSONObject(name); SharedPreferences.Editor editor=context.getSharedPreferences(name,Context.MODE_PRIVATE).edit(); editor.clear();
            java.util.Iterator<String> keys=values.keys();
            while(keys.hasNext()){
                String key=keys.next(); Object v=values.get(key);
                if(v instanceof Boolean)editor.putBoolean(key,(Boolean)v);
                else if(v instanceof Integer)editor.putInt(key,(Integer)v);
                else if(v instanceof Long)editor.putLong(key,(Long)v);
                else if(v instanceof Double)editor.putFloat(key,((Double)v).floatValue());
                else if(v instanceof String)editor.putString(key,(String)v);
                else if(v instanceof JSONArray){java.util.HashSet<String> set=new java.util.HashSet<>();JSONArray a=(JSONArray)v;for(int i=0;i<a.length();i++)set.add(a.getString(i));editor.putStringSet(key,set);}
                else throw new IllegalArgumentException("Desteklenmeyen yedek alanı: "+key);
                restored++;
            }
            if(!editor.commit())throw new IllegalStateException("Yedek kaydedilemedi: "+name);
        }
        return restored;
    }
}
