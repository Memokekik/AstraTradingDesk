package com.astra.tradingdesk.core;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** HTTPS client for the independent IRIS-AI service. */
public final class IrisCloudClient {
    public static final class Reply {
        public final String text, conversationId, provider;
        Reply(String text,String conversationId,String provider){this.text=text;this.conversationId=conversationId;this.provider=provider;}
    }
    private final String baseUrl, token;
    public IrisCloudClient(String baseUrl,String token){
        String value=baseUrl==null?"":baseUrl.trim().replaceAll("/+$","");
        if(!value.startsWith("https://"))throw new IllegalArgumentException("IRIS sunucu adresi HTTPS olmalı.");
        if(value.length()>240)throw new IllegalArgumentException("Sunucu adresi çok uzun.");
        this.baseUrl=value;this.token=token==null?"":token.trim();
    }
    public void checkHealth() throws Exception {
        HttpURLConnection health=(HttpURLConnection)new URL(baseUrl+"/health").openConnection();
        try{health.setRequestMethod("GET");health.setConnectTimeout(10000);health.setReadTimeout(10000);int code=health.getResponseCode();if(code<200||code>=300)throw new IllegalStateException("Sağlık kontrolü HTTP "+code);JSONObject b=new JSONObject(read(health.getInputStream()));if(!"ok".equalsIgnoreCase(b.optString("status")))throw new IllegalStateException("IRIS sunucusu hazır değil.");}
        finally{health.disconnect();}
        if(token.isEmpty())throw new IllegalStateException("Önce IRIS hesabınla giriş yapmalısın. ⚙ Sunucu ayarlarını aç.");
        HttpURLConnection auth=(HttpURLConnection)new URL(baseUrl+"/v1/identity").openConnection();
        try{auth.setRequestMethod("GET");auth.setConnectTimeout(10000);auth.setReadTimeout(10000);auth.setRequestProperty("Authorization","Bearer "+token);int code=auth.getResponseCode();if(code==401)throw new IllegalStateException("IRIS oturumunun süresi dolmuş veya geçersiz. ⚙ bölümünden yeniden giriş yap.");if(code<200||code>=300)throw new IllegalStateException("Kimlik doğrulama HTTP "+code);read(auth.getInputStream());}
        finally{auth.disconnect();}
    }
    public Reply chat(String message,String conversationId) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(baseUrl+"/v1/chat").openConnection();
        try{
            c.setRequestMethod("POST");c.setConnectTimeout(15000);c.setReadTimeout(60000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","application/json");
            if(!token.isEmpty())c.setRequestProperty("Authorization","Bearer "+token);
            JSONObject req=new JSONObject();req.put("message",message);if(conversationId!=null&&!conversationId.trim().isEmpty())req.put("conversation_id",conversationId);
            byte[] bytes=req.toString().getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            int code=c.getResponseCode();String payload=read(code>=200&&code<300?c.getInputStream():c.getErrorStream());
            if(code==401)throw new IllegalStateException("IRIS oturumunun süresi dolmuş veya geçersiz. ⚙ bölümünden yeniden giriş yap.");
            if(code<200||code>=300){String detail;try{detail=new JSONObject(payload).optString("detail","HTTP "+code);}catch(Exception ignored){detail="HTTP "+code;}throw new IllegalStateException(detail);}
            JSONObject body=new JSONObject(payload);String reply=body.optString("reply","").trim();if(reply.isEmpty())throw new IllegalStateException("IRIS sunucusu boş yanıt döndürdü.");
            return new Reply(reply,body.optString("conversation_id",conversationId),body.optString("provider","IRIS-AI"));
        }finally{c.disconnect();}
    }
    private static String read(InputStream stream)throws Exception{
        if(stream==null)return "";StringBuilder out=new StringBuilder();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null){out.append(line);if(out.length()>120000)throw new IllegalStateException("Sunucu yanıtı çok büyük.");}}
        return out.toString();
    }
}
