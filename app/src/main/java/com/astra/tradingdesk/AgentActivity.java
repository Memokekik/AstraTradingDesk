package com.astra.tradingdesk;

import android.app.Activity;
import android.app.AlertDialog;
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
import android.speech.tts.UtteranceProgressListener;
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
import com.astra.tradingdesk.core.IrisLearningJournal;
import com.astra.tradingdesk.core.IrisPaperTradingBook;
import com.astra.tradingdesk.core.IrisAiProvider;
import com.astra.tradingdesk.core.IrisProviderKeyStore;
import com.astra.tradingdesk.core.IrisGeminiProvider;
import com.astra.tradingdesk.core.IrisGroqProvider;
import com.astra.tradingdesk.core.IrisOpenRouterProvider;
import com.astra.tradingdesk.core.IrisCloudClient;
import com.astra.tradingdesk.core.IrisAccountClient;
import com.astra.tradingdesk.core.IrisMultiAgentCoordinator;
import com.astra.tradingdesk.core.VoiceWakeController;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Free on-device IRIS agent: intent router + bounded Binance/analysis tools. */
public class AgentActivity extends Activity {
    private static final String[] API_BASES={"https://api.binance.com","https://api1.binance.com","https://api2.binance.com","https://api3.binance.com","https://data-api.binance.vision"};
    private final int BG=Color.rgb(9,7,19), PANEL=Color.rgb(22,17,37), MUTED=Color.rgb(166,154,190), CYAN=Color.rgb(190,128,255), GREEN=Color.rgb(80,224,170), RED=Color.rgb(255,104,139), WHITE=Color.rgb(249,245,255);
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private Button send;
    private Button voice;
    private Button wakeToggle;
    private VoiceWakeController wakeController;
    private TextToSpeech tts;
    private static final int VOICE_REQUEST=7401;
    private static final int AUDIO_PERMISSION=7402;
    private boolean working=false;
    private boolean restoringHistory=false;
    private String currentConversationId=java.util.UUID.randomUUID().toString();
    private static final int ATTACHMENT_REQUEST=7404;
    private static final int MAX_HISTORY=20;
    private static final int MAX_ATTACHMENT_CHARS=24000;
    private boolean activityVisible=false;
    private boolean wakeEnabled=false;
    private static final int WAKE_PERMISSION=7403;
    private AstraModelManager modelManager;
    private AstraInferenceBridge inferenceBridge;
    private IrisLearningJournal learningJournal;
    private IrisPaperTradingBook paperTradingBook;
    private IrisProviderKeyStore providerKeys;
    private android.content.SharedPreferences agentPrefs;
    private volatile boolean modelReady=false;
    private boolean modelLoading=false;
    private String modelError=null;
    private TextView modelStatus;
    private TextView btcPriceView;
    private TextView btcChangeView;
    private MarketSparklineView btcSparkline;
    private Button modelButton;
    private Button selfImproveButton;
    private boolean selfImproveEnabled=false;
    private volatile boolean selfImproveRunning=false;
    private final Runnable selfImproveCycle = new Runnable() {
        @Override public void run() {
            if (!selfImproveEnabled || !activityVisible) return;
            runSelfImprovementReview();
            main.postDelayed(this, 30L * 60L * 1000L);
        }
    };
    private final Runnable modelRefresh = new Runnable() { public void run() { refreshModelStatus(); main.postDelayed(this, 1000); } };

