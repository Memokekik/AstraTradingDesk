package com.astra.tradingdesk;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import org.json.JSONArray;
import org.json.JSONObject;
import com.astra.tradingdesk.core.AstraAgentEngine;
import com.astra.tradingdesk.core.TechnicalAnalysis;
import com.astra.tradingdesk.core.PriceActionAnalysis;
import com.astra.tradingdesk.core.SmartMoneyAnalysis;
import com.astra.tradingdesk.core.PatternDetector;
import com.astra.tradingdesk.core.AstraModelManager;
import com.astra.tradingdesk.core.AstraInferenceBridge;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.app.AlertDialog;
import android.content.SharedPreferences;

/** Free on-device IRIS agent: intent router + bounded Binance/analysis tools. */
public class AgentActivity extends Activity {
    private static final String[] API_BASES={"https://api.binance.com","https://api1.binance.com","https://api2.binance.com","https://api3.binance.com","https://data-api.binance.vision"};
    private final int BG=Color.rgb(7,12,24), PANEL=Color.rgb(17,26,44), MUTED=Color.rgb(145,160,183), CYAN=Color.rgb(0,220,210), GREEN=Color.rgb(0,215,145), RED=Color.rgb(255,86,112), WHITE=Color.WHITE;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private Button send;
    private Button voice;
    private TextToSpeech tts;
    private static final int VOICE_REQUEST=7401;
    private static final int AUDIO_PERMISSION=7402;
    private static final String IRIS_API="https://iris-ai-mh5j.onrender.com/v1/chat";
    private static final String KEY_ALIAS="IRISCloudTokenKey";
    private SharedPreferences cloudPrefs;
    private String conversationId;
    private String ownerId;
    private boolean working=false;
    private AstraModelManager modelManager;
    private AstraInferenceBridge inferenceBridge;
    private volatile boolean modelReady=false;
    private boolean modelLoading=false;
    private String modelError=null;
    private TextView modelStatus;
    private Button modelButton;
    private final Runnable modelRefresh = new Runnable() { public void run() { refreshModelStatus(); main.postDelayed(this, 1000); } };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(16),dp(12),dp(16),dp(8)); root.setBackgroundColor(BG); setContentView(root);
        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("IRIS AI",23,CYAN,true); header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView back=text("‹ GERİ",11,CYAN,true);back.setPadding(dp(10),dp(8),dp(2),dp(8));back.setOnClickListener(v->finish());header.addView(back);
        TextView mode=text("GEMINI • IRIS CLOUD",9,GREEN,true); header.addView(mode);
        TextView cloudConfig=text("⚙",18,CYAN,true);cloudConfig.setPadding(dp(10),0,0,0);cloudConfig.setOnClickListener(v->promptForCloudToken());header.addView(cloudConfig);
        root.addView(header);
        TextView sub=text("Piyasa ajanı • Binance Spot • 1 saatlik kapanmış mumlar",10,MUTED,false); sub.setPadding(0,dp(4),0,dp(10)); root.addView(sub);
        cloudPrefs=getSharedPreferences("iris_cloud",MODE_PRIVATE);
        conversationId=cloudPrefs.getString("conversation_id",UUID.randomUUID().toString());
        ownerId=cloudPrefs.getString("owner_id",null);
        if(ownerId==null){ownerId=UUID.randomUUID().toString();cloudPrefs.edit().putString("owner_id",ownerId).apply();}
        cloudPrefs.edit().putString("conversation_id",conversationId).apply();
        tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("tr","TR"));});
        modelManager=new AstraModelManager(this);
        inferenceBridge=new AstraInferenceBridge(this);
        LinearLayout modelPanel=new LinearLayout(this); modelPanel.setOrientation(1); modelPanel.setPadding(dp(12),dp(9),dp(12),dp(9)); modelPanel.setBackground(shape(PANEL,Color.rgb(35,65,83)));
        LinearLayout modelTop=new LinearLayout(this); modelTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView modelTitle=text("TÜRKÇE YEREL DİL MODELİ",11,CYAN,true); modelTop.addView(modelTitle,new LinearLayout.LayoutParams(0,-2,1));
        modelButton=new Button(this); modelButton.setText("İNDİR • ~1.1 GB"); modelButton.setTextSize(10); modelButton.setAllCaps(false); modelButton.setTextColor(CYAN); modelButton.setBackground(shape(BG,0)); modelTop.addView(modelButton); modelPanel.addView(modelTop);
        modelStatus=text("Qwen2.5-1.5B • Türkçe destekli cihaz içi model",10,MUTED,false); modelStatus.setPadding(0,dp(5),0,0); modelPanel.addView(modelStatus);
        TextView modelInfo=text("Ücretsiz GGUF model + llama.cpp yerel motoru. İndirildikten sonra model telefonda belleğe yüklenir; internet yalnızca piyasa verisi içindir.",9,MUTED,false); modelInfo.setPadding(0,dp(3),0,0); modelPanel.addView(modelInfo);
        root.addView(modelPanel,new LinearLayout.LayoutParams(-1,-2));
        modelButton.setOnClickListener(v->{if(modelManager.getStatus().downloaded){loadLocalModel();return;}try{long id=modelManager.startDownload();if(id>0)Toast.makeText(this,"Model indirme kuyruğa alındı.",Toast.LENGTH_LONG).show();refreshModelStatus();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}});
        scroll=new ScrollView(this); scroll.setFillViewport(true); messages=new LinearLayout(this); messages.setOrientation(1); scroll.addView(messages); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout composer=new LinearLayout(this); composer.setGravity(Gravity.CENTER_VERTICAL); composer.setPadding(0,dp(8),0,0);
        input=new EditText(this); input.setSingleLine(true); input.setTextColor(WHITE); input.setHintTextColor(MUTED); input.setHint("IRIS'e görev ver…"); input.setTextSize(14); input.setPadding(dp(12),dp(10),dp(12),dp(10)); input.setBackground(shape(PANEL,Color.rgb(40,58,78))); input.setImeOptions(EditorInfo.IME_ACTION_SEND); input.setInputType(InputType.TYPE_CLASS_TEXT);
        composer.addView(input,new LinearLayout.LayoutParams(0,dp(50),1));
        voice=new Button(this);voice.setText("🎙");voice.setTextSize(18);voice.setTextColor(RED);voice.setAllCaps(false);voice.setBackground(shape(PANEL,0));composer.addView(voice,new LinearLayout.LayoutParams(dp(48),dp(50)));
        send=new Button(this); send.setText("GÖNDER"); send.setTextColor(CYAN); send.setAllCaps(false); send.setBackground(shape(PANEL,0)); composer.addView(send); root.addView(composer);
        send.setOnClickListener(v->submit());voice.setOnClickListener(v->startVoiceInput()); input.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND){submit();return true;}return false;});
        addMessage("IRIS","Ben IRIS. Bulut zekâm IRIS-AI sunucusuna bağlı; sohbetlerde Gemini yanıtı, piyasa görevlerinde cihazdaki analiz motoru ve Binance Spot verileri kullanılır.\n\nÖrnek: “Bana yardımcı ol”, “1 saatlik piyasayı tara”, “BTC analiz et”. API bağlantısını ⚙ üzerinden yönetebilirsin.",false);
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable shape(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));if(stroke>0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void addMessage(String who,String body,boolean user){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(13),dp(10),dp(13),dp(10));card.setBackground(shape(user?Color.rgb(8,48,57):PANEL,0));
        TextView label=text(who,10,user?CYAN:GREEN,true);TextView content=text(body,13,WHITE,false);content.setPadding(0,dp(5),0,0);card.addView(label);card.addView(content);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(9));messages.addView(card,p);
        scroll.post(()->scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }
    private void submit(){
        String q=input.getText().toString().trim();if(q.isEmpty()||working)return;
        input.setText("");addMessage("SEN",q,true);
        AstraAgentEngine.Request request=AstraAgentEngine.understand(q);
        switch(request.intent){
            case HELP:
                if(isHelpRequest(q)) addMessage("IRIS","Komutlar: “1 saatlik piyasayı tara”, “BTC analiz et”, “Piyasa durumu”. Model indirildikten sonra genel sorularını da yerel Türkçe yapay zekâ yanıtlar. Gerçek emir gönderilmez.",false);
                else runCloudChat(q);
                break;
            case MARKET_STATUS: runTool("Piyasa özeti hazırlanıyor…",()->marketStatus(),q);break;
            case SCAN_1H: speak("Coinler taranıyor. Binance Spot piyasasında uygun sonuçları inceliyorum.");runTool("Coinler taranıyor… Binance Spot verileri alınıyor; teknik analiz, Price Action, SMC ve formasyonlar değerlendiriliyor.",()->scanMarket(""),q);break;
            case ANALYZE_SYMBOL: runTool(request.symbol+" için kapanmış 1 saatlik mumlar analiz ediliyor…",()->scanMarket(request.symbol),q);break;
        }
    }

    private SecretKey cloudSecretKey() throws Exception {
        java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key key=ks.getKey(KEY_ALIAS,null);
        if(key instanceof SecretKey)return (SecretKey)key;
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }
    private void storeCloudToken(String token) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,cloudSecretKey());
        byte[] encrypted=cipher.doFinal(token.getBytes("UTF-8"));
        String packed=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(encrypted,Base64.NO_WRAP);
        cloudPrefs.edit().putString("encrypted_token",packed).apply();
    }
    private String readCloudToken() throws Exception {
        String packed=cloudPrefs.getString("encrypted_token",null);if(packed==null)return null;
        String[] parts=packed.split("\\.",2);if(parts.length!=2)return null;
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,cloudSecretKey(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),"UTF-8");
    }
    private void promptForCloudToken(){
        EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setHint("Render IRIS_API_TOKEN");field.setTextColor(WHITE);field.setHintTextColor(MUTED);
        new AlertDialog.Builder(this).setTitle("IRIS-AI güvenli bağlantı")
                .setMessage("Render ortamındaki IRIS_API_TOKEN değerini buraya bir kez yapıştır. Token cihazda Android Keystore ile şifrelenerek saklanır; GitHub'a veya uygulama kaynak koduna yazılmaz.")
                .setView(field).setNegativeButton("İptal",null).setPositiveButton("Kaydet",(d,w)->{
                    String token=field.getText().toString().trim();
                    if(token.isEmpty()){Toast.makeText(this,"Token boş olamaz.",Toast.LENGTH_LONG).show();return;}
                    try{storeCloudToken(token);Toast.makeText(this,"IRIS-AI bağlantı anahtarı güvenli kaydedildi.",Toast.LENGTH_LONG).show();}
                    catch(Exception e){Toast.makeText(this,"Güvenli kayıt başarısız: "+e.getMessage(),Toast.LENGTH_LONG).show();}
                }).show();
    }
    private void runCloudChat(String question){
        String token;
        try{token=readCloudToken();}catch(Exception e){token=null;}
        if(token==null||token.trim().isEmpty()){
            promptForCloudToken();
            addMessage("IRIS","IRIS-AI bağlantısını etkinleştirmek için ⚙ düğmesinden Render IRIS_API_TOKEN değerini bir kez kaydet. Token'ı sohbet ekranına veya GitHub'a yazma.",false);
            return;
        }
        working=true;send.setEnabled(false);addMessage("IRIS / BULUT","IRIS-AI'ye bağlanıyor…",false);
        final String bearer=token;
        worker.execute(()->{
            HttpURLConnection connection=null;String answer=null;String error=null;String provider="IRIS-AI";
            try{
                connection=(HttpURLConnection)new URL(IRIS_API).openConnection();
                connection.setRequestMethod("POST");connection.setConnectTimeout(12000);connection.setReadTimeout(25000);
                connection.setDoOutput(true);connection.setRequestProperty("Authorization","Bearer "+bearer);
                connection.setRequestProperty("Content-Type","application/json; charset=UTF-8");
                connection.setRequestProperty("Accept","application/json");
                JSONObject payload=new JSONObject();payload.put("message",question);
                payload.put("conversation_id",conversationId);payload.put("owner_id",ownerId);
                byte[] body=payload.toString().getBytes("UTF-8");
                connection.getOutputStream().write(body);connection.getOutputStream().close();
                int code=connection.getResponseCode();
                InputStream stream=(code>=200&&code<300)?connection.getInputStream():connection.getErrorStream();
                StringBuilder response=new StringBuilder();
                if(stream!=null){BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"));String line;while((line=reader.readLine())!=null)response.append(line);reader.close();}
                if(code>=200&&code<300){
                    JSONObject json=new JSONObject(response.toString());answer=json.optString("reply","");provider=json.optString("provider","IRIS-AI");
                    String returnedId=json.optString("conversation_id",conversationId);
                    if(!returnedId.isEmpty()){conversationId=returnedId;cloudPrefs.edit().putString("conversation_id",conversationId).apply();}
                    if(answer.trim().isEmpty())throw new Exception("Sunucu boş yanıt döndürdü.");
                }else if(code==401||code==403)throw new Exception("Kimlik doğrulama başarısız (HTTP "+code+"). ⚙ bölümünden Render token'ını yeniden kaydet.");
                else throw new Exception("IRIS-AI HTTP "+code+": "+response.toString());
            }catch(Exception e){error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
            finally{if(connection!=null)connection.disconnect();}
            final String result=answer,problem=error,usedProvider=provider;
            main.post(()->{
                working=false;send.setEnabled(true);
                if(problem==null){addMessage("IRIS • "+usedProvider,result,false);speak(result);}
                else addMessage("IRIS","IRIS-AI bağlantısı kurulamadı: "+problem,false);
            });
        });
    }
    private interface Job { String run() throws Exception; }
    private void speak(String message){if(tts!=null){String safe=message==null?"":message;if(safe.length()>900)safe=safe.substring(0,900);tts.speak(safe,TextToSpeech.QUEUE_FLUSH,null,"iris_voice");}}
    private void startVoiceInput(){
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},AUDIO_PERMISSION);return;}
        try{Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR");intent.putExtra(RecognizerIntent.EXTRA_PROMPT,"IRIS'e söyle…");startActivityForResult(intent,VOICE_REQUEST);}
        catch(Exception e){addMessage("IRIS","Bu cihazda sesli tanıma hizmeti kullanılamıyor: "+e.getMessage(),false);}
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==AUDIO_PERMISSION&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)startVoiceInput();else if(requestCode==AUDIO_PERMISSION)addMessage("IRIS","Sesli komut için mikrofon izni gerekli. İstersen yazılı sohbeti kullanabilirsin.",false);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==VOICE_REQUEST&&resultCode==RESULT_OK&&data!=null){ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(results!=null&&!results.isEmpty()){input.setText(results.get(0));submit();}}}
    private boolean isHelpRequest(String q){String s=q.toLowerCase(Locale.ROOT);return s.contains("yardım")||s.contains("ne yap")||s.equals("help");}
    private void runTool(String waiting,Job job,String userQuery){
        working=true;send.setEnabled(false);addMessage("IRIS / GÖREV",waiting,false);
        worker.execute(()->{String result;try{String raw=job.run();if(modelReady){String prompt="Kullanıcının isteği: "+userQuery+"\n\nIRIS araçlarının gerçek çıktısı:\n"+raw+"\n\nBu verileri değiştirmeden Türkçe açıkla. Yalnızca bu çıktıda bulunan piyasa verilerine dayan; eksik veriyi uydurma. Gerekirse riskleri ve belirsizliği belirt.";String ai=inferenceBridge.askBlocking(prompt,320);result=raw+"\\n\\nIRIS'IN YORUMU\\n"+ai;}else result=raw;}catch(Exception e){result="Görev tamamlanamadı: "+e.getMessage();}final String out=result;main.post(()->{working=false;send.setEnabled(true);addMessage("IRIS / SONUÇ",out,false);speak(out);});});
    }
    private String get(String path)throws Exception{
        String lastError="Bağlantı kurulamadı";boolean restricted=false;
        for(String base:API_BASES){
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(base+path).openConnection();
                c.setConnectTimeout(6500);c.setReadTimeout(9000);c.setRequestMethod("GET");
                c.setRequestProperty("User-Agent","IRIS-Trading/1.0");c.setRequestProperty("Accept","application/json");
                int code=c.getResponseCode();InputStream stream=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
                StringBuilder body=new StringBuilder();
                if(stream!=null){BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"));String line;while((line=reader.readLine())!=null)body.append(line);reader.close();}
                if(code>=200&&code<300)return body.toString();
                lastError="HTTP "+code+" ("+base.replace("https://","")+") "+body.toString();
                if(code==451||body.toString().toLowerCase(Locale.ROOT).contains("restricted location")||body.toString().toLowerCase(Locale.ROOT).contains("ip access"))restricted=true;
                if(code==418||code==429)Thread.sleep(350);
            }catch(Exception e){lastError=e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());}
            finally{if(c!=null)c.disconnect();}
        }
        if(restricted)
            throw new Exception("Binance bu ağın IP/konum erişimini kısıtlıyor. Alternatif Spot veri adresleri de denendi. Ayrıntı: "+lastError);
        throw new Exception("Binance yedek adreslerinin hiçbiri yanıt vermedi. İnternet/DNS/VPN bağlantısını kontrol et. Ayrıntı: "+lastError);
    }
    private String marketStatus()throws Exception{
        JSONObject btc=new JSONObject(get("/api/v3/ticker/24hr?symbol=BTCUSDT"));
        JSONObject eth=new JSONObject(get("/api/v3/ticker/24hr?symbol=ETHUSDT"));
        return String.format(Locale.US,"BTC: %,.2f USDT (%+.2f%%)\nETH: %,.2f USDT (%+.2f%%)\n\nKaynak: Binance Spot 24 saatlik ticker. Bu özet teknik AL sinyali değildir.",btc.optDouble("lastPrice"),btc.optDouble("priceChangePercent"),eth.optDouble("lastPrice"),eth.optDouble("priceChangePercent"));
    }
    private String scanMarket(String requested)throws Exception{
        ArrayList<String> symbols=new ArrayList<>();
        if(!requested.isEmpty())symbols.add(requested);
        else{
            JSONArray all=new JSONArray(get("/api/v3/ticker/24hr"));ArrayList<JSONObject> pairs=new ArrayList<>();
            for(int i=0;i<all.length();i++){JSONObject o=all.getJSONObject(i);String s=o.optString("symbol");if(isEligibleSpotPair(s)&&o.optDouble("quoteVolume")>0)pairs.add(o);}
            pairs.sort((a,b)->Double.compare(b.optDouble("quoteVolume"),a.optDouble("quoteVolume")));
            for(int i=0;i<Math.min(20,pairs.size());i++)symbols.add(pairs.get(i).optString("symbol"));
        }
        ArrayList<String> rows=new ArrayList<>();
        for(String symbol:symbols){
            try{
                JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval=1h&limit=120"));
                int n=k.length();long now=System.currentTimeMillis();while(n>0&&k.getJSONArray(n-1).getLong(6)>=now)n--;
                if(n<60){rows.add(symbol+" • yeterli kapanmış mum yok");continue;}
                double[] open=new double[n],high=new double[n],low=new double[n],close=new double[n],volume=new double[n];
                for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);open[i]=x.getDouble(1);high[i]=x.getDouble(2);low[i]=x.getDouble(3);close[i]=x.getDouble(4);volume[i]=x.getDouble(5);}
                TechnicalAnalysis.Result a=TechnicalAnalysis.analyze(close,volume);
                PriceActionAnalysis.Result pa=PriceActionAnalysis.analyze(open,high,low,close,volume);
                SmartMoneyAnalysis.Result smc=SmartMoneyAnalysis.analyze(open,high,low,close,volume);
                List<PatternDetector.Result> patterns=PatternDetector.detectAll(high,low,close,1.5,2.0);
                int total=a.score+pa.score+smc.score;
                PatternDetector.Result best=patterns.isEmpty()?null:patterns.get(0);
                String pattern=best==null?"Formasyon yok":best.name+" ("+best.status+")";
                boolean hardBear=best!=null&&"NEGATİF".equals(best.bias)&&pa.score<=0;
                boolean hardBull=best!=null&&"POZİTİF".equals(best.bias)&&pa.score>=0;
                boolean stretched=a.lastPrice>a.bollingerUpper&&!pa.bullishBreakout;
                String verdict=total>=4&&a.rsi14<80&&!stretched&&!hardBear?"AL":
                        total<=-4&&!hardBull?"SAT":"BEKLE";
                rows.add(String.format(Locale.US,"%s • KARAR %s • toplam %+d [TA %+d / PA %+d / SMC %+d] • RSI %.1f • %,.8f USDT • hacim %.2fx • %s • %s • %s",
                        symbol,verdict,total,a.score,pa.score,smc.score,a.rsi14,a.lastPrice,a.volumeRatio,pa.event,smc.structure,pattern));
            }catch(Exception e){rows.add(symbol+" • veri alınamadı ("+e.getMessage()+")");}
        }
        rows.sort((a,b)->Integer.compare(rank(b),rank(a)));
        StringBuilder out=new StringBuilder(requested.isEmpty()?"1 SAATLİK TARAMA SONUCU\n":"PARİTE ANALİZİ\n");
        for(String row:rows)out.append("• ").append(row).append("\n");
        out.append("\nYöntem: Teknik analiz + Price Action + SMC + formasyon adayları; yalnızca kapanmış 1 saatlik mumlar. Toplam puan olasılık değildir, tek başına emir sinyali sayılmaz. Tarama en yüksek hacimli 20 uygun USDT Spot paritesiyle sınırlıdır.");
        return out.toString();
    }
    private boolean isEligibleSpotPair(String symbol){
        if(symbol==null||!symbol.endsWith("USDT"))return false;
        String base=symbol.substring(0,symbol.length()-4);
        if(Arrays.asList("USDC","FDUSD","TUSD","BUSD","DAI","USDP","EUR","TRY","BRL","GBP","AUD").contains(base))return false;
        if(base.matches(".*[0-9].*"))return false;
        if(base.endsWith("UP")||base.endsWith("DOWN")||base.endsWith("BULL")||base.endsWith("BEAR"))return false;
        return true;
    }
    private int rank(String row){
        if(row.contains("• KARAR AL •"))return 300;
        if(row.contains("• KARAR BEKLE •"))return 200;
        if(row.contains("• KARAR SAT •"))return 100;
        return 0;
    }
    private void refreshModelStatus(){
        if(modelManager==null||modelStatus==null)return;
        AstraModelManager.Status s=modelManager.getStatus();
        if(s.active){modelStatus.setText(s.message);modelButton.setText("İNDİRİLİYOR • "+s.percent+"%");modelButton.setEnabled(false);}
        else if(s.downloaded){modelButton.setText(modelReady?"MODEL HAZIR":"MODELİ YÜKLE");modelButton.setEnabled(!modelReady&&!modelLoading);if(modelReady)modelStatus.setText("Yerel Türkçe model hazır • İnference llama.cpp ile cihazda çalışıyor.");else if(modelLoading)modelStatus.setText("Model dosyası doğrulandı • RAM'e yükleniyor…");else if(modelError!=null)modelStatus.setText("Model yüklenemedi: "+modelError);else{modelStatus.setText("Model indirildi • İlk kullanım için belleğe yükleniyor…");loadLocalModel();}}
        else{modelStatus.setText(s.message);modelButton.setText("İNDİR • ~1.1 GB");modelButton.setEnabled(true);}
    }
    private void loadLocalModel(){
        if(modelLoading||modelReady)return;
        modelLoading=true;modelError=null;modelButton.setEnabled(false);modelStatus.setText("llama.cpp başlatılıyor ve model belleğe yükleniyor…");
        worker.execute(()->{String error=null;try{inferenceBridge.loadModelBlocking(modelManager.getModelFile().getAbsolutePath());}catch(Exception e){error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}final String failure=error;main.post(()->{modelLoading=false;if(failure==null){modelReady=true;modelError=null;Toast.makeText(this,"IRIS yerel modeli hazır.",Toast.LENGTH_LONG).show();}else{modelReady=false;modelError=failure;Toast.makeText(this,"Yerel model yüklenemedi: "+failure,Toast.LENGTH_LONG).show();}refreshModelStatus();});});
    }
    @Override protected void onResume(){super.onResume();main.post(modelRefresh);}
    @Override protected void onPause(){main.removeCallbacks(modelRefresh);super.onPause();}
    @Override protected void onDestroy(){super.onDestroy();worker.shutdownNow();if(tts!=null){tts.stop();tts.shutdown();}if(inferenceBridge!=null)inferenceBridge.destroy();}
}
