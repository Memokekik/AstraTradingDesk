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
    private final int BG=Color.rgb(7,12,24), PANEL=Color.rgb(17,26,44), MUTED=Color.rgb(145,160,183), CYAN=Color.rgb(0,220,210), GREEN=Color.rgb(0,215,145), RED=Color.rgb(255,86,112), WHITE=Color.WHITE;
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
        LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(16),dp(10),dp(16),dp(8)); root.setBackgroundColor(BG); setContentView(root);

        LinearLayout header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark=text("◉",27,Color.rgb(190,120,255),true); mark.setGravity(Gravity.CENTER);
        mark.setBackground(shape(Color.rgb(37,24,62),Color.rgb(112,72,165)));
        header.addView(mark,new LinearLayout.LayoutParams(dp(44),dp(44)));
        LinearLayout brand=new LinearLayout(this); brand.setOrientation(1); brand.setPadding(dp(10),0,0,0);
        TextView title=text("IRIS",20,WHITE,true); brand.addView(title);
        TextView subtitle=text("KİŞİSEL YAPAY ZEKÂ ASİSTANI",8,MUTED,true); brand.addView(subtitle);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView mode=text("✦ AJAN MERKEZİ",9,GREEN,true); mode.setPadding(dp(8),dp(6),dp(8),dp(6));
        mode.setBackground(shape(Color.rgb(12,43,42),0)); header.addView(mode);
        TextView settings=text("⚙",21,WHITE,true); settings.setGravity(Gravity.CENTER);
        settings.setOnClickListener(v->showAgentSettings()); header.addView(settings,new LinearLayout.LayoutParams(dp(40),dp(42)));
        TextView back=text("‹",26,Color.rgb(195,145,255),true); back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v->finish()); header.addView(back,new LinearLayout.LayoutParams(dp(30),dp(42)));
        root.addView(header);

        LinearLayout hero=new LinearLayout(this); hero.setOrientation(1); hero.setPadding(dp(16),dp(14),dp(16),dp(13));
        hero.setBackground(gradient(Color.rgb(42,25,76),Color.rgb(15,28,52),dp(20)));
        LinearLayout.LayoutParams heroParams=new LinearLayout.LayoutParams(-1,-2);
        heroParams.setMargins(0,dp(10),0,dp(8)); root.addView(hero,heroParams);
        TextView eyebrow=text("✦  IRIS INTELLIGENCE",9,Color.rgb(210,170,255),true); hero.addView(eyebrow);
        TextView greeting=text("Merhaba, ben IRIS.",21,WHITE,true); greeting.setPadding(0,dp(5),0,dp(3)); hero.addView(greeting);
        TextView intro=text("Sorularını yanıtlar, ajanları koordine eder ve Binance Spot verilerini analiz ederim.",10,Color.rgb(211,215,232),false); hero.addView(intro);
        LinearLayout tags=new LinearLayout(this); tags.setGravity(Gravity.CENTER_VERTICAL); tags.setPadding(0,dp(10),0,0);
        TextView agents=text("✦ ÇOKLU AJAN",8,Color.rgb(218,190,255),true); agents.setPadding(dp(8),dp(6),dp(8),dp(6));
        agents.setBackground(shape(Color.rgb(61,39,91),0)); tags.addView(agents);
        TextView spot=text("◈ BINANCE SPOT",8,Color.rgb(150,230,219),true); spot.setPadding(dp(8),dp(6),dp(8),dp(6));
        spot.setBackground(shape(Color.rgb(18,57,59),0)); LinearLayout.LayoutParams spotP=new LinearLayout.LayoutParams(-2,-2);
        spotP.setMargins(dp(7),0,0,0); tags.addView(spot); hero.addView(tags);

        tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("tr","TR"));});
        wakeEnabled=getSharedPreferences("iris_voice_settings",MODE_PRIVATE).getBoolean("wake_enabled",false);
        wakeController=new VoiceWakeController(this,new VoiceWakeController.Listener(){
            @Override public void onWakeWord(){main.post(()->{if(!activityVisible||!wakeEnabled)return;speakWakePrompt();});}
            @Override public void onCommand(String command){main.post(()->{if(!activityVisible||!wakeEnabled)return;input.setText(command);submit();});}
            @Override public void onUnavailable(String reason){
                main.post(()->{wakeEnabled=false;agentPrefsSafeWake(false);if(wakeToggle!=null)wakeToggle.setText("DİNLE: KAPALI");addMessage("IRIS / SES",reason,false);});
            }
        });
        modelManager=new AstraModelManager(this);
        inferenceBridge=new AstraInferenceBridge(this);
        learningJournal=new IrisLearningJournal(this);
        paperTradingBook=new IrisPaperTradingBook(this);
        providerKeys=new IrisProviderKeyStore(this);
        agentPrefs=getSharedPreferences("iris_multi_agent_settings",MODE_PRIVATE);
        selfImproveEnabled=getSharedPreferences("iris_self_improve",MODE_PRIVATE).getBoolean("enabled",false);

        TextView quickTitle=text("HIZLI BAŞLANGIÇ",9,MUTED,true);
        quickTitle.setPadding(dp(2),dp(2),0,dp(5)); root.addView(quickTitle);
        HorizontalScrollView quickScroll=new HorizontalScrollView(this); quickScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout quickRow=new LinearLayout(this); quickRow.setGravity(Gravity.CENTER_VERTICAL);
        quickRow.addView(quickChip("✧  Bana yardımcı ol",()->sendQuickPrompt("Bugün neler yapabilirsin?")));
        quickRow.addView(quickChip("⌁  Piyasayı tara",()->sendQuickPrompt("10 coin tara")));
        quickRow.addView(quickChip("₿  BTC analizi",()->sendQuickPrompt("BTC analiz et")));
        quickScroll.addView(quickRow); root.addView(quickScroll);

        LinearLayout localPanel=new LinearLayout(this); localPanel.setGravity(Gravity.CENTER_VERTICAL);
        localPanel.setPadding(dp(10),dp(6),dp(10),dp(6)); localPanel.setBackground(shape(PANEL,Color.rgb(45,48,75)));
        TextView localIcon=text("◉",15,Color.rgb(190,145,255),true); localPanel.addView(localIcon);
        LinearLayout localCopy=new LinearLayout(this); localCopy.setOrientation(1); localCopy.setPadding(dp(8),0,0,0);
        TextView localTitle=text("CİHAZ İÇİ YEREL MODEL",9,WHITE,true); localCopy.addView(localTitle);
        modelStatus=text("Qwen2.5-1.5B • İsteğe bağlı yerel destek",8,MUTED,false); localCopy.addView(modelStatus);
        localPanel.addView(localCopy,new LinearLayout.LayoutParams(0,-2,1));
        modelButton=new Button(this); modelButton.setText("YÖNET"); modelButton.setTextSize(9); modelButton.setAllCaps(false);
        modelButton.setTextColor(Color.rgb(210,180,255)); modelButton.setMinHeight(0); modelButton.setMinimumHeight(0);
        modelButton.setPadding(dp(8),0,dp(8),0); modelButton.setBackground(shape(Color.rgb(49,35,72),0)); localPanel.addView(modelButton);
        LinearLayout.LayoutParams localP=new LinearLayout.LayoutParams(-1,-2); localP.setMargins(0,dp(7),0,dp(6)); root.addView(localPanel,localP);
        modelButton.setOnClickListener(v->{if(modelManager.getStatus().downloaded){loadLocalModel();return;}try{long id=modelManager.startDownload();if(id>0)Toast.makeText(this,"Model indirme kuyruğa alındı.",Toast.LENGTH_LONG).show();refreshModelStatus();}catch(Exception e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}});

        selfImproveButton=new Button(this); selfImproveButton.setAllCaps(false); selfImproveButton.setTextSize(10);
        selfImproveButton.setTextColor(Color.rgb(220,185,255)); selfImproveButton.setBackground(shape(PANEL,Color.rgb(105,65,150)));
        updateSelfImproveButton(); LinearLayout.LayoutParams improveParams=new LinearLayout.LayoutParams(-1,dp(38));
        improveParams.bottomMargin=dp(7); root.addView(selfImproveButton,improveParams);
        selfImproveButton.setOnClickListener(v->toggleSelfImproveMode());

        LinearLayout chatHeading=new LinearLayout(this); chatHeading.setGravity(Gravity.CENTER_VERTICAL);
        TextView chatTitle=text("SOHBET",10,WHITE,true); chatHeading.addView(chatTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView chatHint=text("GÜVENLİ • SESLİ YANIT",8,MUTED,true); chatHeading.addView(chatHint); root.addView(chatHeading);
        scroll=new ScrollView(this); scroll.setFillViewport(false); scroll.setVerticalScrollBarEnabled(false);
        messages=new LinearLayout(this); messages.setOrientation(1); messages.setPadding(0,dp(7),0,dp(7));
        scroll.addView(messages); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout composerShell=new LinearLayout(this); composerShell.setGravity(Gravity.CENTER_VERTICAL);
        composerShell.setPadding(dp(6),dp(5),dp(6),dp(5)); composerShell.setBackground(shape(Color.rgb(17,23,40),Color.rgb(76,57,105)));
        input=new EditText(this); input.setSingleLine(true); input.setTextColor(WHITE); input.setHintTextColor(MUTED);
        input.setHint("IRIS'e bir şey sor…"); input.setTextSize(13); input.setPadding(dp(9),dp(8),dp(7),dp(8));
        input.setBackgroundColor(Color.TRANSPARENT); input.setImeOptions(EditorInfo.IME_ACTION_SEND); input.setInputType(InputType.TYPE_CLASS_TEXT);
        composerShell.addView(input,new LinearLayout.LayoutParams(0,dp(44),1));
        wakeToggle=new Button(this); wakeToggle.setText(wakeEnabled?"DİNLE: AÇIK":"DİNLE: KAPALI"); wakeToggle.setTextSize(8);
        wakeToggle.setAllCaps(false); wakeToggle.setTextColor(Color.rgb(205,160,255));
        wakeToggle.setBackground(shape(Color.rgb(44,34,64),0)); composerShell.addView(wakeToggle,new LinearLayout.LayoutParams(dp(82),dp(42)));
        voice=new Button(this); voice.setText("🎙"); voice.setTextSize(16); voice.setTextColor(Color.rgb(205,165,255));
        voice.setAllCaps(false); voice.setBackground(shape(Color.rgb(44,34,64),0));
        LinearLayout.LayoutParams voiceP=new LinearLayout.LayoutParams(dp(40),dp(42)); voiceP.setMargins(dp(5),0,0,0); composerShell.addView(voice,voiceP);
        send=new Button(this); send.setText("➤"); send.setTextSize(19); send.setTextColor(WHITE); send.setAllCaps(false);
        send.setBackground(shape(Color.rgb(111,66,165),0)); LinearLayout.LayoutParams sendP=new LinearLayout.LayoutParams(dp(42),dp(42));
        sendP.setMargins(dp(5),0,0,0); composerShell.addView(send,sendP);
        LinearLayout.LayoutParams composerP=new LinearLayout.LayoutParams(-1,-2); composerP.setMargins(0,dp(6),0,0); root.addView(composerShell,composerP);
        send.setOnClickListener(v->submit()); voice.setOnClickListener(v->startVoiceInput());
        wakeToggle.setOnClickListener(v->toggleWakeMode());
        input.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEND){submit();return true;}return false;});
        addMessage("IRIS","Merhaba! Ben IRIS. Yerel Qwen, izin verdiğin Gemini/Groq/OpenRouter ajanları, Binance Spot analizleri ve demo performans günlüğüyle çalışırım. 'IRIS' uyandırma modu yalnızca sen açtığında bu ekran açıkken dinler. Gerçek emir gönderilmez.",false);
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
    private GradientDrawable gradient(int start,int end,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{start,end});d.setCornerRadius(radius);d.setStroke(dp(1),Color.rgb(78,55,112));return d;}
    private TextView quickChip(String label,Runnable action){TextView chip=text(label,10,Color.rgb(221,207,245),true);chip.setPadding(dp(12),dp(8),dp(12),dp(8));chip.setBackground(shape(Color.rgb(29,27,48),Color.rgb(69,55,91)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(0,0,dp(7),0);chip.setLayoutParams(p);chip.setOnClickListener(v->action.run());return chip;}
    private void sendQuickPrompt(String prompt){input.setText(prompt);submit();}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private void addMessage(String who,String body,boolean user){
        LinearLayout row=new LinearLayout(this);row.setOrientation(1);row.setGravity(user?Gravity.RIGHT:Gravity.LEFT);
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setPadding(dp(13),dp(10),dp(13),dp(10));
        card.setBackground(user?shape(Color.rgb(42,31,64),Color.rgb(106,72,143)):shape(Color.rgb(17,26,44),Color.rgb(43,58,78)));
        TextView label=text(user?"SEN":"✦  "+who,9,user?Color.rgb(205,170,255):GREEN,true);card.addView(label);
        TextView content=text(body,13,WHITE,false);content.setLineSpacing(dp(2),1.0f);content.setPadding(0,dp(5),0,0);card.addView(content);
        row.addView(card,new LinearLayout.LayoutParams(user?-2:-1,-2));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(9));messages.addView(row,p);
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
                else if(modelReady) runTool("Yerel yapay zekâ yanıt hazırlıyor…",()->"Ek piyasa verisi istenmedi.",q);
                else addMessage("IRIS","Genel sohbet için ücretsiz yerel modeli indir. Piyasa taraması ve analiz komutları yine kullanılabilir.",false);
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
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==VOICE_REQUEST&&resultCode==RESULT_OK&&data!=null){ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(results!=null&&!results.isEmpty()){input.setText(results.get(0));submit();}}}
    private boolean isHelpRequest(String q){String s=q.toLowerCase(Locale.ROOT);return s.contains("yardım")||s.contains("ne yap")||s.equals("help");}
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