    @Override public void onBackPressed(){finish();}

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(8),dp(12),dp(6));root.setBackgroundColor(BG);setContentView(root);
        tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("tr","TR"));});
        wakeEnabled=getSharedPreferences("iris_voice_settings",MODE_PRIVATE).getBoolean("wake_enabled",false);
        wakeController=new VoiceWakeController(this,new VoiceWakeController.Listener(){
            @Override public void onWakeWord(){
                main.post(()->{
                    if(!activityVisible||!wakeEnabled)return;
                    speakWakePrompt();
                });
            }
            @Override public void onCommand(String command){
                main.post(()->{if(!activityVisible||!wakeEnabled)return;input.setText(command);submit();});
            }
            @Override public void onUnavailable(String reason){
                main.post(()->{wakeEnabled=false;agentPrefsSafeWake(false);if(wakeToggle!=null)wakeToggle.setText("IRIS'İ DİNLE: KAPALI");addMessage("IRIS / SES",reason,false);});
            }
        });
        modelManager=new AstraModelManager(this);
        inferenceBridge=new AstraInferenceBridge(this);
        learningJournal=new IrisLearningJournal(this);
        paperTradingBook=new IrisPaperTradingBook(this);
        providerKeys=new IrisProviderKeyStore(this);
        agentPrefs=getSharedPreferences("iris_multi_agent_settings",MODE_PRIVATE);

        // ChatGPT-inspired IRIS chat layout: compact header, clean conversation canvas and fixed composer.
        selfImproveEnabled=getSharedPreferences("iris_self_improve",MODE_PRIVATE).getBoolean("enabled",false);

        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);
        Button menu=new Button(this);menu.setText("☰");menu.setTextSize(19);menu.setAllCaps(false);menu.setTextColor(WHITE);menu.setBackground(shape(PANEL,Color.rgb(72,48,103)));
        toolbar.addView(menu,new LinearLayout.LayoutParams(dp(44),dp(42)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(text("IRIS",19,WHITE,true));brand.addView(text("YAPAY ZEKÂ ASİSTANI",8,MUTED,true));
        toolbar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button modelPicker=new Button(this);modelPicker.setText("IRIS CORE  ▾");modelPicker.setTextSize(9);modelPicker.setAllCaps(false);modelPicker.setTextColor(Color.rgb(221,192,255));modelPicker.setBackground(shape(Color.rgb(30,20,48),Color.rgb(103,68,145)));
        toolbar.addView(modelPicker,new LinearLayout.LayoutParams(-2,dp(40)));
        Button cloudSetup=new Button(this);cloudSetup.setText("⚙");cloudSetup.setTextSize(16);cloudSetup.setAllCaps(false);cloudSetup.setTextColor(WHITE);cloudSetup.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout.LayoutParams settingsP=new LinearLayout.LayoutParams(dp(40),dp(40));settingsP.leftMargin=dp(3);toolbar.addView(cloudSetup,settingsP);
        root.addView(toolbar);
        menu.setOnClickListener(v->showChatSidebar());
        cloudSetup.setOnClickListener(v->showCloudSettings());
        modelPicker.setOnClickListener(v->showModelChoices());

        LinearLayout welcomePanel=new LinearLayout(this);welcomePanel.setOrientation(1);welcomePanel.setGravity(Gravity.CENTER_HORIZONTAL);
        welcomePanel.setPadding(dp(12),dp(14),dp(12),dp(15));
        welcomePanel.setBackground(shape(Color.rgb(19,12,34),Color.rgb(91,52,133)));
        IrisCoreView avatar=new IrisCoreView(this);
        LinearLayout.LayoutParams avatarP=new LinearLayout.LayoutParams(dp(116),dp(116));
        avatarP.bottomMargin=dp(3);
        welcomePanel.addView(avatar,avatarP);
        TextView coreLabel=text("I R I S   •   NEURAL CORE",9,Color.rgb(151,222,255),true);
        coreLabel.setGravity(Gravity.CENTER);
        welcomePanel.addView(coreLabel);
        TextView welcome=text("Bugün sana nasıl yardımcı olabilirim?",17,WHITE,true);welcome.setGravity(Gravity.CENTER);
        welcome.setPadding(0,dp(9),0,dp(4));welcomePanel.addView(welcome);
        TextView intro=text("GÖR  /  ANALİZ ET  /  ÖĞREN  /  GELİŞTİR",9,MUTED,true);intro.setGravity(Gravity.CENTER);welcomePanel.addView(intro);
        LinearLayout.LayoutParams heroP=new LinearLayout.LayoutParams(-1,-2);
        heroP.topMargin=dp(8);heroP.bottomMargin=dp(8);
        root.addView(welcomePanel,heroP);

        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        messages=new LinearLayout(this);messages.setOrientation(1);messages.setPadding(dp(2),dp(5),dp(2),dp(12));
        scroll.addView(messages);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout suggestions=new LinearLayout(this);suggestions.setGravity(Gravity.CENTER_VERTICAL);
        String[][] quick={{"⌕  Piyasayı tara","Piyasayı tara"},{"₿  BTC analizi","BTC analiz et"},{"✧  Araştır","Bugün neler yapabilirsin?"}};
        for(String[] item:quick){TextView chip=text(item[0],9,Color.rgb(226,210,246),true);chip.setPadding(dp(10),dp(9),dp(10),dp(9));chip.setBackground(shape(Color.rgb(25,18,39),Color.rgb(70,48,96)));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);cp.setMargins(dp(2),0,dp(2),0);suggestions.addView(chip,cp);chip.setOnClickListener(v->{input.setText(item[1]);submit();});}
        root.addView(suggestions);

        LinearLayout composerShell=new LinearLayout(this);composerShell.setGravity(Gravity.CENTER_VERTICAL);
        composerShell.setPadding(dp(7),dp(5),dp(6),dp(5));composerShell.setBackground(shape(Color.rgb(23,17,34),Color.rgb(105,70,143)));
        Button attach=new Button(this);attach.setText("+");attach.setTextSize(21);attach.setAllCaps(false);attach.setTextColor(Color.rgb(211,184,242));attach.setBackgroundColor(Color.TRANSPARENT);
        composerShell.addView(attach,new LinearLayout.LayoutParams(dp(38),dp(44)));
        input=new EditText(this);input.setSingleLine(true);input.setTextColor(WHITE);input.setHintTextColor(MUTED);input.setHint("IRIS'e mesaj yaz…");input.setTextSize(13);
        input.setPadding(dp(7),dp(8),dp(5),dp(8));input.setBackgroundColor(Color.TRANSPARENT);input.setImeOptions(EditorInfo.IME_ACTION_SEND);input.setInputType(InputType.TYPE_CLASS_TEXT);
        composerShell.addView(input,new LinearLayout.LayoutParams(0,dp(44),1));
        voice=new Button(this);voice.setText("🎙");voice.setTextSize(17);voice.setAllCaps(false);voice.setTextColor(Color.rgb(218,190,255));voice.setBackgroundColor(Color.TRANSPARENT);
        composerShell.addView(voice,new LinearLayout.LayoutParams(dp(42),dp(44)));
        send=new Button(this);send.setText("↑");send.setTextSize(22);send.setTextColor(WHITE);send.setAllCaps(false);send.setBackground(shape(Color.rgb(112,62,165),Color.rgb(175,116,220)));
        composerShell.addView(send,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout.LayoutParams composerP=new LinearLayout.LayoutParams(-1,-2);composerP.topMargin=dp(7);root.addView(composerShell,composerP);
        attach.setOnClickListener(v->openAttachmentPicker());
        voice.setOnClickListener(v->startVoiceInput());
        wakeToggle=new Button(this);wakeToggle.setText(wakeEnabled?"◉ IRIS UYANDIRMA AÇIK":"◉ IRIS UYANDIRMA KAPALI");
        wakeToggle.setTextSize(8);wakeToggle.setAllCaps(false);wakeToggle.setTextColor(MUTED);wakeToggle.setBackgroundColor(Color.TRANSPARENT);
        root.addView(wakeToggle,new LinearLayout.LayoutParams(-1,dp(22)));
        wakeToggle.setOnClickListener(v->toggleWakeMode());

        modelButton=new Button(this);modelButton.setText("YEREL MODEL");modelButton.setTextSize(9);modelButton.setAllCaps(false);modelButton.setTextColor(CYAN);modelButton.setBackground(shape(PANEL,Color.rgb(75,54,111)));
        modelStatus=text("Qwen2.5-1.5B • Türkçe yerel model",9,MUTED,false);
        selfImproveButton=new Button(this);selfImproveButton.setText("KENDİNİ GELİŞTİR");selfImproveButton.setTextSize(9);selfImproveButton.setAllCaps(false);selfImproveButton.setTextColor(Color.rgb(220,185,255));selfImproveButton.setBackground(shape(PANEL,Color.rgb(105,65,150)));
        updateSelfImproveButton();
        selfImproveButton.setOnClickListener(v->toggleSelfImproveMode());
        modelButton.setOnClickListener(v->{if(modelManager.getStatus().downloaded){loadLocalModel();return;}try{long id=modelManager.startDownload();if(id>0)Toast.makeText(this,"Model indirme kuyruğa alındı.",Toast.LENGTH_LONG).show();refreshModelStatus();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}});
        voice.setOnLongClickListener(v->{showChatSidebar();return true;});
        send.setOnClickListener(v->submit());input.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND){submit();return true;}return false;});
        if(!restoreCurrentConversation())addMessage("IRIS","Merhaba! Ben IRIS. Sana piyasa analizi, strateji önerileri, teknik eğitim ve günlük konularda yardımcı olabilirim. İstersen mikrofon düğmesine dokunarak sesli konuşmayı başlatabilirsin.",false);
    }

    private void showChatSidebar(){
        final String[] items={"＋  Yeni sohbet","◷  Sohbet geçmişi","✧  Model ve sağlayıcılar","▤  Öğrenme ve ajan ayarları","⚙  Ajan ayarları","◉  Yerel modeli yönet","✦  Kendini geliştir","☁  IRIS hesabı ve bulut","🎙  Sesli uyandırma"};
        new AlertDialog.Builder(this).setTitle("IRIS MENÜ").setItems(items,(dialog,which)->{
            switch(which){
                case 0: startNewChat();break;
                case 1: showConversationHistory();break;
                case 2: showModelChoices();break;
                case 3: showAgentSettings();break;
                case 4: showAgentSettings();break;
                case 5: if(modelManager.getStatus().downloaded)loadLocalModel();else{try{modelManager.startDownload();refreshModelStatus();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}break;
                case 6: toggleSelfImproveMode();break;
                case 7: showCloudSettings();break;
                case 8: toggleWakeMode();break;
            }
        }).show();
    }
    private void showModelChoices(){
        final String[] choices={"IRIS Cloud (önerilen)","Yerel Qwen modeli","Gemini / Groq / OpenRouter ayarları"};
        new AlertDialog.Builder(this).setTitle("MODEL SEÇİMİ").setItems(choices,(d,which)->{
            if(which==0)showCloudSettings();
            else if(which==1){if(modelManager.getStatus().downloaded)loadLocalModel();else{try{modelManager.startDownload();refreshModelStatus();Toast.makeText(this,"Yerel model indirme kuyruğuna alındı.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}}
            else showAgentSettings();
        }).show();
    }
    private void showChatTools(){
        final String[] tools={"Ajan ve model ayarları","Bilgi tabanı / öğrenme kayıtları","IRIS hesabı"};
        new AlertDialog.Builder(this).setTitle("ARAÇLAR").setItems(tools,(d,which)->{
            if(which==0)showAgentSettings();
            else if(which==1)showAgentSettings();
            else showCloudSettings();
        }).show();
    }
    private void startNewChat(){
        currentConversationId=java.util.UUID.randomUUID().toString();
        if(messages!=null)messages.removeAllViews();
        if(input!=null)input.setText("");
        addMessage("IRIS","Yeni sohbet başladı. Sana nasıl yardımcı olabilirim?",false);
    }

    private android.content.SharedPreferences chatPrefs(){return getSharedPreferences("iris_chat_history",MODE_PRIVATE);}
    private JSONArray readConversationStore(){
        try{return new JSONArray(chatPrefs().getString("conversations","[]"));}
        catch(Exception e){return new JSONArray();}
    }
    private void persistConversation(){
        if(restoringHistory||messages==null)return;
        try{
            JSONArray stored=readConversationStore(),current=new JSONArray();
            String title="Yeni sohbet";
            int first=Math.max(0,messages.getChildCount()-60);
            for(int i=first;i<messages.getChildCount();i++){
                android.view.View child=messages.getChildAt(i);
                if(!(child instanceof LinearLayout))continue;
                LinearLayout card=(LinearLayout)child;if(card.getChildCount()<2)continue;
                TextView label=(TextView)card.getChildAt(0),body=(TextView)card.getChildAt(1);
                String shown=String.valueOf(label.getText()),content=String.valueOf(body.getText());
                boolean user="SEN".equals(shown);String who=user?"SEN":shown.replaceFirst("^✦  ","");
                JSONObject item=new JSONObject();item.put("who",who);item.put("body",content);item.put("user",user);current.put(item);
                if("Yeni sohbet".equals(title)&&user)title=content.length()>42?content.substring(0,42)+"…":content;
            }
            JSONObject conversation=new JSONObject();conversation.put("id",currentConversationId);conversation.put("title",title);
            conversation.put("updated",System.currentTimeMillis());conversation.put("messages",current);
            JSONArray next=new JSONArray();next.put(conversation);
            for(int i=0;i<stored.length()&&next.length()<MAX_HISTORY;i++){
                JSONObject old=stored.optJSONObject(i);
                if(old!=null&&!currentConversationId.equals(old.optString("id")))next.put(old);
            }
            chatPrefs().edit().putString("conversations",next.toString()).putString("active_id",currentConversationId).apply();
        }catch(Exception ignored){}
    }
    private boolean restoreCurrentConversation(){
        String id=chatPrefs().getString("active_id","");JSONArray stored=readConversationStore();
        for(int i=0;i<stored.length();i++){
            JSONObject item=stored.optJSONObject(i);if(item==null||!id.equals(item.optString("id")))continue;
            JSONArray saved=item.optJSONArray("messages");if(saved==null||saved.length()==0)return false;
            currentConversationId=id;messages.removeAllViews();restoringHistory=true;
            try{for(int j=0;j<saved.length();j++){JSONObject m=saved.optJSONObject(j);if(m!=null)addMessage(m.optString("who","IRIS"),m.optString("body",""),m.optBoolean("user",false));}}
            finally{restoringHistory=false;}
            return true;
        }
        return false;
    }
    private void showConversationHistory(){
        JSONArray stored=readConversationStore();ArrayList<JSONObject> chats=new ArrayList<>();
        for(int i=0;i<stored.length();i++){JSONObject c=stored.optJSONObject(i);if(c!=null)chats.add(c);}
        if(chats.isEmpty()){new AlertDialog.Builder(this).setTitle("Sohbet geçmişi").setMessage("Henüz kaydedilmiş sohbet yok.").setPositiveButton("TAMAM",null).show();return;}
        String[] labels=new String[chats.size()];
        for(int i=0;i<chats.size();i++){JSONObject c=chats.get(i);String title=c.optString("title","Sohbet");long updated=c.optLong("updated",0);labels[i]=title+"  •  "+(updated>0?android.text.format.DateFormat.format("dd.MM HH:mm",updated):"");}
        new AlertDialog.Builder(this).setTitle("SON KONUŞMALAR").setItems(labels,(d,which)->{
            JSONObject chosen=chats.get(which);JSONArray saved=chosen.optJSONArray("messages");if(saved==null)return;
            currentConversationId=chosen.optString("id",java.util.UUID.randomUUID().toString());messages.removeAllViews();restoringHistory=true;
            try{for(int i=0;i<saved.length();i++){JSONObject m=saved.optJSONObject(i);if(m!=null)addMessage(m.optString("who","IRIS"),m.optString("body",""),m.optBoolean("user",false));}}
            finally{restoringHistory=false;}
            chatPrefs().edit().putString("active_id",currentConversationId).apply();
        }).show();
    }
    private void openAttachmentPicker(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/plain","text/markdown","text/csv","application/json"});
        try{startActivityForResult(intent,ATTACHMENT_REQUEST);}catch(Exception e){Toast.makeText(this,"Dosya seçici açılamadı: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    }
    private void readTextAttachment(android.net.Uri uri){
        worker.execute(()->{
            String content=null,error=null;
            try(InputStream stream=getContentResolver().openInputStream(uri)){
                if(stream==null)throw new IllegalStateException("Dosya açılamadı.");
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buffer=new byte[4096];int n,total=0;
                while((n=stream.read(buffer))>0){total+=n;if(total>MAX_ATTACHMENT_CHARS*4)throw new IllegalArgumentException("Dosya çok büyük. Yaklaşık 24 bin karakterlik metin ekleyebilirsin.");out.write(buffer,0,n);}
                content=new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
                if(content.trim().isEmpty())throw new IllegalArgumentException("Dosyada okunabilir metin bulunamadı.");
                if(content.length()>MAX_ATTACHMENT_CHARS)content=content.substring(0,MAX_ATTACHMENT_CHARS)+"\n[Dosya içeriği 24.000 karakterde sınırlandı.]";
            }catch(Exception e){error=e.getMessage()==null?"Dosya okunamadı.":e.getMessage();}
            final String fileText=content,failure=error;
            main.post(()->{
                if(failure!=null){addMessage("IRIS / DOSYA","Dosya eklenemedi: "+failure,false);return;}
                String name=uri.getLastPathSegment()==null?"ekli dosya":uri.getLastPathSegment();
                input.setText("Aşağıdaki ekli dosyayı incele ve özetle. Dosya: "+name+"\n\n"+fileText);
                input.setSelection(input.getText().length());Toast.makeText(this,"Metin dosyası mesaja eklendi. Göndermek için oka dokun.",Toast.LENGTH_LONG).show();
            });
        });
    }

    private LinearLayout dashboardCard(){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);
        card.setPadding(dp(11),dp(11),dp(11),dp(11));
        card.setBackground(shape(Color.rgb(20,15,33),Color.rgb(75,54,111)));
        return card;
    }
    private void addDashboardColumn(LinearLayout row,LinearLayout column,boolean wide,int index){
        LinearLayout.LayoutParams p=wide?new LinearLayout.LayoutParams(0,-2,1):new LinearLayout.LayoutParams(-1,-2);
        if(wide&&index>0)p.leftMargin=dp(8);else if(!wide&&index>0)p.topMargin=dp(8);
        row.addView(column,p);
    }
    private void refreshDashboardMarketData(){
        worker.execute(()->{
            try{
                JSONObject ticker=new JSONObject(get("/api/v3/ticker/24hr?symbol=BTCUSDT"));
                JSONArray candles=new JSONArray(get("/api/v3/klines?symbol=BTCUSDT&interval=15m&limit=32"));
                double[] values=new double[candles.length()];
                for(int i=0;i<candles.length();i++)values[i]=candles.getJSONArray(i).getDouble(4);
                final double price=ticker.optDouble("lastPrice"),change=ticker.optDouble("priceChangePercent");
                final double[] chart=values;
                main.post(()->{
                    if(btcPriceView!=null)btcPriceView.setText(String.format(Locale.US,"%,.2f USDT",price));
                    if(btcChangeView!=null){btcChangeView.setText(String.format(Locale.US,"24 SAAT  %+.2f%%  •  BINANCE SPOT",change));btcChangeView.setTextColor(change>=0?GREEN:RED);}
                    if(btcSparkline!=null)btcSparkline.setValues(chart);
                });
            }catch(Exception e){main.post(()->{if(btcChangeView!=null)btcChangeView.setText("Piyasa verisi alınamadı • "+e.getMessage());});}
        });
    }
    private final class MarketSparklineView extends android.view.View{
        private double[] values=new double[0];
        private final android.graphics.Paint line=new android.graphics.Paint(3);
        private final android.graphics.Paint glow=new android.graphics.Paint(3);
        MarketSparklineView(){super(AgentActivity.this);line.setColor(GREEN);line.setStrokeWidth(dp(2));line.setStyle(android.graphics.Paint.Style.STROKE);line.setStrokeCap(android.graphics.Paint.Cap.ROUND);glow.setColor(Color.argb(35,80,224,170));glow.setStrokeWidth(dp(7));glow.setStyle(android.graphics.Paint.Style.STROKE);glow.setStrokeCap(android.graphics.Paint.Cap.ROUND);}
        void setValues(double[] v){values=v==null?new double[0]:v;invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);if(values.length<2)return;
            double min=values[0],max=values[0];for(double v:values){min=Math.min(min,v);max=Math.max(max,v);}
            float pad=dp(5),w=getWidth()-2*pad,h=getHeight()-2*pad;float range=(float)Math.max(0.000001,max-min);
            android.graphics.Path path=new android.graphics.Path();
            for(int i=0;i<values.length;i++){float x=pad+w*i/(values.length-1);float y=pad+h-(float)(values[i]-min)/range*h;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}
            canvas.drawPath(path,glow);canvas.drawPath(path,line);
        }
    }

    @Override protected void onResume(){super.onResume();activityVisible=true;main.post(modelRefresh);if(wakeEnabled&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)wakeController.start();if(selfImproveEnabled)main.postDelayed(selfImproveCycle,2500);}
    @Override protected void onPause(){activityVisible=false;main.removeCallbacks(modelRefresh);main.removeCallbacks(selfImproveCycle);if(wakeController!=null)wakeController.stop();super.onPause();}
    @Override protected void onDestroy(){if(wakeController!=null)wakeController.stop();if(tts!=null){tts.stop();tts.shutdown();}worker.shutdownNow();if(inferenceBridge!=null)inferenceBridge.destroy();super.onDestroy();}
    private void updateSelfImproveButton(){
        if(selfImproveButton!=null)selfImproveButton.setText(selfImproveEnabled
                ?"✦ KENDİNİ GELİŞTİR MODU: AÇIK"
                :"✧ KENDİNİ GELİŞTİR MODU: KAPALI");
    }
    private void toggleSelfImproveMode(){
        if(selfImproveEnabled){
            selfImproveEnabled=false;
            getSharedPreferences("iris_self_improve",MODE_PRIVATE).edit().putBoolean("enabled",false).apply();
            main.removeCallbacks(selfImproveCycle);
            updateSelfImproveButton();
            addMessage("IRIS / GELİŞİM","Kendini geliştir modu kapatıldı. Otomatik ajan değerlendirmeleri durduruldu.",false);
            return;
        }
        if(!agentPrefs.getBoolean("cloud_context_enabled",false)){
            addMessage("IRIS / GELİŞİM","Önce 'ajan ayarları' bölümünde analiz paylaşım iznini açmalısın. İzin olmadan hiçbir veri harici ajanlara gönderilmez.",false);
            showAgentSettings();
            return;
        }
        if(!hasConfiguredRemoteAgent()){
            addMessage("IRIS / GELİŞİM","Önce en az bir Gemini, Groq veya OpenRouter API anahtarı eklemelisin.",false);
            showAgentSettings();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("IRIS • KENDİNİ GELİŞTİR")
            .setMessage("IRIS, son öğrenme günlüğü ve demo performansının özetini izin verdiğin yapay zekâ ajanlarına göndererek öneri alacak. API kotaları kullanılabilir. Gerçek emir gönderilmez, model dosyası veya uygulama kodu otomatik değiştirilmez. Mod yalnızca IRIS ekranı açıkken 30 dakikada bir çalışır. Açalım mı?")
            .setNegativeButton("VAZGEÇ",null)
            .setPositiveButton("MODU AÇ",(d,w)->{
                selfImproveEnabled=true;
                getSharedPreferences("iris_self_improve",MODE_PRIVATE).edit().putBoolean("enabled",true).apply();
                updateSelfImproveButton();
                main.removeCallbacks(selfImproveCycle);
                main.postDelayed(selfImproveCycle,500);
                addMessage("IRIS / GELİŞİM","Kendini geliştir modu açıldı. İlk ajan değerlendirmesi başlatılıyor.",false);
            }).show();
    }
    private void runSelfImprovementReview(){
        if(!selfImproveEnabled||!activityVisible||working||selfImproveRunning)return;
        if(!agentPrefs.getBoolean("cloud_context_enabled",false)||!hasConfiguredRemoteAgent()){
            main.post(()->addMessage("IRIS / GELİŞİM","Ajan paylaşım izni veya API bağlantısı bulunmadığı için gelişim döngüsü beklemeye alındı.",false));
            return;
        }
        final String learning=learningJournal.getSummary();
        final String demo=paperTradingBook.getSummary();
        final String prompt="Sen IRIS'in eleştirel gelişim kurulundaki bağımsız yapay zekâ ajanısın. Aşağıdaki anonimleştirilmiş toplu performans özetlerini incele.\n"
            +"Öğrenme günlüğü:\n"+learning+"\nDemo performansı:\n"+demo+"\n"
            +"Görev: (1) örnek sayısı yeterli mi değerlendir, (2) olası ölçüm yanlılığı ve aşırı uyum risklerini belirt, "
            +"(3) en fazla üç test edilebilir iyileştirme öner, (4) her öneri için başarı ölçütü ve başarısızlık koşulu yaz. "
            +"Eksik veriyi uydurma. Kârlılık garantisi verme. Gerçek emir, API anahtarı veya kod değişikliği talep etme. "
            +"Yanıtın yalnızca öneri niteliğinde olduğunu açıkça belirt.";
        selfImproveRunning=true;
        try {
            worker.execute(()->{
                String report;
                try{
                    IrisMultiAgentCoordinator coordinator=new IrisMultiAgentCoordinator(remoteProviders(),
                        modelReady? p->inferenceBridge.askBlocking(p,320):null);
                    report=coordinator.analyze(prompt).format();
                }catch(Exception e){report="Gelişim değerlendirmesi tamamlanamadı: "+e.getMessage();}
                final String result=report;
                getSharedPreferences("iris_self_improve",MODE_PRIVATE).edit()
                    .putString("last_review",result).putLong("last_review_time",System.currentTimeMillis()).apply();
                selfImproveRunning=false;
                main.post(()->{
                    if(!isFinishing()){
                        addMessage("IRIS / GELİŞİM RAPORU",result,false);
                        if(activityVisible&&selfImproveEnabled)Toast.makeText(this,"IRIS gelişim değerlendirmesi tamamlandı.",Toast.LENGTH_SHORT).show();
                    }
                });
            });
        } catch (RuntimeException error) {
            selfImproveRunning=false;
            addMessage("IRIS / GELİŞİM","Gelişim görevi başlatılamadı: "+error.getMessage(),false);
        }
    }
    private void agentPrefsSafeWake(boolean enabled){getSharedPreferences("iris_voice_settings",MODE_PRIVATE).edit().putBoolean("wake_enabled",enabled).apply();}
    private void toggleWakeMode(){
        if(wakeEnabled){wakeEnabled=false;agentPrefsSafeWake(false);wakeController.stop();wakeToggle.setText("IRIS'İ DİNLE: KAPALI");addMessage("IRIS / SES","Uyandırma kelimesi kapatıldı. Mikrofon dinlemesi durduruldu.",false);return;}
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},WAKE_PERMISSION);return;}
        wakeEnabled=true;agentPrefsSafeWake(true);wakeToggle.setText("IRIS'İ DİNLE: AÇIK");wakeController.start();
        addMessage("IRIS / SES","Uyandırma modu açık. Bu ekran açıkken 'IRIS' diyerek beni çağırabilirsin.",false);
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable shape(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));if(stroke>0)d.setStroke(dp(1),stroke);return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void addMessage(String who,String body,boolean user){
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(14),dp(11),dp(14),dp(11));
        card.setBackground(shape(user?Color.rgb(48,27,76):Color.rgb(24,19,40),user?Color.rgb(112,72,160):Color.rgb(58,45,82)));
        TextView label=text(user?"SEN":"✦  "+who,10,user?Color.rgb(214,174,255):GREEN,true);
        TextView content=text(body,13,WHITE,false);content.setPadding(0,dp(5),0,0);content.setLineSpacing(dp(2),1.0f);card.addView(label);card.addView(content);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(user?dp(300):-1,-2);p.gravity=user?Gravity.RIGHT:Gravity.LEFT;p.setMargins(0,0,0,dp(10));messages.addView(card,p);
        persistConversation();
        scroll.post(()->scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }
    private void submit(){
        String q=input.getText().toString().trim();if(q.isEmpty()||working)return;
        input.setText("");addMessage("SEN",q,true);
        String normalized=q.toLowerCase(Locale.ROOT);
        if(normalized.contains("kendini geliştir")||normalized.contains("kendini gelistir")){
            if(normalized.contains("kapat")||normalized.contains("durdur")){
                if(selfImproveEnabled)toggleSelfImproveMode();
                else addMessage("IRIS / GELİŞİM","Kendini geliştir modu zaten kapalı.",false);
            }else if(selfImproveEnabled){
                if(selfImproveRunning)addMessage("IRIS / GELİŞİM","Bir gelişim değerlendirmesi zaten çalışıyor.",false);
                else if(working)addMessage("IRIS / GELİŞİM","Şu anda başka bir görev sürüyor. Görev bitince yeniden 'Kendini geliştir' diyebilirsin.",false);
                else{
                    addMessage("IRIS / GELİŞİM","Komut alındı. Ajanlar öğrenme günlüğünü ve demo performansını inceliyor; rapor birazdan burada görünecek.",false);
                    runSelfImprovementReview();
                }
            }else{
                addMessage("IRIS / GELİŞİM","Kendini geliştir modu için izin ve ajan bağlantısı kontrol ediliyor.",false);
                toggleSelfImproveMode();
            }
            return;
        }
        if(normalized.contains("gelişim raporu")||normalized.contains("gelisim raporu")){
            android.content.SharedPreferences progress=getSharedPreferences("iris_self_improve",MODE_PRIVATE);
            String report=progress.getString("last_review","");
            addMessage("IRIS / GELİŞİM",report.isEmpty()?"Henüz gelişim raporu yok. Kendini geliştir modunu açarak ilk değerlendirmeyi başlatabilirsin.":report,false);
            return;
        }
        if(normalized.contains("ajan ayar")){showAgentSettings();return;}
        if(normalized.contains("ajanlarla")||normalized.contains("çoklu ajan")||normalized.contains("coklu ajan")){runMultiAgent(q);return;}
        if(normalized.contains("demo")||normalized.contains("portföy")||normalized.contains("portfoy")){
            openAppCommand("portfolio","");
            return;
        }
        if(normalized.contains("öğrenme")||normalized.contains("ogrenme")||normalized.contains("performans")){
            addMessage("IRIS / ÖĞRENME",learningJournal.getSummary(),false);
            return;
        }
        AstraAgentEngine.Request request=AstraAgentEngine.understand(q);
        switch(request.intent){
            case HELP:
                if(isHelpRequest(q)) addMessage("IRIS","Komutlar: “10 coin tara”, “BTC analiz et”, “Piyasa durumu”, “Demo portföyümü göster”. Komut verdiğinde ilgili uygulama ekranını açarım. Gerçek emir gönderilmez.",false);
                else if(isCloudConfigured()) runCloudChat(q);
                else if(modelReady) runTool("Yerel yapay zekâ yanıt hazırlıyor…",()->"Ek piyasa verisi istenmedi.",q);
                else addMessage("IRIS","Genel sohbet için ⚙ ayarlarından IRIS-AI sunucusunu bağla. Yerel Qwen modelini de çevrimdışı yedek olarak kullanabilirsin.",false);
                break;
            case MARKET_STATUS: openAppCommand("market","");break;
            case SCAN_1H: speak("Coinleri tarıyorum. En iyi 10 sonucu uygulamada açıyorum.");openAppCommand("scan","");break;
            case ANALYZE_SYMBOL: speak(request.symbol+" analiz ekranını açıyorum.");openAppCommand("analyze",request.symbol);break;
        }
    }
    private void openAppCommand(String command,String symbol){
        Intent intent=new Intent(this,MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("iris_command",command);
        if(symbol!=null&&!symbol.trim().isEmpty())intent.putExtra("iris_symbol",symbol.trim().toUpperCase(Locale.ROOT));
        try{startActivity(intent);}catch(Exception e){addMessage("IRIS","Uygulama komutu açılamadı: "+e.getMessage(),false);}
    }
    private interface Job { String run() throws Exception; }
    private void speakWakePrompt(){
        if(tts==null){wakeController.listenForCommand();return;}
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
            @Override public void onStart(String id){}
            @Override public void onDone(String id){if("iris_wake_prompt".equals(id))main.postDelayed(()->{if(activityVisible&&wakeEnabled)wakeController.listenForCommand();},350);}
            @Override public void onError(String id){if("iris_wake_prompt".equals(id))main.post(()->{if(activityVisible&&wakeEnabled)wakeController.listenForCommand();});}
        });
        tts.speak("Seni dinliyorum. Nasıl yardımcı olabilirim?",TextToSpeech.QUEUE_FLUSH,null,"iris_wake_prompt");
    }
    private void speak(String message){if(tts!=null){String safe=message==null?"":message;if(safe.length()>900)safe=safe.substring(0,900);tts.speak(safe,TextToSpeech.QUEUE_FLUSH,null,"iris_voice");}}
    private void startVoiceInput(){
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},AUDIO_PERMISSION);return;}
        try{Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR");intent.putExtra(RecognizerIntent.EXTRA_PROMPT,"IRIS'e söyle…");startActivityForResult(intent,VOICE_REQUEST);}
        catch(Exception e){addMessage("IRIS","Bu cihazda sesli tanıma hizmeti kullanılamıyor: "+e.getMessage(),false);}
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==AUDIO_PERMISSION&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)startVoiceInput();else if(requestCode==AUDIO_PERMISSION)addMessage("IRIS","Sesli komut için mikrofon izni gerekli. İstersen yazılı sohbeti kullanabilirsin.",false);else if(requestCode==WAKE_PERMISSION&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED){wakeEnabled=true;agentPrefsSafeWake(true);wakeToggle.setText("IRIS'İ DİNLE: AÇIK");if(activityVisible)wakeController.start();}else if(requestCode==WAKE_PERMISSION){wakeEnabled=false;wakeToggle.setText("IRIS'İ DİNLE: KAPALI");addMessage("IRIS","Uyandırma özelliği için mikrofon izni gerekiyor.",false);}}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==VOICE_REQUEST&&resultCode==RESULT_OK&&data!=null){ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(results!=null&&!results.isEmpty()){input.setText(results.get(0));submit();}}
        else if(requestCode==ATTACHMENT_REQUEST&&resultCode==RESULT_OK&&data!=null&&data.getData()!=null)readTextAttachment(data.getData());
    }
    private boolean isHelpRequest(String q){String s=q.toLowerCase(Locale.ROOT);return s.contains("yardım")||s.contains("ne yap")||s.equals("help");}

    private boolean isCloudConfigured(){
        try{return !providerKeys.get("iris_server_url").trim().isEmpty()&&!providerKeys.get("iris_account_access_token").trim().isEmpty();}catch(Exception e){return false;}
    }
    private IrisCloudClient cloudClient() throws Exception {
        String token=providerKeys.get("iris_account_access_token");
        if(token.trim().isEmpty())throw new IllegalStateException("Önce ⚙ sunucu ayarlarından IRIS hesabınla giriş yap.");
        return new IrisCloudClient(providerKeys.get("iris_server_url"),token);
    }
    private void showCloudSettings(){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(16),dp(8),dp(16),dp(4));
        TextView note=text("IRIS-AI hesabınla giriş yap. Erişim token'ı Android Keystore ile şifrelenir; parola cihazda saklanmaz. Yeni hesap için kayıt anahtarı gerekir. Yalnızca HTTPS sunucuları kabul edilir.",11,MUTED,false);panel.addView(note);
        EditText endpoint=new EditText(this);endpoint.setSingleLine(true);endpoint.setTextColor(WHITE);endpoint.setHintTextColor(MUTED);endpoint.setHint("https://iris-ai.example.com");endpoint.setTextSize(13);endpoint.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        EditText username=new EditText(this);username.setSingleLine(true);username.setTextColor(WHITE);username.setHintTextColor(MUTED);username.setHint("Kullanıcı adı");username.setTextSize(13);
        EditText password=secretInput("Parola (en az 12 karakter)");
        EditText registrationKey=secretInput("Kayıt anahtarı (yalnızca yeni hesap)");
        try{
            String savedEndpoint=providerKeys.get("iris_server_url");
            endpoint.setText(savedEndpoint.isEmpty()?"https://iris-ai-mh5j.onrender.com":savedEndpoint);
            username.setText(agentPrefs.getString("iris_account_username",""));
        }catch(Exception ignored){endpoint.setText("https://iris-ai-mh5j.onrender.com");}
        panel.addView(endpoint);panel.addView(username);panel.addView(password);panel.addView(registrationKey);
        TextView status=text("Oturum: "+(isCloudConfigured()?"GİRİŞ YAPILMIŞ":"GİRİŞ YAPILMAMIŞ"),10,isCloudConfigured()?GREEN:MUTED,true);panel.addView(status);
        Button login=new Button(this);login.setText("GİRİŞ YAP");login.setAllCaps(false);login.setTextColor(WHITE);login.setBackground(shape(Color.rgb(95,35,170),Color.rgb(180,100,255)));panel.addView(login);
        Button register=new Button(this);register.setText("YENİ HESAP OLUŞTUR");register.setAllCaps(false);register.setTextColor(WHITE);register.setBackground(shape(PANEL,Color.rgb(130,75,190)));panel.addView(register);
        Button test=new Button(this);test.setText("OTURUMU TEST ET");test.setAllCaps(false);test.setTextColor(CYAN);test.setBackground(shape(PANEL,Color.rgb(100,65,155)));panel.addView(test);
        Button save=new Button(this);save.setText("SUNUCU ADRESİNİ KAYDET");save.setAllCaps(false);save.setTextColor(CYAN);save.setBackground(shape(PANEL,Color.rgb(75,54,111)));panel.addView(save);
        Button logout=new Button(this);logout.setText("OTURUMU KAPAT");logout.setAllCaps(false);logout.setTextColor(RED);logout.setBackground(shape(PANEL,Color.rgb(120,55,80)));panel.addView(logout);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("IRIS-AI • GÜVENLİ HESAP").setView(panel).setNegativeButton("KAPAT",null).create();
        login.setOnClickListener(v->authenticateIrisAccount(endpoint.getText().toString(),username.getText().toString(),password.getText().toString(),null,false,status,login,register));
        register.setOnClickListener(v->authenticateIrisAccount(endpoint.getText().toString(),username.getText().toString(),password.getText().toString(),registrationKey.getText().toString(),true,status,login,register));
        test.setOnClickListener(v->{
            String testUrl=endpoint.getText().toString().trim();
            login.setEnabled(false);register.setEnabled(false);status.setText("Sunucu ve hesap oturumu doğrulanıyor…");
            worker.execute(()->{
                String result;
                try{new IrisCloudClient(testUrl,providerKeys.get("iris_account_access_token")).checkHealth();result="Bağlantı ve hesap doğrulaması başarılı.";}
                catch(Exception e){result="Test başarısız: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
                final String message=result;main.post(()->{login.setEnabled(true);register.setEnabled(true);status.setText(message);status.setTextColor(message.startsWith("Bağlantı ve hesap")?GREEN:RED);addMessage("IRIS / HESAP",message,false);});
            });
        });
        save.setOnClickListener(v->{
            try{providerKeys.put("iris_server_url",endpoint.getText().toString().trim());addMessage("IRIS / SUNUCU","HTTPS sunucu adresi güvenli ayarlara kaydedildi.",false);status.setText("Sunucu adresi kaydedildi.");}
            catch(Exception e){status.setText("Kaydedilemedi: "+e.getMessage());}
        });
        logout.setOnClickListener(v->{
            try{providerKeys.remove("iris_account_access_token");agentPrefs.edit().remove("iris_account_expires_at").remove("cloud_conversation_id").apply();status.setText("Oturum kapatıldı.");status.setTextColor(MUTED);addMessage("IRIS / HESAP","IRIS hesabından güvenli çıkış yapıldı.",false);}
            catch(Exception e){status.setText("Çıkış tamamlanamadı: "+e.getMessage());}
        });
        dialog.show();
    }
    private void authenticateIrisAccount(String baseUrl,String usernameValue,String passwordValue,String registrationKeyValue,boolean createAccount,TextView status,Button login,Button register){
        String user=usernameValue==null?"":usernameValue.trim(),pass=passwordValue==null?"":passwordValue;
        if(user.length()<3||pass.isEmpty()||(createAccount&&pass.length()<12)){
            status.setText(createAccount?"Kullanıcı adı en az 3, yeni hesap parolası en az 12 karakter olmalı.":"Kullanıcı adı ve parola gerekli.");status.setTextColor(RED);return;
        }
        login.setEnabled(false);register.setEnabled(false);status.setText(createAccount?"IRIS hesabı oluşturuluyor…":"IRIS hesabına giriş yapılıyor…");status.setTextColor(CYAN);
        worker.execute(()->{
            String message;
            try{
                IrisAccountClient account=new IrisAccountClient(baseUrl);
                IrisAccountClient.Session session=createAccount?account.register(user,pass,registrationKeyValue):account.login(user,pass);
                providerKeys.put("iris_server_url",baseUrl.trim());
                providerKeys.put("iris_account_access_token",session.accessToken);
                agentPrefs.edit().putString("iris_account_username",user).putString("iris_account_user_id",session.userId)
                        .putLong("iris_account_expires_at",System.currentTimeMillis()+session.expiresIn*1000L)
                        .remove("cloud_conversation_id").apply();
                message=(createAccount?"Hesap oluşturuldu. ":"Giriş başarılı. ")+ "Güvenli oturum açıldı; erişim token'ı yaklaşık "+Math.max(1,session.expiresIn/60)+" dakika geçerli.";
            }catch(Exception e){message="Hesap işlemi başarısız: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
            final String result=message;
            main.post(()->{login.setEnabled(true);register.setEnabled(true);status.setText(result);status.setTextColor(result.startsWith("Hesap oluşturuldu")||result.startsWith("Giriş başarılı")?GREEN:RED);addMessage("IRIS / HESAP",result,false);});
        });
    }
    private void runCloudChat(String question){
        working=true;send.setEnabled(false);addMessage("IRIS / DÜŞÜNÜYOR","IRIS-AI yanıt hazırlıyor…",false);
        worker.execute(()->{
            String answer;String provider="IRIS-AI";
            try{
                String conversation=agentPrefs.getString("cloud_conversation_id","");
                IrisCloudClient.Reply reply=cloudClient().chat(question,conversation);
                answer=reply.text;provider=reply.provider;
                if(reply.conversationId!=null&&!reply.conversationId.trim().isEmpty())agentPrefs.edit().putString("cloud_conversation_id",reply.conversationId).apply();
            }catch(Exception e){answer="IRIS-AI bağlantısı kurulamadı: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage())+"\n\nSunucu ayarlarını ⚙ bölümünden kontrol edebilirsin.";}
            final String result=answer,source=provider;
            main.post(()->{working=false;send.setEnabled(true);addMessage("IRIS / "+source,result,false);speak(result);});
        });
    }

    private void runTool(String waiting,Job job,String userQuery){
        working=true;send.setEnabled(false);addMessage("IRIS / GÖREV",waiting,false);
        worker.execute(()->{String result;try{String raw=job.run();String prompt="Kullanıcının isteği: "+userQuery+"\n\nIRIS araçlarının gerçek çıktısı:\n"+raw+"\n\nBu verileri değiştirmeden Türkçe açıkla. Yalnızca bu çıktıda bulunan piyasa verilerine dayan; eksik veriyi uydurma. Gerekirse riskleri ve belirsizliği belirt.";String ai="";if(agentPrefs.getBoolean("cloud_context_enabled",false)&&hasConfiguredRemoteAgent()){IrisMultiAgentCoordinator coordinator=new IrisMultiAgentCoordinator(remoteProviders(),modelReady?p->inferenceBridge.askBlocking(p,320):null);result=raw+"\n\n"+coordinator.analyze(prompt).format();}else{if(modelReady)ai=inferenceBridge.askBlocking(prompt,320);result=raw+(ai.isEmpty()?"":"\n\nIRIS YORUMU • YEREL QWEN\n"+ai);} }catch(Exception e){result="Görev tamamlanamadı: "+e.getMessage();}final String out=result;main.post(()->{working=false;send.setEnabled(true);addMessage("IRIS / SONUÇ",out,false);speak(out);});});
    }
    private void runMultiAgent(String userQuery){
        if(!agentPrefs.getBoolean("cloud_context_enabled",false)){
            addMessage("IRIS","Önce 'ajan ayarları' bölümünden sağlayıcı anahtarlarını girip veri paylaşım iznini açmalısın. Yerel Qwen tek başına çalışmaya devam eder.",false);return;
        }
        if(!hasConfiguredRemoteAgent()){
            addMessage("IRIS","Henüz Gemini, Groq veya OpenRouter anahtarı tanımlı değil. 'ajan ayarları' komutunu aç.",false);return;
        }
        runTool("Çoklu ajanlar bağımsız görüş hazırlıyor…",()->marketStatus(),userQuery);
    }
    private List<IrisAiProvider> remoteProviders(){
        return Arrays.asList(new IrisGeminiProvider(providerKeys),new IrisGroqProvider(providerKeys),new IrisOpenRouterProvider(providerKeys));
    }
    private boolean hasConfiguredRemoteAgent(){
        for(IrisAiProvider provider:remoteProviders())if(provider.isConfigured())return true;
        return false;
    }
    private void showAgentSettings(){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(16),dp(8),dp(16),dp(4));
        TextView note=text("Ücretsiz katman kotaları sağlayıcıya göre değişir. Anahtarlar bu cihazda Android Keystore ile şifrelenir. Anahtarlarını sohbet içinde paylaşma.",11,MUTED,false);panel.addView(note);
        EditText gemini=secretInput("Gemini API anahtarı"),groq=secretInput("Groq API anahtarı"),router=secretInput("OpenRouter API anahtarı");
        try{gemini.setText(providerKeys.get("gemini"));groq.setText(providerKeys.get("groq"));router.setText(providerKeys.get("openrouter"));}catch(Exception ignored){}
        panel.addView(gemini);
        Button testGemini=new Button(this);
        testGemini.setText("GEMINI BAĞLANTISINI TEST ET");
        testGemini.setAllCaps(false);
        testGemini.setTextColor(CYAN);
        testGemini.setBackground(shape(BG,Color.rgb(55,105,130)));
        panel.addView(testGemini);
        TextView geminiTestStatus=text("Bağlantı testi henüz yapılmadı.",10,MUTED,false);
        panel.addView(geminiTestStatus);
        testGemini.setOnClickListener(v->testGeminiConnection(gemini.getText().toString(),testGemini,geminiTestStatus));
        panel.addView(groq);panel.addView(router);
        CheckBox consent=new CheckBox(this);consent.setText("Analiz metnini bu sağlayıcılara göndermeye izin veriyorum.");consent.setTextColor(WHITE);consent.setChecked(agentPrefs.getBoolean("cloud_context_enabled",false));panel.addView(consent);
        TextView privacy=text("İzin kapalıysa bulut servislerine veri gönderilmez. Ücretsiz kota ve veri politikaları değişebilir.",10,MUTED,false);panel.addView(privacy);
        ScrollView scroller=new ScrollView(this);scroller.addView(panel);
        new AlertDialog.Builder(this).setTitle("IRIS • ÜCRETSİZ AJANLAR").setView(scroller)
            .setNegativeButton("KAPAT",null)
            .setNeutralButton("ANAHTARLARI SİL",(d,w)->{providerKeys.remove("gemini");providerKeys.remove("groq");providerKeys.remove("openrouter");agentPrefs.edit().putBoolean("cloud_context_enabled",false).apply();})
            .setPositiveButton("KAYDET",(d,w)->{try{providerKeys.put("gemini",gemini.getText().toString());providerKeys.put("groq",groq.getText().toString());providerKeys.put("openrouter",router.getText().toString());agentPrefs.edit().putBoolean("cloud_context_enabled",consent.isChecked()).apply();Toast.makeText(this,"Ajan ayarları kaydedildi.",Toast.LENGTH_LONG).show();}catch(Exception e){Toast.makeText(this,"Kaydedilemedi: "+e.getMessage(),Toast.LENGTH_LONG).show();}}).show();
    }
    private void testGeminiConnection(String apiKey,Button button,TextView status){
        String candidate=apiKey==null?"":apiKey.trim();
        if(candidate.isEmpty()){
            status.setText("Önce Gemini API anahtarını gir. Anahtar kaydedilmeden test edilir.");
            addMessage("IRIS / GEMINI","Önce Gemini API anahtarını gir. Bağlantı testi anahtarı kaydetmeden çalışır.",false);
            return;
        }
        button.setEnabled(false);
        status.setText("Gemini API bağlantısı test ediliyor…");
        addMessage("IRIS / GEMINI","Gemini API bağlantısı test ediliyor…",false);
        try{
            worker.execute(()->{
                String result;
                try{
                    new IrisGeminiProvider(providerKeys).testConnection(candidate);
                    result="Bağlantı başarılı. Gemini API anahtarı ve model erişimi doğrulandı. Anahtar henüz kaydedilmedi; kalıcı kullanmak için KAYDET'e bas.";
                }catch(Exception error){
                    result="Bağlantı başarısız: "+(error.getMessage()==null?error.getClass().getSimpleName():error.getMessage());
                }
                final String message=result;
                main.post(()->{
                    if(!isFinishing()){
                        button.setEnabled(true);
                        status.setText(message);
                        status.setTextColor(message.startsWith("Bağlantı başarılı")?GREEN:RED);
                        addMessage("IRIS / GEMINI",message,false);
                    }
                });
            });
        }catch(RuntimeException error){
            button.setEnabled(true);
            status.setText("Test başlatılamadı: "+error.getMessage());
            status.setTextColor(RED);
            addMessage("IRIS / GEMINI","Test başlatılamadı: "+error.getMessage(),false);
        }
    }
    private EditText secretInput(String hint){
        EditText field=new EditText(this);field.setSingleLine(true);field.setTextColor(WHITE);field.setHintTextColor(MUTED);field.setHint(hint);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);field.setTextSize(13);return field;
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
        ArrayList<String> learningRows=new ArrayList<>();
        for(String symbol:symbols){
            try{
                JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval=1h&limit=120"));
                int n=k.length();long now=System.currentTimeMillis();while(n>0&&k.getJSONArray(n-1).getLong(6)>=now)n--;
                if(n<60){rows.add(symbol+" • yeterli kapanmış mum yok");continue;}
                double[] open=new double[n],high=new double[n],low=new double[n],close=new double[n],volume=new double[n];
                long[] candleCloseTimes=new long[n];
                for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);open[i]=x.getDouble(1);high[i]=x.getDouble(2);low[i]=x.getDouble(3);close[i]=x.getDouble(4);volume[i]=x.getDouble(5);candleCloseTimes[i]=x.getLong(6);}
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
                String learningNote=learningJournal.observe(symbol,verdict,close,candleCloseTimes,total);
                if(!learningNote.isEmpty())learningRows.add(learningNote);
                String demoNote=paperTradingBook.observe(symbol,verdict,high,low,close);
                if(!demoNote.isEmpty())learningRows.add("DEMO • "+demoNote);
            }catch(Exception e){rows.add(symbol+" • veri alınamadı ("+e.getMessage()+")");}
        }
        rows.sort((a,b)->Integer.compare(rank(b),rank(a)));
        StringBuilder out=new StringBuilder(requested.isEmpty()?"1 SAATLİK TARAMA SONUCU\n":"PARİTE ANALİZİ\n");
        for(String row:rows)out.append("• ").append(row).append("\n");
        if(!learningRows.isEmpty()){out.append("\n\nIRIS ÖĞRENME GÜNLÜĞÜ\n");for(String note:learningRows)out.append("• ").append(note).append("\n");}
        out.append("\n\n").append(paperTradingBook.getSummary());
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
}
