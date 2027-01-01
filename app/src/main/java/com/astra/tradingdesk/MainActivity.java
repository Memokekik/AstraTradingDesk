package com.astra.tradingdesk;

import com.astra.tradingdesk.core.TechnicalAnalysis;
import com.astra.tradingdesk.core.RiskCalculator;
import com.astra.tradingdesk.core.PaperTradingEngine;
import com.astra.tradingdesk.core.PaperPerformanceStats;
import com.astra.tradingdesk.core.PatternDetector;
import com.astra.tradingdesk.core.PriceActionAnalysis;
import com.astra.tradingdesk.core.SmartMoneyAnalysis;
import com.astra.tradingdesk.core.BacktestEngine;
import com.astra.tradingdesk.core.IrisScanEngine;
import com.astra.tradingdesk.core.AutoPaperTrader;
import com.astra.tradingdesk.core.IrisLearningJournal;
import com.astra.tradingdesk.core.FuturesResearchJournal;
import com.astra.tradingdesk.core.IrisPaperTradeSync;
import com.astra.tradingdesk.core.FuturesSignalEngine;
import com.astra.tradingdesk.core.FuturesLeveragePolicy;
import com.astra.tradingdesk.core.FuturesPaperTradingEngine;
import com.astra.tradingdesk.core.FuturesBacktestEngine;
import com.astra.tradingdesk.core.FuturesHistoricalDataProvider;
import com.astra.tradingdesk.core.SharedDemoWallet;
import com.astra.tradingdesk.core.DemoTradeLearningAnalyzer;
import com.astra.tradingdesk.core.IrisStrategyLab;
import com.astra.tradingdesk.core.IrisWalkForwardValidator;
import com.astra.tradingdesk.core.IrisWalkForwardAssessment;
import com.astra.tradingdesk.core.IrisRegimeRobustness;
import com.astra.tradingdesk.core.IrisEvidenceStrategySelector;
import com.astra.tradingdesk.core.IrisRiskProtection;
import com.astra.tradingdesk.core.IrisForwardDemoValidator;
import com.astra.tradingdesk.core.IrisAutonomousDemoGate;
import com.astra.tradingdesk.core.IrisDemoAdaptiveLearning;
import com.astra.tradingdesk.core.IrisDemoLearningLedger;
import com.astra.tradingdesk.core.IrisBackupManager;

import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.*;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final String[] API_BASES={"https://api.binance.com","https://api1.binance.com","https://api2.binance.com","https://api3.binance.com","https://data-api.binance.vision"};
    private static final String ALERT_CHANNEL="astra_signals";
    private final HashSet<String> notifiedAlerts=new HashSet<>();
    private final int BG=Color.rgb(7,12,24), PANEL=Color.rgb(17,26,44), MUTED=Color.rgb(145,160,183), CYAN=Color.rgb(0,220,210), GREEN=Color.rgb(0,215,145), RED=Color.rgb(255,86,112), WHITE=Color.WHITE;
    private final ExecutorService worker=Executors.newFixedThreadPool(3);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayList<JSONObject> tickers=new ArrayList<>();
    private final HashSet<String> watch=new HashSet<>();
    private android.content.SharedPreferences prefs;
    private final ArrayList<String> signals=new ArrayList<>();
    private final ArrayList<String> scanResults=new ArrayList<>();
    private final ArrayList<ScanCandidate> scanCandidates=new ArrayList<>();
    private boolean scanBusy=false;
    private boolean quickBusy=false;
    private String quickInterval="5m";
    private final ArrayList<FuturesSignalEngine.Result> quickSignals=new ArrayList<>();
    private final PaperTradingEngine paper=new PaperTradingEngine();
    private final FuturesPaperTradingEngine futuresPaper=new FuturesPaperTradingEngine();
    private final SharedDemoWallet sharedWallet=new SharedDemoWallet();
    private final IrisRiskProtection riskProtection=new IrisRiskProtection();
    private final IrisForwardDemoValidator forwardDemoValidator=new IrisForwardDemoValidator(1000.0);
    private String futuresDay="";
    private double futuresDayStart=0;
    private boolean futuresPriceBusy=false;
    private IrisLearningJournal learningJournal;
    private final IrisDemoLearningLedger demoLearningLedger=new IrisDemoLearningLedger();
    private FuturesResearchJournal futuresResearchJournal;
    private IrisPaperTradeSync paperTradeSync;
    private boolean autoDemoEnabled=false;
    private boolean autoSpotDemoEnabled=false;
    private boolean autoFuturesDemoEnabled=false;
    private boolean autoFuturesBusy=false;
    private boolean historicalBacktestBusy=false;
    private int historicalBacktestDays=30;
    private String historicalBacktestStatus="Henüz gerçek piyasa geçmişi backtesti çalıştırılmadı.";
    private boolean strategyLabBusy=false;
    private String strategyLabSymbol="BTCUSDT";
    private String strategyLabStatus="Henüz strateji laboratuvarı çalıştırılmadı.";
    private boolean walkForwardBusy=false;
    private String walkForwardStatus="Henüz ileri test doğrulaması çalıştırılmadı.";
    private boolean regimeRobustnessBusy=false;
    private String regimeRobustnessStatus="Henüz piyasa rejimi dayanıklılık testi çalıştırılmadı.";
    private boolean evidenceSelectionBusy=false;
    private String evidenceSelectionStatus="Henüz kanıta dayalı profil seçimi çalıştırılmadı.";
    private boolean automaticResearchBusy=false;
    private String automaticResearchStatus="Otomatik 30/60/90 günlük piyasa araştırması henüz çalışmadı.";
    private long lastAutomaticResearchAt=0L;
    private String autoFuturesStatus="Henüz otomatik Futures taraması yapılmadı.";
    private String autoDemoDay="";
    private double autoDemoDayStart=0;
    private String autoDemoStatus="Henüz demo taraması yapılmadı.";
    private LinearLayout root, content, nav, topBar;
    private TextView status;
    private String page="PİYASA", interval="1h", selected="BTCUSDT", marketFilter="TÜMÜ", previousPage="SONUÇLAR";
    private EditText search;
    private boolean busy=false;
    private boolean activityResumed=false;
    private CandleChartView liveChart;
    private TextView liveQuote;
    private boolean liveFetchBusy=false;
    private String liveSymbol="";
    private long liveOpenTime=-1L;
    private long marketLastUpdatedAt=0L;
    private long liveLastUpdatedAt=0L;
    private long futuresLastUpdatedAt=0L;
    private final DecimalFormat fmt=new DecimalFormat("#,##0.########");
    private final Runnable refreshLoop=new Runnable(){public void run(){if(!activityResumed)return;loadTickers();if(activityResumed)handler.postDelayed(this,30000);}};
    private final Runnable futuresPriceLoop=new Runnable(){public void run(){if(!activityResumed||futuresPaper.getOpenCount()==0)return;refreshFuturesDemoPrices();if(activityResumed&&futuresPaper.getOpenCount()>0)handler.postDelayed(this,15000);}};
    private final Runnable autoScanLoop=new Runnable(){public void run(){if(!activityResumed||!autoSpotDemoEnabled)return;scanOneHourMarket();if(activityResumed&&autoSpotDemoEnabled)handler.postDelayed(this,300000);}};
    private final Runnable autoFuturesLoop=new Runnable(){public void run(){if(!activityResumed||!autoFuturesDemoEnabled)return;scanAndExecuteAutoFutures();if(activityResumed&&autoFuturesDemoEnabled)handler.postDelayed(this,300000);}};
    private final Runnable autoResearchLoop=new Runnable(){public void run(){
        if(!activityResumed)return;
        runAutomaticFuturesResearch();
        if(activityResumed)handler.postDelayed(this,6L*60L*60L*1000L);
    }};
    private final Runnable liveChartLoop=new Runnable(){public void run(){
        if(!activityResumed||liveChart==null||!page.equals("TARAMA")||!selected.equals(liveSymbol)||liveFetchBusy)return;
        liveFetchBusy=true;final String symbol=liveSymbol,frame=interval;
        worker.execute(()->{try{
            JSONArray rows=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval="+frame+"&limit=2"));
            if(rows.length()>0){JSONArray k=rows.getJSONArray(rows.length()-1);long openTime=k.getLong(0);double op=k.getDouble(1),hi=k.getDouble(2),lo=k.getDouble(3),cl=k.getDouble(4),vol=k.getDouble(5);
                runOnUiThread(()->{if(liveChart!=null&&page.equals("TARAMA")&&selected.equals(symbol)){liveChart.updateLiveCandle(openTime,op,hi,lo,cl,vol);if(liveQuote!=null){liveLastUpdatedAt=System.currentTimeMillis();liveQuote.setText("● CANLI  "+fmt.format(cl)+" USDT  •  "+clock(liveLastUpdatedAt));liveQuote.setTextColor(GREEN);}}});
            }
        }catch(Exception error){String detail=error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();runOnUiThread(()->{if(liveQuote!=null&&page.equals("TARAMA")&&selected.equals(symbol)){String last=liveLastUpdatedAt>0?" • Son başarılı: "+clock(liveLastUpdatedAt):"";liveQuote.setText("⚠ VERİ YENİLENEMEDİ: "+detail+last);liveQuote.setTextColor(RED);}});}finally{liveFetchBusy=false;if(activityResumed&&liveChart!=null&&page.equals("TARAMA")&&selected.equals(symbol))handler.postDelayed(this,2500);}});
    }};

    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null)page=b.getString("iris_page","PİYASA");getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);prefs=getSharedPreferences("astra_local",MODE_PRIVATE);demoLearningLedger.restoreState(prefs.getString("iris_demo_learning_ledger",""));riskProtection.restoreState(prefs.getString("iris_risk_protection_state",""));forwardDemoValidator.restoreState(prefs.getString("iris_forward_demo_state",""));strategyLabStatus=prefs.getString("strategy_lab_status",strategyLabStatus);walkForwardStatus=prefs.getString("walk_forward_status",walkForwardStatus);regimeRobustnessStatus=prefs.getString("regime_robustness_status",regimeRobustnessStatus);evidenceSelectionStatus=prefs.getString("evidence_selection_status",evidenceSelectionStatus);automaticResearchStatus=prefs.getString("auto_research_status",automaticResearchStatus);lastAutomaticResearchAt=prefs.getLong("auto_research_last_at",0L);learningJournal=new IrisLearningJournal(this);futuresResearchJournal=new FuturesResearchJournal(this);paperTradeSync=new IrisPaperTradeSync(this);String saved=prefs.getString("watchlist","");if(!saved.isEmpty())watch.addAll(Arrays.asList(saved.split(",")));paper.restoreState(prefs.getString("paper_state",""));futuresPaper.restoreState(prefs.getString("futures_paper_state",""));rebuildSharedWallet();futuresDay=prefs.getString("futures_day","");futuresDayStart=prefs.getFloat("futures_day_start",0f);ensureFuturesDay();autoDemoEnabled=prefs.getBoolean("auto_demo_enabled",false);autoSpotDemoEnabled=prefs.getBoolean("auto_spot_demo_enabled",autoDemoEnabled);autoFuturesDemoEnabled=prefs.getBoolean("auto_futures_demo_enabled",autoDemoEnabled);autoDemoEnabled=autoSpotDemoEnabled||autoFuturesDemoEnabled;autoDemoDay=prefs.getString("auto_demo_day","");autoDemoDayStart=prefs.getFloat("auto_demo_day_start",0f);ensureAutoDemoDay();createAlertChannel();requestAlertPermission();buildShell();handleIrisCommand(getIntent());}
    @Override protected void onResume(){super.onResume();activityResumed=true;if(paperTradeSync!=null)worker.execute(()->paperTradeSync.flush());handler.removeCallbacks(refreshLoop);handler.removeCallbacks(autoScanLoop);handler.removeCallbacks(autoFuturesLoop);handler.removeCallbacks(autoResearchLoop);handler.removeCallbacks(futuresPriceLoop);handler.removeCallbacks(liveChartLoop);loadTickers();handler.postDelayed(refreshLoop,30000);long researchDelay=lastAutomaticResearchAt<=0?10000L:Math.max(10000L,6L*60L*60L*1000L-(System.currentTimeMillis()-lastAutomaticResearchAt));handler.postDelayed(autoResearchLoop,researchDelay);if(autoSpotDemoEnabled)handler.postDelayed(autoScanLoop,5000);if(autoFuturesDemoEnabled)handler.postDelayed(autoFuturesLoop,7000);if(futuresPaper.getOpenCount()>0)handler.postDelayed(futuresPriceLoop,15000);if(liveChart!=null&&page.equals("TARAMA"))handler.post(liveChartLoop);}
    @Override protected void onPause(){activityResumed=false;handler.removeCallbacks(refreshLoop);handler.removeCallbacks(autoScanLoop);handler.removeCallbacks(autoFuturesLoop);handler.removeCallbacks(autoResearchLoop);handler.removeCallbacks(futuresPriceLoop);handler.removeCallbacks(liveChartLoop);syncDemoLearningLedger();if(prefs!=null){prefs.edit().putString("paper_state",paper.exportState()).putString("futures_paper_state",futuresPaper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).putString("iris_risk_protection_state",riskProtection.exportState()).putString("iris_forward_demo_state",forwardDemoValidator.exportState()).putString("iris_demo_learning_ledger",demoLearningLedger.exportState()).apply();}super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){out.putString("iris_page",page);super.onSaveInstanceState(out);}
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        handleIrisCommand(intent);
    }
    private void handleIrisCommand(Intent intent){
        if(intent==null)return;
        String command=intent.getStringExtra("iris_command");
        if(command==null||command.trim().isEmpty())return;
        if("scan".equals(command)){
            scanOneHourMarket();
        }else if("analyze".equals(command)){
            String symbol=intent.getStringExtra("iris_symbol");
            if(symbol==null)return;
            symbol=symbol.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]","");
            if(!symbol.matches("[A-Z0-9]{2,15}"))return;
            if(!symbol.endsWith("USDT"))symbol=symbol+"USDT";
            selected=symbol;interval="1h";previousPage="PİYASA";page="TARAMA";render();
        }else if("portfolio".equals(command)){
            stopLiveChart();page="PORTFÖY";render();
        }else if("market".equals(command)){
            stopLiveChart();page="PİYASA";render();
            if(!busy)loadTickers();
        }
        intent.removeExtra("iris_command");
        intent.removeExtra("iris_symbol");
    }

    // Tek geri akışı: ekrandaki GERİ düğmesi ve Android geri tuşu aynı davranır.
    private void navigateBack(){
        if("TARAMA".equals(page)){
            page=previousPage;
            stopLiveChart();
            render();
        }else if(!"PİYASA".equals(page)){
            page="PİYASA";
            stopLiveChart();
            render();
        }else{
            super.onBackPressed();
        }
    }
    @Override public void onBackPressed(){navigateBack();}
    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable rounded(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));if(stroke>0)d.setStroke(dp(1),stroke);return d;}
    private class PullRefreshScrollView extends ScrollView {
        private float downY;
        private boolean refreshed;
        PullRefreshScrollView(android.content.Context context){super(context);}
        @Override public boolean onTouchEvent(android.view.MotionEvent event){
            if(event.getAction()==android.view.MotionEvent.ACTION_DOWN){downY=event.getY();refreshed=false;}
            else if(event.getAction()==android.view.MotionEvent.ACTION_MOVE && getScrollY()==0 && !refreshed && event.getY()-downY>dp(76)){
                refreshed=true;
                if(!busy){Toast.makeText(MainActivity.this,"Binance Spot verileri yenileniyor…",Toast.LENGTH_SHORT).show();loadTickers();}
            } else if(event.getAction()==android.view.MotionEvent.ACTION_UP || event.getAction()==android.view.MotionEvent.ACTION_CANCEL){refreshed=false;}
            return super.onTouchEvent(event);
        }
    }

    private void buildShell(){
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(dp(18),dp(8),dp(18),dp(8));setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(dp(18),insets.getSystemWindowInsetTop()+dp(8),dp(18),insets.getSystemWindowInsetBottom()+dp(8));return insets;});
        topBar=new LinearLayout(this);topBar.setGravity(Gravity.CENTER_VERTICAL);topBar.setPadding(0,dp(8),0,dp(14));LinearLayout top=topBar;
        TextView back=txt("‹  GERİ",14,Color.rgb(205,160,255),true);
        back.setGravity(Gravity.CENTER);back.setPadding(dp(10),dp(10),dp(14),dp(10));
        back.setBackground(rounded(Color.rgb(35,20,62),Color.rgb(145,80,220)));
        back.setOnClickListener(v->navigateBack());
        top.addView(back,new LinearLayout.LayoutParams(-2,dp(42)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);
        LinearLayout.LayoutParams brandParams=new LinearLayout.LayoutParams(0,-2,1);
        brandParams.setMargins(dp(10),0,0,0);
        TextView logo=txt("IRIS",27,Color.rgb(177,116,255),true);logo.setLetterSpacing(0.10f);brand.addView(logo);
        brand.addView(txt("TRADING INTELLIGENCE  /  BINANCE SPOT",9,MUTED,true));
        top.addView(brand,brandParams);
        TextView live=txt("● CANLI",10,GREEN,true);live.setPadding(dp(10),dp(8),dp(10),dp(8));live.setBackground(rounded(Color.rgb(10,42,43),GREEN));top.addView(live);
        root.addView(top);
        status=txt("Binance Spot verileri bekleniyor…",10,MUTED,false);status.setPadding(dp(2),0,0,dp(14));root.addView(status);
        PullRefreshScrollView sc=new PullRefreshScrollView(this);sc.setFillViewport(true);sc.setClipToPadding(false);sc.setVerticalScrollBarEnabled(false);content=new LinearLayout(this);content.setOrientation(1);content.setPadding(0,0,0,dp(18));sc.addView(content);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        nav=null;render();
    }
    private void buildNavSelection(){ /* Tek ekranlı yeni akışta alt menü yok. */ }
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(CYAN);b.setAllCaps(false);b.setBackgroundColor(PANEL);return b;}
    private LinearLayout card(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(14,13,14,13);GradientDrawable d=new GradientDrawable();d.setColor(PANEL);d.setCornerRadius(18);l.setBackground(d);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,10);l.setLayoutParams(p);return l;}
    private void gap(){View v=new View(this);content.addView(v,new LinearLayout.LayoutParams(1,8));}
    private void heading(String s){TextView t=txt(s,15,WHITE,true);t.setPadding(2,10,0,10);content.addView(t);}
    private void line(LinearLayout parent,String left,String right,int color){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);TextView a=txt(left,12,MUTED,false),b=txt(right,13,color,true);r.addView(a,new LinearLayout.LayoutParams(0,-2,1));r.addView(b);parent.addView(r);}

    private void loadTickers(){
        if(busy)return;busy=true;
        worker.execute(()->{try{
            JSONArray a=new JSONArray(get("/api/v3/ticker/24hr"));ArrayList<JSONObject> list=new ArrayList<>();
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);String symbol=o.optString("symbol");if(symbol.endsWith("USDT")&&!isStablecoinPair(symbol))list.add(o);}
            list.sort((x,y)->Double.compare(y.optDouble("quoteVolume"),x.optDouble("quoteVolume")));
            ArrayList<JSONObject> top=new ArrayList<>(list.subList(0,Math.min(500,list.size())));
            HashSet<String> included=new HashSet<>();for(JSONObject item:top)included.add(item.optString("symbol"));
            for(PaperTradingEngine.Position position:paper.getPositions()){
                if(position.isClosed()||included.contains(position.symbol))continue;
                try{JSONObject quote=new JSONObject(get("/api/v3/ticker/price?symbol="+position.symbol));synchronized(sharedWallet){for(PaperTradingEngine.Position closed:paper.updatePrice(position.symbol,quote.optDouble("price")))syncSpotPaperTrade(closed);rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();}}
                catch(Exception ignored){/* Keep position open; retry on next refresh. */}
            }
            runOnUiThread(()->{tickers.clear();tickers.addAll(top);synchronized(sharedWallet){for(JSONObject item:top){try{for(PaperTradingEngine.Position closed:paper.updatePrice(item.optString("symbol"),item.optDouble("lastPrice")))syncSpotPaperTrade(closed);}catch(Exception ignored){}}rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();}busy=false;marketLastUpdatedAt=System.currentTimeMillis();status.setText("● CANLI  •  "+top.size()+" USDT paritesi  •  Son güncelleme "+clock(marketLastUpdatedAt)+"  •  30 sn yenileme");render();});
        }catch(Exception e){runOnUiThread(()->{busy=false;String age=marketLastUpdatedAt>0?" • Son başarılı veri: "+clock(marketLastUpdatedAt):"";status.setText("Spot veri yenileme hatası: "+e.getMessage()+age);});}});
    }
    /** Queue a closed Spot demo result for the authenticated IRIS learning service. */
    private void syncSpotPaperTrade(PaperTradingEngine.Position p){
        if(p==null||!p.isClosed()||paperTradeSync==null)return;
        try{
            double gross=(p.getMarkPrice()-p.entryPrice)*p.quantity;
            double fees=Math.max(0.0,gross-p.getRealizedPnl());
            JSONObject event=new JSONObject();
            String tradeId="spot-"+p.symbol+"-"+p.getClosedSequence();
            recordForwardDemo(tradeId,"SPOT","LONG",p.getRealizedPnl(),Math.max(0.0,(p.entryPrice+p.getMarkPrice())*p.quantity*p.feeRate));
            event.put("trade_id",tradeId);
            event.put("symbol",p.symbol);
            event.put("market","spot");
            event.put("side","long");
            event.put("timeframe",interval==null||interval.trim().isEmpty()?"1h":interval);
            event.put("strategy","IRIS_DEMO_"+(p.getExitReason()==null?"CLOSE":p.getExitReason()));
            event.put("entry_price",p.entryPrice);
            event.put("exit_price",p.getMarkPrice());
            event.put("quantity",p.quantity);
            event.put("fees",fees);
            event.put("notes","Kapanış: "+p.getExitReason()+"; yerel demo cüzdanı sonucu. Gerçek emir gönderilmedi.");
            paperTradeSync.enqueue(event);
            worker.execute(()->paperTradeSync.flush());
        }catch(Exception ex){
            android.util.Log.w("IRIS_PAPER_SYNC","Demo sonucu öğrenme kuyruğuna eklenemedi.",ex);
        }
    }

    /** Queue every closed Futures demo result with a stable id so retries cannot duplicate learning records. */
    private void syncFuturesPaperTrade(FuturesPaperTradingEngine.Position p){
        if(p==null||!p.isClosed()||paperTradeSync==null)return;
        try{
            double direction="LONG".equals(p.direction)?1.0:-1.0;
            double gross=(p.getMarkPrice()-p.entryPrice)*p.quantity*direction;
            JSONObject event=new JSONObject();
            String tradeId="futures-"+p.symbol+"-"+p.direction+"-"+p.getEntryTime();
            recordForwardDemo(tradeId,"FUTURES",p.direction,p.getRealizedPnl(),p.getFeesPaid()+p.getSlippageCost()+Math.abs(p.getFundingPaid()));
            event.put("trade_id",tradeId);
            event.put("symbol",p.symbol);
            event.put("market","futures");
            event.put("side","LONG".equals(p.direction)?"long":"short");
            event.put("timeframe","1h/15m/5m");
            event.put("strategy","IRIS_FUTURES_DEMO_"+p.getExitReason());
            event.put("entry_price",p.entryPrice);
            event.put("exit_price",p.getMarkPrice());
            event.put("quantity",p.quantity);
            event.put("fees",p.getFeesPaid());
            event.put("notes",String.format(Locale.US,
                    "Kapanış: %s; kaldıraç %.1fx; brüt P/L %.8f USDT; simülasyon kayması %.8f USDT; fonlama %.8f USDT. Yerel Futures demo sonucu; gerçek emir gönderilmedi.",
                    p.getExitReason(),p.leverage,gross,p.getSlippageCost(),p.getFundingPaid()));
            paperTradeSync.enqueue(event);
            worker.execute(()->paperTradeSync.flush());
        }catch(Exception ex){
            android.util.Log.w("IRIS_PAPER_SYNC","Futures demo sonucu öğrenme kuyruğuna eklenemedi.",ex);
        }
    }

    /** N stage: persist only closed local demo outcomes as forward evidence. */
    private void recordForwardDemo(String tradeId,String market,String direction,double netPnl,double costs){
        double equity=Math.max(0.01,1000.0+paper.getRealizedTotal()+futuresPaper.getRealizedTotal()+paper.getUnrealizedTotal()+futuresPaperUnrealized());
        String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());
        forwardDemoValidator.record(tradeId,day,market,direction,netPnl,costs,equity);
        if(prefs!=null)prefs.edit().putString("iris_forward_demo_state",forwardDemoValidator.exportState()).apply();
    }

    private boolean isStablecoinPair(String symbol){
        if(!symbol.endsWith("USDT"))return true;
        String base=symbol.substring(0,symbol.length()-4);
        return Arrays.asList("USDC","FDUSD","TUSD","USDP","BUSD","DAI","USDE","EUR","EURI","UST").contains(base);
    }
    private String get(String path)throws Exception{
        String lastError="Bağlantı kurulamadı";boolean restricted=false;
        for(String base:API_BASES){
            HttpURLConnection c=null;
            try{
                c=(HttpURLConnection)new URL(base+path).openConnection();
                c.setConnectTimeout(6500);c.setReadTimeout(9000);c.setRequestMethod("GET");
                c.setRequestProperty("User-Agent","IRIS-Trading/1.0");
                c.setRequestProperty("Accept","application/json");
                int code=c.getResponseCode();
                InputStream stream=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();
                StringBuilder body=new StringBuilder();
                if(stream!=null){BufferedReader reader=new BufferedReader(new InputStreamReader(stream,"UTF-8"));String line;while((line=reader.readLine())!=null)body.append(line);reader.close();}
                if(code>=200&&code<300)return body.toString();
                lastError="HTTP "+code+" ("+base.replace("https://","")+") "+body.toString();
                if(code==451||body.toString().toLowerCase(Locale.ROOT).contains("restricted location")||body.toString().toLowerCase(Locale.ROOT).contains("ip access"))restricted=true;
                if(code==418||code==429)Thread.sleep(350);
            }catch(Exception e){lastError=e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());}
            finally{if(c!=null)c.disconnect();}
        }
        if(restricted) {
            throw new Exception("Binance bu ağın IP/konum erişimini kısıtlıyor. Alternatif Spot veri adresleri de denendi. Başka bir ağda tekrar dene. Ayrıntı: "+lastError);
        }
        throw new Exception("Binance yedek adreslerinin hiçbiri yanıt vermedi. İnternet/DNS/VPN bağlantısını kontrol et. Ayrıntı: "+lastError);
    }
    private void render(){if(futuresPaper.getOpenCount()==0)handler.removeCallbacks(futuresPriceLoop);content.removeAllViews();if(topBar!=null)topBar.setVisibility(page.equals("PİYASA")?View.GONE:View.VISIBLE);if(status!=null)status.setVisibility(page.equals("PİYASA")?View.GONE:View.VISIBLE);switch(page){case "SONUÇLAR":resultsPage();break;case "TARAMA":scanPage();break;case "PORTFÖY":paperPage();break;case "FUTURES":quickTradePage();break;case "PERFORMANS":backtestPage();break;case "RİSK":riskPage();break;case "SİNYALLER":signalPage();break;case "HIZLI":quickTradePage();break;case "PİYASA":default:homePage();break;}}
    /** Original IRIS cosmic humanoid: starfield skin, angular silver markings and Bitcoin core. */
    private class IrisScanView extends View {
        private final android.graphics.Bitmap portrait=IrisAvatarArt.bitmap();
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF rect=new RectF();
        private boolean scanning=false;private final long started=SystemClock.uptimeMillis();
        IrisScanView(android.content.Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void setScanning(boolean v){scanning=v;invalidate();}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight(),t=(SystemClock.uptimeMillis()-started)/1000f,u=dp(1);
            p.setShader(new android.graphics.LinearGradient(0,0,w,h,Color.rgb(7,5,24),Color.rgb(22,9,52),android.graphics.Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,p);p.setShader(null);
            canvas.save();android.graphics.Path clip=new android.graphics.Path();rect.set(0,0,w,h);clip.addRoundRect(rect,dp(13),dp(13),android.graphics.Path.Direction.CW);canvas.clipPath(clip);
            if(portrait!=null){float side=Math.min(w,h);rect.set((w-side)/2,(h-side)/2,(w+side)/2,(h+side)/2);canvas.drawBitmap(portrait,null,rect,p);}
            canvas.restore();
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(u);p.setColor(Color.argb(135,160,86,255));rect.set(u,u,w-u,h-u);canvas.drawRoundRect(rect,dp(13),dp(13),p);
            p.setColor(Color.argb(scanning?220:95,198,116,255));p.setStrokeWidth(dp(2));rect.set(dp(4),dp(4),w-dp(4),h-dp(4));canvas.drawArc(rect,(t*32)%360,scanning?135:72,false,p);
            if(scanning){p.setColor(Color.argb(130,205,145,255));p.setStrokeWidth(dp(1));float y=(t*36)%(h+dp(12))-dp(6);canvas.drawLine(0,y,w,y,p);}
            postInvalidateDelayed(scanning?32:120);
        }
    }

    

    private void homePage(){
        int screenDp=getResources().getConfiguration().screenWidthDp;
        boolean wide=getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE && screenDp>=600;
        if(wide){
            LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setGravity(Gravity.TOP);
            LinearLayout side=dashboardSidebar();
            int sideWidth=dp(Math.max(124,Math.min(176,screenDp*0.21f)));
            int rightWidth=dp(Math.max(168,Math.min(224,screenDp*0.29f)));
            row.addView(side,new LinearLayout.LayoutParams(sideWidth,-2));
            LinearLayout center=dashboardCenter(true);
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1f);cp.setMargins(dp(8),0,dp(8),0);row.addView(center,cp);
            LinearLayout right=dashboardRight();
            row.addView(right,new LinearLayout.LayoutParams(rightWidth,-2));
            content.addView(row);
        }else{
            LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setPadding(dp(4),dp(4),dp(4),dp(10));
            TextView logo=txt("✿  IRIS",25,Color.rgb(190,125,255),true);brand.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
            TextView live=txt("● SİSTEM AKTİF",9,GREEN,true);brand.addView(live);content.addView(brand);
            HorizontalScrollView navScroll=new HorizontalScrollView(this);navScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout navRow=new LinearLayout(this);navRow.setOrientation(0);
            String[][] items={{"⌂ Ana Panel","PİYASA"},{"⌕ Tarama","SONUÇLAR"},{"▥ Grafik","TARAMA"},{"◉ Spot Demo","PORTFÖY"},{"◈ Futures","FUTURES"},{"▣ Portföy","PERFORMANS"},{"◷ Geçmiş","PERFORMANS"},{"⚙ Ayarlar","RİSK"},{"ⓘ Hakkında","SİNYALLER"}};
            for(String[] item:items){TextView chip=txt(item[0],10,item[1].equals("PİYASA")?WHITE:MUTED,true);chip.setPadding(dp(11),dp(10),dp(11),dp(10));chip.setBackground(rounded(item[1].equals("PİYASA")?Color.rgb(66,25,140):PANEL,item[1].equals("PİYASA")?Color.rgb(160,90,255):0));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(0,0,dp(6),0);navRow.addView(chip,p);chip.setOnClickListener(v->{page=item[1];render();});}
            navScroll.addView(navRow);content.addView(navScroll);
            content.addView(dashboardCenter(false));
            content.addView(dashboardRight());
        }
        content.addView(dashboardFooter());
    }

    private LinearLayout dashboardSidebar(){
        LinearLayout side=card();side.setPadding(dp(12),dp(14),dp(12),dp(12));
        TextView lotus=txt("✿",54,Color.rgb(174,83,255),true);lotus.setGravity(Gravity.CENTER);side.addView(lotus);
        TextView logo=txt("IRIS",30,WHITE,true);logo.setGravity(Gravity.CENTER);side.addView(logo);
        TextView sub=txt("Akıllı Trading Asistanı",10,MUTED,true);sub.setGravity(Gravity.CENTER);side.addView(sub);
        TextView slogan=txt("“Analiz Et • Keşfet • İşlem Yap”",9,MUTED,false);slogan.setGravity(Gravity.CENTER);slogan.setPadding(0,dp(12),0,dp(14));side.addView(slogan);
        String[][] items={{"⌂","Ana Panel","PİYASA"},{"⌕","Tarama Motoru","SONUÇLAR"},{"▥","Grafik Analiz","TARAMA"},{"◉","Demo Trader","PORTFÖY"},{"▣","Portföy","PORTFÖY"},{"◷","Geçmiş İşlemler","PERFORMANS"},{"⚙","Ayarlar","RİSK"},{"ⓘ","Hakkında","SİNYALLER"}};
        for(String[] item:items){
            LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(dp(7),dp(11),dp(5),dp(11));
            boolean active=page.equals(item[2]);r.setBackground(rounded(active?Color.rgb(58,20,128):Color.TRANSPARENT,active?Color.rgb(153,82,255):0));
            TextView icon=txt(item[0],18,active?Color.rgb(205,160,255):MUTED,true);r.addView(icon);
            TextView label=txt(item[1],10,active?WHITE:MUTED,true);label.setPadding(dp(8),0,0,0);r.addView(label,new LinearLayout.LayoutParams(0,-2,1));
            side.addView(r);r.setOnClickListener(v->{page=item[2];render();});
        }
        View spacer=new View(this);side.addView(spacer,new LinearLayout.LayoutParams(1,dp(12)));
        TextView version=txt("∞",35,Color.rgb(185,89,255),true);version.setGravity(Gravity.CENTER);side.addView(version);
        TextView footer=txt("IRIS v2.0.0\nBy IRIS Team\nDaha Akıllı Bir Yarın İçin...",9,MUTED,false);footer.setGravity(Gravity.CENTER);side.addView(footer);
        return side;
    }

    private LinearLayout dashboardCenter(boolean wide){
        LinearLayout center=new LinearLayout(this);center.setOrientation(1);
        LinearLayout hero=card();hero.setPadding(dp(12),dp(10),dp(12),dp(10));
        GradientDrawable heroBg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(25,12,60),Color.rgb(10,15,36),Color.rgb(7,12,24)});heroBg.setCornerRadius(dp(16));heroBg.setStroke(dp(1),Color.rgb(103,55,190));hero.setBackground(heroBg);
        LinearLayout heroRow=new LinearLayout(this);heroRow.setGravity(Gravity.CENTER_VERTICAL);
        IrisScanView avatar=new IrisScanView(this);LinearLayout.LayoutParams avp=new LinearLayout.LayoutParams(wide?dp(132):dp(148),wide?dp(142):dp(158));heroRow.addView(avatar,avp);
        LinearLayout identity=new LinearLayout(this);identity.setOrientation(1);identity.setPadding(dp(10),0,0,0);
        identity.addView(txt("IRIS",wide?30:34,WHITE,true));
        identity.addView(txt("Yapay Zekâ Destekli\nProfesyonel Trading Asistanı",wide?12:14,MUTED,true));
        TextView state=txt("● Sistem Aktif",10,GREEN,true);state.setPadding(0,dp(8),0,0);identity.addView(state);
        identity.addView(txt("Son tarama: "+(scanCandidates.isEmpty()?"Henüz yapılmadı":"Tamamlandı"),9,MUTED,false));
        heroRow.addView(identity,new LinearLayout.LayoutParams(0,-2,1));hero.addView(heroRow);heroRow.setOnClickListener(v->startActivity(new android.content.Intent(MainActivity.this,AgentActivity.class)));
        TextView greeting=txt("Merhaba! Piyasa verilerini analiz etmeye hazırım.",10,Color.rgb(205,180,255),false);greeting.setPadding(dp(4),dp(5),0,dp(6));hero.addView(greeting);
        Button scan=button("✦  YAPAY ZEKÂ ANALİZİNİ BAŞLAT");scan.setTextColor(WHITE);scan.setBackground(rounded(Color.rgb(91,31,180),Color.rgb(178,100,255)));hero.addView(scan);scan.setOnClickListener(v->{if(!scanBusy)scanOneHourMarket();});
        center.addView(hero);
        Button quick=button("⚡  HIZLI İŞLEM  •  FUTURES DEMO TARAMA");quick.setTextColor(WHITE);quick.setBackground(rounded(Color.rgb(42,28,92),Color.rgb(174,104,255)));center.addView(quick);quick.setOnClickListener(v->{page="HIZLI";render();});
        PaperPerformanceStats stats=PaperPerformanceStats.calculate(paper.getPositions(),1000.0);
        double equity=sharedEquity();
        String[][] metric={{"Toplam Bakiye",fmt.format(equity)+" USDT"},{"Net Kâr/Zarar",fmt.format(sharedWallet.getRealizedPnl())+" USDT"},{"Başarı Oranı",stats.closedTrades==0?"—":String.format(Locale.US,"%.1f%%",stats.winRatePercent)},{"Maks. Düşüş",stats.closedTrades==0?"—":String.format(Locale.US,"%.1f%%",stats.maxDrawdownPercent)}};
        if(wide){LinearLayout metrics=new LinearLayout(this);metrics.setOrientation(0);metrics.setPadding(0,dp(7),0,dp(7));for(int i=0;i<metric.length;i++){int color=i==0?CYAN:(i==1?(sharedWallet.getRealizedPnl()>=0?GREEN:RED):(i==2?Color.rgb(190,100,255):(stats.maxDrawdownPercent>5?RED:CYAN)));LinearLayout tile=statTile(metric[i][0],metric[i][1],color);LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)mp.setMargins(dp(5),0,0,0);metrics.addView(tile,mp);}center.addView(metrics);}
        else{for(int rowIndex=0;rowIndex<2;rowIndex++){LinearLayout metrics=new LinearLayout(this);metrics.setOrientation(0);metrics.setPadding(0,dp(4),0,dp(4));for(int col=0;col<2;col++){int i=rowIndex*2+col;int color=i==0?CYAN:(i==1?(sharedWallet.getRealizedPnl()>=0?GREEN:RED):(i==2?Color.rgb(190,100,255):(stats.maxDrawdownPercent>5?RED:CYAN)));LinearLayout tile=statTile(metric[i][0],metric[i][1],color);LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);if(col>0)mp.setMargins(dp(6),0,0,0);metrics.addView(tile,mp);}center.addView(metrics);}}
        LinearLayout scanPanel=card();
        LinearLayout scanHead=new LinearLayout(this);scanHead.setGravity(Gravity.CENTER_VERTICAL);scanHead.addView(txt("⌕  Akıllı Tarama Sonuçları",wide?13:15,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));scanHead.addView(txt("1s Zaman Dilimi",9,CYAN,true));scanPanel.addView(scanHead);
        scanPanel.addView(txt("En iyi 10 aday • 1 saatlik kapanmış mumlar • puanlar olasılık değildir",8,MUTED,false));
        if(scanCandidates.isEmpty())scanPanel.addView(txt("Henüz sonuç yok. Yapay zekâ analizini başlat.",10,MUTED,false));
        else for(int i=0;i<Math.min(5,scanCandidates.size());i++){ScanCandidate c=scanCandidates.get(i);LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,dp(7),0,dp(7));r.addView(txt(String.valueOf(i+1),10,MUTED,true));TextView symbol=txt(c.symbol.replace("USDT",""),11,WHITE,true);symbol.setPadding(dp(8),0,0,0);r.addView(symbol,new LinearLayout.LayoutParams(0,-2,1));r.addView(txt(String.valueOf(c.score)+" puan",9,CYAN,true));TextView verdict=txt(c.verdict,9,c.verdict.equals("AL")?GREEN:(c.verdict.equals("SAT")?RED:Color.rgb(90,170,255)),true);verdict.setPadding(dp(7),dp(4),dp(7),dp(4));verdict.setBackground(rounded(PANEL,0));r.addView(verdict);scanPanel.addView(r);View line=new View(this);line.setBackgroundColor(Color.rgb(37,43,70));scanPanel.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}
        Button all=button("TÜM FIRSATLARI GÖR  →");scanPanel.addView(all);all.setOnClickListener(v->{page="SONUÇLAR";render();});center.addView(scanPanel);
        LinearLayout demo=card();LinearLayout demoHead=new LinearLayout(this);demoHead.setGravity(Gravity.CENTER_VERTICAL);demoHead.addView(txt("✧  IRIS Demo Trader",13,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));TextView active=txt(autoDemoEnabled?"● AKTİF":"● DURDURULDU",9,autoDemoEnabled?GREEN:MUTED,true);demoHead.addView(active);demo.addView(demoHead);
        demo.addView(txt("Otonom işlem modu piyasayı tarar ve yalnızca sanal portföyde işlem yapar.",9,MUTED,false));
        LinearLayout statsRow=new LinearLayout(this);statsRow.setGravity(Gravity.CENTER_VERTICAL);
        String[][] demoStats={{"Toplam İşlem",String.valueOf(stats.closedTrades)},{"Kazanan",String.valueOf(stats.wins)},{"Kaybeden",String.valueOf(stats.losses)},{"Başarı Oranı",stats.closedTrades==0?"—":String.format(Locale.US,"%.1f%%",stats.winRatePercent)}};
        for(int i=0;i<demoStats.length;i++){LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(5),dp(8),dp(5),dp(8));tile.addView(txt(demoStats[i][0],8,MUTED,false));tile.addView(txt(demoStats[i][1],13,i==1?GREEN:(i==2?RED:WHITE),true));statsRow.addView(tile,new LinearLayout.LayoutParams(0,-2,1));}
        demo.addView(statsRow);
        Button toggle=button(autoSpotDemoEnabled?"Ⅱ  SPOT DEMO'YU DURDUR":"▶  SPOT DEMO'YU BAŞLAT");toggle.setTextColor(WHITE);toggle.setBackground(rounded(Color.rgb(83,26,174),Color.rgb(172,91,255)));demo.addView(toggle);toggle.setOnClickListener(v->toggleAutoSpotDemo());
        demo.addView(txt("Sanal bakiye 1.000 USDT • işlem başına %1 risk • günlük %3 zarar limiti • gerçek emir gönderimi kapalı.",8,MUTED,false));
        center.addView(demo);
        return center;
    }

    private LinearLayout dashboardRight(){
        LinearLayout right=new LinearLayout(this);right.setOrientation(1);
        PaperPerformanceStats stats=PaperPerformanceStats.calculate(paper.getPositions(),1000.0);
        LinearLayout performance=card();performance.addView(txt("▥  Portföy Performansı",13,WHITE,true));
        LinearLayout periods=new LinearLayout(this);periods.setGravity(Gravity.CENTER);for(String period:new String[]{"1G","1H","1A","1Y"}){TextView t=txt(period,9,period.equals("1H")?WHITE:MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(7),dp(8),dp(7));if(period.equals("1H"))t.setBackground(rounded(Color.rgb(68,24,140),Color.rgb(145,75,255)));periods.addView(t,new LinearLayout.LayoutParams(0,-2,1));}performance.addView(periods);
        IrisPerformanceView graph=new IrisPerformanceView(this);performance.addView(graph,new LinearLayout.LayoutParams(-1,dp(108)));
        performance.addView(txt(String.format(Locale.US,"%+.2f USDT",sharedWallet.getRealizedPnl()),19,sharedWallet.getRealizedPnl()>=0?GREEN:RED,true));
        performance.addView(txt("Gerçekleşen net demo P/L",8,MUTED,false));
        performance.addView(txt("Başarı: "+(stats.closedTrades==0?"—":String.format(Locale.US,"%.1f%%",stats.winRatePercent))+"  •  Kâr faktörü: "+(Double.isInfinite(stats.profitFactor)?"∞":String.format(Locale.US,"%.2f",stats.profitFactor)),8,MUTED,false));
        right.addView(performance);
        LinearLayout active=card();LinearLayout ah=new LinearLayout(this);ah.setGravity(Gravity.CENTER_VERTICAL);ah.addView(txt("●  Aktif İşlemler (Demo)",12,WHITE,true));active.addView(ah);
        int openCount=0;for(PaperTradingEngine.Position p:paper.getPositions())if(!p.isClosed()){openCount++;LinearLayout row=new LinearLayout(this);row.setOrientation(1);row.setPadding(0,dp(7),0,dp(7));row.addView(txt(p.symbol+"  •  LONG",10,GREEN,true));row.addView(txt("Giriş: "+fmt.format(p.entryPrice)+"  |  Güncel: "+fmt.format(p.getMarkPrice()),8,MUTED,false));row.addView(txt("K/Z: "+String.format(Locale.US,"%+.2f USDT",p.getUnrealizedPnl()),9,p.getUnrealizedPnl()>=0?GREEN:RED,true));active.addView(row);}
        if(openCount==0)active.addView(txt("Açık demo işlemi bulunmuyor.",9,MUTED,false));
        Button see=button("TÜMÜNÜ GÖR  ›");active.addView(see);see.setOnClickListener(v->{page="PORTFÖY";render();});right.addView(active);
        LinearLayout history=card();LinearLayout hh=new LinearLayout(this);hh.setGravity(Gravity.CENTER_VERTICAL);hh.addView(txt("▥  Son İşlem Geçmişi",12,WHITE,true));history.addView(hh);
        ArrayList<PaperTradingEngine.Position> closed=new ArrayList<>();for(PaperTradingEngine.Position p:paper.getPositions())if(p.isClosed())closed.add(p);Collections.sort(closed,(a,b)->Long.compare(b.getClosedSequence(),a.getClosedSequence()));
        if(closed.isEmpty())history.addView(txt("Henüz kapanmış demo işlem yok.",9,MUTED,false));
        else for(int i=0;i<Math.min(5,closed.size());i++){PaperTradingEngine.Position p=closed.get(i);history.addView(txt((p.getRealizedPnl()>=0?"↑ ":"↓ ")+p.symbol+"    "+String.format(Locale.US,"%+.2f USDT",p.getRealizedPnl()),9,p.getRealizedPnl()>=0?GREEN:RED,true));}
        Button allHistory=button("TÜM GEÇMİŞ  ›");history.addView(allHistory);allHistory.setOnClickListener(v->{page="PORTFÖY";render();});right.addView(history);
        return right;
    }

    private LinearLayout dashboardFooter(){
        LinearLayout footer=card();footer.setOrientation(0);footer.setGravity(Gravity.CENTER_VERTICAL);footer.setPadding(dp(10),dp(9),dp(10),dp(9));
        String[][] items={{"♢","Güvenli Risk\nYönetimi"},{"✧","Gelişmiş AI\nAnalizi"},{"ϟ","Otonom Demo\nTrader"},{"▥","Detaylı\nRaporlama"},{"➤","Sürekli\nÖğrenme"}};
        for(String[] item:items){LinearLayout unit=new LinearLayout(this);unit.setGravity(Gravity.CENTER_VERTICAL);TextView icon=txt(item[0],18,Color.rgb(180,100,255),true);unit.addView(icon);TextView label=txt(item[1],8,MUTED,true);label.setPadding(dp(4),0,dp(5),0);unit.addView(label);footer.addView(unit,new LinearLayout.LayoutParams(0,-2,1));}
        return footer;
    }

    private class IrisPerformanceView extends View{
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        IrisPerformanceView(android.content.Context c){super(c);}
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1));paint.setColor(Color.rgb(37,52,75));for(int i=1;i<4;i++)canvas.drawLine(0,h*i/4,w,h*i/4,paint);
            ArrayList<PaperTradingEngine.Position> done=new ArrayList<>();for(PaperTradingEngine.Position p:paper.getPositions())if(p.isClosed())done.add(p);Collections.sort(done,(a,b)->Long.compare(a.getClosedSequence(),b.getClosedSequence()));
            paint.setColor(Color.rgb(0,235,170));paint.setStrokeWidth(dp(2));paint.setStyle(Paint.Style.STROKE);android.graphics.Path path=new android.graphics.Path();double equity=0;int count=Math.max(2,done.size());for(int i=0;i<count;i++){if(i<done.size())equity+=done.get(i).getRealizedPnl();float x=done.size()<=1?w/2:(float)i*w/(done.size()-1);float y=(float)(h*.75-equity/Math.max(20,Math.abs(paper.getRealizedTotal())+30)*h*.55);y=Math.max(dp(5),Math.min(h-dp(5),y));if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}canvas.drawPath(path,paint);
        }
    }

    
    private class ScanCandidate{String symbol,verdict,pattern,reason;double price,change,quoteVolume,volumeRatio,rsi;int score;Analysis analysis;}
    private String compactVolume(double value){
        if(value>=1_000_000_000)return String.format(Locale.US,"%.2fB",value/1_000_000_000d);
        if(value>=1_000_000)return String.format(Locale.US,"%.2fM",value/1_000_000d);
        if(value>=1_000)return String.format(Locale.US,"%.1fK",value/1_000d);
        return fmt.format(value);
    }
    private LinearLayout candidateRow(ScanCandidate item,int rank){
        LinearLayout card=card();card.setOrientation(1);card.setPadding(dp(13),dp(12),dp(13),dp(12));
        GradientDrawable neon=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{Color.rgb(30,15,62),Color.rgb(16,19,39)});neon.setCornerRadius(dp(15));neon.setStroke(dp(1),Color.rgb(126,72,210));card.setBackground(neon);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView number=txt(String.format(Locale.US,"%02d",rank),13,Color.rgb(205,155,255),true);
        number.setGravity(Gravity.CENTER);number.setBackground(rounded(Color.rgb(67,31,115),Color.rgb(154,96,245)));number.setPadding(dp(9),dp(6),dp(9),dp(6));top.addView(number);
        TextView symbol=txt(item.symbol.replace("USDT","")+"/USDT",15,WHITE,true);symbol.setPadding(dp(10),0,0,0);top.addView(symbol,new LinearLayout.LayoutParams(0,-2,1));
        int signalColor="AL".equals(item.verdict)?GREEN:"SAT".equals(item.verdict)?RED:Color.rgb(190,145,255);
        TextView signal=txt(item.verdict+"  •  "+(item.score>=0?"+":"")+item.score+" puan",11,signalColor,true);
        signal.setPadding(dp(9),dp(6),dp(9),dp(6));signal.setBackground(rounded(Color.rgb(35,22,59),signalColor));top.addView(signal);card.addView(top);
        LinearLayout metrics=new LinearLayout(this);metrics.setPadding(0,dp(11),0,dp(2));
        String[][] values={{"SON FİYAT",fmt.format(item.price)+" USDT"},{"24S DEĞİŞİM",String.format(Locale.US,"%+.2f%%",item.change)},{"24S HACİM",compactVolume(item.quoteVolume)+" USDT"},{"HACİM SİNYALİ",String.format(Locale.US,"%.2fx",item.volumeRatio)}};
        for(int i=0;i<values.length;i++){
            LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);cell.addView(txt(values[i][0],8,MUTED,true));
            int valueColor=i==1?(item.change>=0?GREEN:RED):(i==3?Color.rgb(205,160,255):WHITE);
            cell.addView(txt(values[i][1],10,valueColor,true));
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)mp.setMargins(dp(5),0,0,0);metrics.addView(cell,mp);
        }
        card.addView(metrics);
        TextView pattern=txt(item.pattern==null?"Formasyon teyidi bekleniyor":item.pattern,9,Color.rgb(180,160,205),false);pattern.setPadding(0,dp(7),0,0);card.addView(pattern);
        card.setOnClickListener(v->{selected=item.symbol;interval="1h";previousPage="SONUÇLAR";page="TARAMA";showAnalysis(item.analysis);});return card;
    }
    private void resultsPage(){
        TextView back=txt("← ANA EKRAN",11,CYAN,true);back.setPadding(0,dp(4),0,dp(14));back.setOnClickListener(v->{page="PİYASA";render();});content.addView(back);
        heading("EN İYİ 10 COİN");content.addView(txt("Mor neon sıralama • fiyat • 24 saat değişim • hacim • IRIS sinyal puanı",10,MUTED,false));
        if(scanBusy)content.addView(txt("Tarama devam ediyor…",12,CYAN,true));
        if(scanCandidates.isEmpty()){content.addView(txt("Henüz tarama sonucu yok. Ana ekrandaki Yapay Zekâ düğmesine bas.",12,MUTED,false));return;}
        for(int i=0;i<Math.min(10,scanCandidates.size());i++)content.addView(candidateRow(scanCandidates.get(i),i+1));
    }
    private LinearLayout statTile(String label,String value,int color){
        LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(12),dp(11),dp(12),dp(11));tile.setBackground(rounded(PANEL,Color.rgb(31,47,68)));
        tile.addView(txt(label,9,MUTED,true));TextView v=txt(value,16,color,true);v.setPadding(0,dp(5),0,0);tile.addView(v);return tile;
    }
    private void marketPage(){
        JSONObject btc=find("BTCUSDT"),eth=find("ETHUSDT");
        double totalVolume=0;int up=0,down=0;
        for(JSONObject o:tickers){totalVolume+=o.optDouble("quoteVolume");double c=o.optDouble("priceChangePercent");if(c>0)up++;else if(c<0)down++;}
        LinearLayout hero=card();hero.setPadding(dp(16),dp(16),dp(16),dp(16));
        hero.setBackground(rounded(Color.rgb(35,19,67),Color.rgb(126,72,205)));
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles=new LinearLayout(this);titles.setOrientation(1);
        titles.addView(txt("IRIS  /  BINANCE SPOT",9,Color.rgb(202,164,255),true));
        titles.addView(txt("Piyasa kokpiti",21,WHITE,true));
        head.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
        TextView live=txt(busy?"● GÜNCELLENİYOR":"● CANLI VERİ",9,busy?Color.rgb(255,202,112):GREEN,true);
        live.setPadding(dp(9),dp(7),dp(9),dp(7));live.setBackground(rounded(Color.rgb(23,44,47),0));head.addView(live);hero.addView(head);
        TextView sub=txt("Spot piyasayı takip et, fırsatları keşfet.",11,Color.rgb(208,194,229),false);sub.setPadding(0,dp(5),0,dp(13));hero.addView(sub);
        LinearLayout metrics=new LinearLayout(this);metrics.setGravity(Gravity.CENTER_VERTICAL);
        metrics.addView(marketHeroMetric("YÜKSELEN",String.valueOf(up),GREEN),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams md=new LinearLayout.LayoutParams(0,-2,1);md.setMargins(dp(6),0,dp(6),0);
        metrics.addView(marketHeroMetric("DÜŞEN",String.valueOf(down),RED),md);
        metrics.addView(marketHeroMetric("İZLENEN",String.valueOf(watch.size()),Color.rgb(203,165,255)),new LinearLayout.LayoutParams(0,-2,1));
        hero.addView(metrics);content.addView(hero);
        LinearLayout majors=new LinearLayout(this);majors.setGravity(Gravity.CENTER_VERTICAL);
        majors.addView(majorCoinTile("₿","BITCOIN","BTC",btc),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,-2,1);ep.setMargins(dp(8),0,0,0);
        majors.addView(majorCoinTile("◆","ETHEREUM","ETH",eth),ep);content.addView(majors);
        LinearLayout volume=card();volume.setOrientation(0);volume.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout vtext=new LinearLayout(this);vtext.setOrientation(1);
        vtext.addView(txt("24 SAATLİK SPOT HACİM",9,MUTED,true));vtext.addView(txt(compactVolume(totalVolume)+" USDT",16,WHITE,true));
        volume.addView(vtext,new LinearLayout.LayoutParams(0,-2,1));volume.addView(txt(tickers.size()+" parite",10,CYAN,true));content.addView(volume);
        LinearLayout section=new LinearLayout(this);section.setGravity(Gravity.CENTER_VERTICAL);
        section.addView(txt("Spot pariteleri",17,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView sort=txt("24S HACİM ↓",9,Color.rgb(198,163,255),true);sort.setPadding(dp(9),dp(7),dp(9),dp(7));sort.setBackground(rounded(Color.rgb(40,25,67),0));section.addView(sort);content.addView(section);
        LinearLayout searchBox=new LinearLayout(this);searchBox.setGravity(Gravity.CENTER_VERTICAL);searchBox.setPadding(dp(12),dp(2),dp(12),dp(2));searchBox.setBackground(rounded(PANEL,Color.rgb(72,51,104)));
        searchBox.addView(txt("⌕",22,Color.rgb(194,145,255),true));
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Coin adı veya parite ara");search.setTextSize(13);search.setPadding(dp(9),dp(10),dp(4),dp(10));search.setBackgroundColor(Color.TRANSPARENT);
        searchBox.addView(search,new LinearLayout.LayoutParams(0,-2,1));
        TextView clear=txt("×",20,MUTED,true);clear.setPadding(dp(8),dp(4),dp(4),dp(4));clear.setOnClickListener(v->search.setText(""));searchBox.addView(clear);content.addView(searchBox);
        LinearLayout filters=new LinearLayout(this);filters.setOrientation(0);filters.setPadding(0,dp(9),0,dp(9));
        String[] modes={"TÜMÜ","YÜKSELEN","DÜŞEN","İZLENEN"};LinearLayout list=new LinearLayout(this);list.setOrientation(1);
        TextView count=txt("",10,MUTED,false);count.setPadding(dp(2),dp(2),0,dp(7));
        Runnable draw=()->{
            list.removeAllViews();String q=search.getText().toString().toUpperCase(Locale.ROOT);int n=0;
            for(JSONObject o:tickers){String sym=o.optString("symbol");double c=o.optDouble("priceChangePercent");
                if(!sym.contains(q))continue;if("YÜKSELEN".equals(marketFilter)&&c<=0)continue;if("DÜŞEN".equals(marketFilter)&&c>=0)continue;if("İZLENEN".equals(marketFilter)&&!watch.contains(sym))continue;
                list.addView(tickerRow(o));if(++n>=100)break;
            }
            count.setText(n+" parite listeleniyor  •  24 saatlik hacme göre");
            if(n==0){LinearLayout empty=card();empty.setGravity(Gravity.CENTER);empty.addView(txt("⌕",28,Color.rgb(169,124,230),true));empty.addView(txt("Eşleşen parite bulunamadı",13,WHITE,true));empty.addView(txt("Arama veya filtre seçimini değiştirebilirsin.",10,MUTED,false));list.addView(empty);}
        };
        for(String mode:modes){boolean active=mode.equals(marketFilter);TextView chip=txt(mode,9,active?WHITE:MUTED,true);chip.setGravity(Gravity.CENTER);chip.setPadding(dp(9),dp(9),dp(9),dp(9));chip.setBackground(rounded(active?Color.rgb(79,39,132):PANEL,active?Color.rgb(166,105,255):0));
            chip.setOnClickListener(v->{marketFilter=mode;for(int i=0;i<filters.getChildCount();i++){TextView c=(TextView)filters.getChildAt(i);boolean chosen=c.getText().toString().equals(marketFilter);c.setTextColor(chosen?WHITE:MUTED);c.setBackground(rounded(chosen?Color.rgb(79,39,132):PANEL,chosen?Color.rgb(166,105,255):0));}draw.run();});
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(36),1);if(!"TÜMÜ".equals(mode))cp.setMargins(dp(5),0,0,0);filters.addView(chip,cp);
        }
        content.addView(filters);content.addView(count);content.addView(list);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){draw.run();}public void afterTextChanged(Editable e){}});
        draw.run();Button ref=button(busy?"VERİLER GÜNCELLENİYOR…":"↻  SPOT PİYASASINI YENİLE");ref.setTextColor(WHITE);ref.setBackground(rounded(Color.rgb(79,39,132),Color.rgb(166,105,255)));ref.setEnabled(!busy);ref.setOnClickListener(v->loadTickers());content.addView(ref);
    }
    private LinearLayout marketHeroMetric(String label,String value,int color){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(9),dp(9),dp(5),dp(9));box.setBackground(rounded(Color.rgb(48,29,78),0));
        box.addView(txt(label,8,Color.rgb(194,177,215),true));box.addView(txt(value,17,color,true));return box;
    }
    private LinearLayout majorCoinTile(String icon,String name,String symbol,JSONObject quote){
        LinearLayout tile=card();LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge=txt(icon,17,Color.rgb(213,180,255),true);badge.setGravity(Gravity.CENTER);badge.setBackground(rounded(Color.rgb(54,34,83),0));badge.setPadding(dp(8),dp(5),dp(8),dp(5));top.addView(badge);
        TextView label=txt(name,8,MUTED,true);label.setPadding(dp(7),0,0,0);top.addView(label);tile.addView(top);
        tile.addView(txt(quote==null?"—":fmt.format(quote.optDouble("lastPrice"))+" USDT",14,WHITE,true));
        if(quote!=null){double c=quote.optDouble("priceChangePercent");TextView delta=txt(String.format(Locale.US,"%+.2f%%",c),10,c>=0?GREEN:RED,true);delta.setPadding(0,dp(4),0,0);tile.addView(delta);}
        else tile.addView(txt("Veri bekleniyor",9,MUTED,false));
        tile.setOnClickListener(v->{selected=symbol+"USDT";previousPage="PİYASA";page="TARAMA";render();});return tile;
    }
    private LinearLayout tickerRow(JSONObject o){
        LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(1);wrap.setPadding(dp(11),dp(10),dp(9),dp(10));wrap.setBackground(rounded(PANEL,Color.rgb(39,43,67)));
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,-2);wp.setMargins(0,0,0,dp(6));wrap.setLayoutParams(wp);
        String sym=o.optString("symbol"),base=sym.replace("USDT","");double ch=o.optDouble("priceChangePercent");
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView coin=txt(base.length()>0?base.substring(0,Math.min(2,base.length())).toUpperCase(Locale.ROOT):"•",11,Color.rgb(211,179,255),true);coin.setGravity(Gravity.CENTER);coin.setBackground(rounded(Color.rgb(54,34,83),0));coin.setLayoutParams(new LinearLayout.LayoutParams(dp(36),dp(36)));row.addView(coin);
        LinearLayout identity=new LinearLayout(this);identity.setOrientation(1);identity.setPadding(dp(9),0,0,0);identity.addView(txt(base,13,WHITE,true));identity.addView(txt("USDT  •  SPOT",8,MUTED,false));row.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout quote=new LinearLayout(this);quote.setOrientation(1);quote.setGravity(Gravity.RIGHT);quote.addView(txt(fmt.format(o.optDouble("lastPrice")),12,WHITE,true));quote.addView(txt("Hacim "+compactVolume(o.optDouble("quoteVolume")),8,MUTED,false));row.addView(quote);
        TextView delta=txt(String.format(Locale.US,"%+.2f%%",ch),10,ch>=0?GREEN:RED,true);delta.setGravity(Gravity.CENTER);delta.setPadding(dp(8),dp(7),dp(8),dp(7));delta.setBackground(rounded(ch>=0?Color.rgb(10,54,43):Color.rgb(62,29,43),0));
        LinearLayout.LayoutParams dpv=new LinearLayout.LayoutParams(-2,-2);dpv.setMargins(dp(9),0,0,0);row.addView(delta,dpv);
        TextView star=txt(watch.contains(sym)?"★":"☆",19,watch.contains(sym)?Color.rgb(255,204,104):MUTED,true);star.setGravity(Gravity.CENTER);star.setPadding(dp(8),0,dp(2),0);
        star.setOnClickListener(v->{if(!watch.add(sym))watch.remove(sym);prefs.edit().putString("watchlist",String.join(",",watch)).apply();if("İZLENEN".equals(marketFilter)&&!watch.contains(sym))wrap.setVisibility(View.GONE);star.setText(watch.contains(sym)?"★":"☆");star.setTextColor(watch.contains(sym)?Color.rgb(255,204,104):MUTED);});
        row.addView(star);wrap.addView(row);wrap.setOnClickListener(v->{selected=sym;previousPage="PİYASA";page="TARAMA";render();buildNavSelection();});return wrap;
    }
    private JSONObject find(String s){for(JSONObject o:tickers)if(s.equals(o.optString("symbol")))return o;return null;}
    private void scanPage(){
        stopLiveChart();
        final String requestedSymbol=selected==null?"":selected.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]","");
        TextView back=txt("← "+("SONUÇLAR".equals(previousPage)?"EN İYİ 10 COİNE DÖN":"PİYASAYA DÖN"),11,Color.rgb(194,145,255),true);back.setPadding(0,dp(4),0,dp(12));back.setOnClickListener(v->{page=previousPage;render();});content.addView(back);
        TextView wait=txt(requestedSymbol+" / 1 SAATLİK GRAFİK YÜKLENİYOR…",11,MUTED,false);content.addView(wait);
        if(!requestedSymbol.matches("[A-Z0-9]{2,15}")||!requestedSymbol.endsWith("USDT")){
            wait.setText("Geçersiz Spot paritesi: "+requestedSymbol+". Örnek: BTCUSDT.");
            return;
        }
        worker.execute(()->{try{
            JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+requestedSymbol+"&interval=1h&limit=200"));
            Analysis a=analyze(requestedSymbol,k);
            runOnUiThread(()->{if(page.equals("TARAMA")&&requestedSymbol.equals(selected))showAnalysis(a);});
        }catch(Exception e){
            String detail=String.valueOf(e.getMessage());
            String message=detail.contains("-1121")||detail.toLowerCase(Locale.ROOT).contains("invalid symbol")
                    ?"Binance bu pariteyi tanımıyor: "+requestedSymbol+". Spot piyasasında listelendiğini kontrol et."
                    :"Analiz alınamadı ("+requestedSymbol+"): "+detail;
            runOnUiThread(()->wait.setText(message));
        }});
    }
    // Scans the highest-volume USDT spot pairs on CLOSED 1h candles. Runs every five minutes while app is open.
    private void scanOneHourMarket(){
        if(scanBusy)return;
        scanBusy=true;scanCandidates.clear();scanResults.clear();page="PİYASA";render();
        if(tickers.isEmpty()){
            worker.execute(()->{try{JSONArray a=new JSONArray(get("/api/v3/ticker/24hr"));ArrayList<JSONObject> list=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);String s=o.optString("symbol");if(s.endsWith("USDT")&&!isStablecoinPair(s))list.add(o);}list.sort((x,y)->Double.compare(y.optDouble("quoteVolume"),x.optDouble("quoteVolume")));runOnUiThread(()->{tickers.clear();tickers.addAll(list);scanBusy=false;scanOneHourMarket();});}catch(Exception e){runOnUiThread(()->{scanBusy=false;status.setText("Binance verisi alınamadı: "+e.getMessage());render();});}});
            return;
        }
        ArrayList<JSONObject> candidates=new ArrayList<>(tickers.subList(0,Math.min(60,tickers.size())));
        worker.execute(()->{
            ArrayList<ScanCandidate> found=new ArrayList<>();
            int analyzed=0, skipped=0, insufficient=0;
            for(JSONObject ticker:candidates){
                String symbol=ticker.optString("symbol");
                try{
                    JSONArray candles=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval=1h&limit=120"));
                    if(closedKlineCount(candles)<60){insufficient++;continue;}
                    Analysis a=analyze(symbol,candles);ScanCandidate item=new ScanCandidate();item.symbol=symbol;item.verdict=a.verdict;item.price=a.price;item.change=ticker.optDouble("priceChangePercent");item.quoteVolume=ticker.optDouble("quoteVolume");item.volumeRatio=a.volRatio;item.rsi=a.rsi;item.score=a.score;item.pattern=a.pattern;item.reason=a.reason;item.analysis=a;found.add(item);analyzed++;
                }catch(Exception error){skipped++;}
                try{Thread.sleep(120);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
            }
            Collections.sort(found,(x,y)->{int c=Integer.compare(y.score,x.score);if(c!=0)return c;c=Double.compare(y.volumeRatio,x.volumeRatio);if(c!=0)return c;return x.symbol.compareTo(y.symbol);});
            ArrayList<ScanCandidate> top=new ArrayList<>(found.subList(0,Math.min(10,found.size())));
            final int analyzedCount=analyzed, skippedCount=skipped, insufficientCount=insufficient;
            runOnUiThread(()->{scanCandidates.clear();scanCandidates.addAll(top);scanResults.clear();for(ScanCandidate x:top)scanResults.add(x.symbol+" • "+x.verdict+" • puan "+x.score);scanBusy=false;if(autoSpotDemoEnabled)executeAutoDemo(top);page="SONUÇLAR";status.setText("IRIS taraması • "+analyzedCount+" başarılı • "+insufficientCount+" yetersiz mum • "+skippedCount+" veri hatası • en iyi "+top.size()+" sıralandı"+(autoSpotDemoEnabled?" • Spot demo: "+autoDemoStatus:""));render();});
        });
    }


    private void quickTradePage(){
        heading("FUTURES DEMO PORTFÖYÜ");
        content.addView(txt("USDT-M vadeli işlemler • Spot ile aynı ortak demo kasa; Futures analizleri, pozisyonları ve geçmişi ayrı tutulur. Gerçek emir gönderilmez.",10,MUTED,false));
        LinearLayout autoF=card();line(autoF,"Futures otomatik analiz",autoFuturesDemoEnabled?"AÇIK":"KAPALI",autoFuturesDemoEnabled?GREEN:CYAN);autoF.addView(txt(autoFuturesStatus,10,MUTED,false));Button autoFButton=button(autoFuturesDemoEnabled?"FUTURES OTOMATİK ANALİZİNİ DURDUR":"FUTURES OTOMATİK ANALİZİNİ BAŞLAT");autoF.addView(autoFButton);autoFButton.setOnClickListener(v->toggleAutoFuturesDemo());content.addView(autoF);
        Button backSpot=button("SPOT DEMO PORTFÖYÜNE GEÇ");backSpot.setOnClickListener(v->{page="PORTFÖY";render();});content.addView(backSpot);
        LinearLayout controls=card();
        LinearLayout modes=new LinearLayout(this);modes.setOrientation(0);
        for(String tf:new String[]{"1m","5m","15m"}){
            TextView chip=txt(tf,12,quickInterval.equals(tf)?WHITE:MUTED,true);chip.setGravity(Gravity.CENTER);chip.setPadding(dp(18),dp(10),dp(18),dp(10));
            chip.setBackground(rounded(quickInterval.equals(tf)?Color.rgb(72,30,130):BG,quickInterval.equals(tf)?Color.rgb(170,100,255):0));
            LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,-2,1);mp.setMargins(0,0,dp(5),0);modes.addView(chip,mp);
            chip.setOnClickListener(v->{quickInterval=tf;page="HIZLI";render();});
        }
        controls.addView(modes);
        controls.addView(txt("İşlem başı risk en fazla %0,2 • toplam açık risk %3 • günlük zarar kesici %3 • kaliteye göre 2x / 5x / 10x; 10x yalnızca en güçlü teyitte.",10,MUTED,false));
        Button scan=button(quickBusy?"TARAMA DEVAM EDİYOR…":"⚡ "+quickInterval+" HIZLI TARAMAYI BAŞLAT");
        controls.addView(scan);scan.setEnabled(!quickBusy);scan.setOnClickListener(v->scanFuturesMarket());content.addView(controls);
        if(quickBusy)content.addView(txt("Vadeli pariteler analiz ediliyor…",12,CYAN,true));
        if(quickSignals.isEmpty())content.addView(txt("Henüz hızlı işlem sinyali yok. Tarama başlatarak LONG ve SHORT adaylarını bul.",12,MUTED,false));
        else heading("EN GÜÇLÜ 10 FIRSAT");
        for(FuturesSignalEngine.Result r:quickSignals){
            LinearLayout c=card();
            int color=r.direction.equals("LONG")?GREEN:RED;
            line(c,r.symbol+"  •  "+r.direction,Math.abs(r.score)+"/7 puan",color);
            line(c,"Giriş",fmt.format(r.entry)+" USDT",WHITE);
            line(c,"Stop / hedef",fmt.format(r.stop)+" / "+fmt.format(r.target)+" USDT",WHITE);
            line(c,"Risk / ödül","1 : "+String.format(Locale.US,"%.2f",r.rewardRisk),CYAN);
            line(c,"Kaldıraç önerisi",fmt.format(FuturesLeveragePolicy.forSignal(r))+"x (demo)",Color.rgb(190,130,255));
            line(c,"RSI / hacim oranı",String.format(Locale.US,"%.1f / %.2fx",r.rsi,r.volumeRatio),MUTED);
            c.addView(txt(r.reason,10,MUTED,false));
            content.addView(c);
        }
        LinearLayout researchCard=card();
        heading("IRIS OTOMATİK PİYASA ARAŞTIRMASI");
        researchCard.addView(txt("Uygulama açıldığında ve 6 saatte bir en likit Futures paritelerini tarar; ilk 3 adayı aynı 90 günlük veri setinden 30/60/90 gün karşılaştırır. Emir açmaz.",10,MUTED,false));
        researchCard.addView(txt(automaticResearchBusy?"● 30/60/90 günlük analiz sürüyor…":automaticResearchStatus,11,Color.rgb(205,180,255),false));
        researchCard.addView(txt(futuresResearchJournal==null?"Araştırma hafızası hazırlanıyor…":futuresResearchJournal.getSummary(),10,MUTED,false));
        researchCard.addView(txt(futuresResearchJournal==null?"Yönsel öğrenme notları hazırlanıyor…":futuresResearchJournal.getDirectionalInsights(),10,Color.rgb(190,170,255),false));
        content.addView(researchCard);
        LinearLayout backtestCard=card();
        heading("TARİHSEL VERİ BACKTESTİ");
        backtestCard.addView(txt("Binance USDT-M geçmiş mumları ve gerçek fonlama kayıtlarıyla seçilen dönemi çevrimdışı simüle eder. Yalnızca ilk sıralı aday kullanılır; gerçek emir gönderilmez.",10,MUTED,false));
        LinearLayout periodModes=new LinearLayout(this);periodModes.setOrientation(0);
        for(int days:new int[]{30,60,90}){
            Button period=button(days+" GÜN");
            period.setEnabled(!historicalBacktestBusy&&historicalBacktestDays!=days);
            LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,-2,1);pp.setMargins(0,0,dp(5),0);
            periodModes.addView(period,pp);
            period.setOnClickListener(v->{historicalBacktestDays=days;render();});
        }
        backtestCard.addView(periodModes);
        backtestCard.addView(txt(historicalBacktestStatus,11,Color.rgb(205,180,255),false));
        Button backtestButton=button(historicalBacktestBusy?"GERÇEK VERİLER İNDİRİLİYOR…":"SEÇİLİ İLK ADAYI "+historicalBacktestDays+" GÜN GERİYE DÖNÜK TEST ET");
        backtestButton.setEnabled(!historicalBacktestBusy&&!quickSignals.isEmpty());
        backtestCard.addView(backtestButton);
        backtestButton.setOnClickListener(v->runHistoricalFuturesBacktest());
        content.addView(backtestCard);
        LinearLayout labCard=card();
        heading("G • IRIS STRATEJİ LABORATUVARI");
        labCard.addView(txt("Aynı Binance 90 günlük veri setinde düşük risk, referans, yüksek risk ve maliyet stresi senaryolarını 30/60/90 gün için karşılaştırır. Sonuçlar yalnızca araştırmadır; mevcut stratejiyi veya demo ayarlarını değiştirmez.",10,MUTED,false));
        EditText labSymbol=new EditText(this);
        labSymbol.setSingleLine(true);labSymbol.setText(strategyLabSymbol);labSymbol.setTextColor(WHITE);
        labSymbol.setHintTextColor(MUTED);labSymbol.setHint("Örnek: BTCUSDT");labSymbol.setTextSize(13);
        labSymbol.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        labSymbol.setPadding(dp(10),dp(8),dp(10),dp(8));labSymbol.setBackground(rounded(BG,Color.rgb(90,62,130)));
        labCard.addView(labSymbol);
        labCard.addView(txt(strategyLabBusy?"● Dört senaryo için tarihsel testler çalışıyor…":strategyLabStatus,10,Color.rgb(205,180,255),false));
        Button labRun=button(strategyLabBusy?"LABORATUVAR ÇALIŞIYOR…":"90 GÜNLÜK VERİYLE 4 SENARYOYU KARŞILAŞTIR");
        labRun.setEnabled(!strategyLabBusy);labCard.addView(labRun);
        labRun.setOnClickListener(v->{
            String requested=labSymbol.getText().toString().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]","");
            if(!requested.endsWith("USDT"))requested=requested+"USDT";
            if(!requested.matches("[A-Z0-9]{2,20}USDT")){
                strategyLabStatus="Geçersiz sembol. Örnek: BTCUSDT.";render();return;
            }
            strategyLabSymbol=requested;runIrisStrategyLab(requested);
        });
        content.addView(labCard);
        LinearLayout walkCard=card();
        heading("H • İLERİ TEST / WALK-FORWARD");
        walkCard.addView(txt("90 günlük Binance geçmişini kronolojik dört parçaya böler. İlk 30 gün yalnızca indikatör ısınmasıdır; sonraki dört 15 günlük bölüm ayrı ayrı test edilir. Geçmiş mumlar test sinyali üretmez, her bölüm kendi 1000 USDT başlangıç bakiyesiyle ölçülür.",10,MUTED,false));
        walkCard.addView(txt(walkForwardBusy?"● Dört ileri test penceresi çalışıyor…":walkForwardStatus,10,Color.rgb(205,180,255),false));
        Button walkRun=button(walkForwardBusy?"İLERİ TEST ÇALIŞIYOR…":"90 GÜNLÜK VERİDE WALK-FORWARD TESTİNİ ÇALIŞTIR");
        walkRun.setEnabled(!walkForwardBusy);walkCard.addView(walkRun);
        walkRun.setOnClickListener(v->runIrisWalkForward(strategyLabSymbol));
        content.addView(walkCard);
        LinearLayout regimeCard=card();
        heading("J • PİYASA REJİMİ DAYANIKLILIK TESTİ");
        regimeCard.addView(txt("Aynı 90 günlük Binance verisini 7 günlük bölümlere ayırır; yükselen, düşen, yatay ve yüksek volatilite koşullarını sınıflandırır. Her bölümde temel maliyet ile ağır komisyon/kayma senaryosunu karşılaştırır. Yalnızca araştırma; strateji veya demo ayarı değiştirmez.",10,MUTED,false));
        regimeCard.addView(txt(regimeRobustnessBusy?"● Piyasa rejimleri ve maliyet stresi test ediliyor…":regimeRobustnessStatus,10,Color.rgb(205,180,255),false));
        Button regimeRun=button(regimeRobustnessBusy?"DAYANIKLILIK TESTİ ÇALIŞIYOR…":"90 GÜNLÜK REJİM DAYANIKLILIK TESTİNİ ÇALIŞTIR");
        regimeRun.setEnabled(!regimeRobustnessBusy);regimeCard.addView(regimeRun);
        regimeRun.setOnClickListener(v->runIrisRegimeRobustness(strategyLabSymbol));
        content.addView(regimeCard);
        LinearLayout selectCard=card();
        heading("K • KANITA GÖRE AKILLI PROFİL SEÇİMİ");
        selectCard.addView(txt("Son 7 günlük piyasa rejimini belirler; önceki rejim dönemlerinin maliyet stresini ve aynı 90 günlük verideki dört kronolojik walk-forward profilini birlikte değerlendirir. Eşikler sağlanmazsa seçim yapmaz. Öneri ayarları otomatik değiştirmez; yalnızca demo/araştırma içindir.",10,MUTED,false));
        selectCard.addView(txt(evidenceSelectionBusy?"● Rejim ve ileri test kanıtları karşılaştırılıyor…":evidenceSelectionStatus,10,Color.rgb(205,180,255),false));
        Button selectRun=button(evidenceSelectionBusy?"KANIT DEĞERLENDİRMESİ ÇALIŞIYOR…":"KANITA GÖRE PROFİL ÖNER");
        selectRun.setEnabled(!evidenceSelectionBusy);selectCard.addView(selectRun);
        selectRun.setOnClickListener(v->runIrisEvidenceSelection(strategyLabSymbol));
        content.addView(selectCard);
        if(!quickSignals.isEmpty()){
            Button open=button("EN GÜÇLÜ 5 ADAYI DEMO İŞLEME AL");
            open.setOnClickListener(v->openTopFuturesDemo());content.addView(open);
        }
        heading("ÇOKLU FUTURES DEMO PORTFÖYÜ");
        line(content,"Ortak Spot + Futures özkaynak",fmt.format(futuresEquity())+" USDT",WHITE);
        line(content,"Ortak kullanılabilir bakiye",fmt.format(sharedWallet.getAvailableBalance())+" USDT",CYAN);
        line(content,"Spot için ayrılan sermaye",fmt.format(sharedWallet.getReservedSpot())+" USDT",MUTED);
        line(content,"Futures için ayrılan teminat",fmt.format(sharedWallet.getReservedFutures())+" USDT",MUTED);
        line(content,"Günlük demo P/L",fmt.format(futuresDailyPnl())+" USDT",futuresDailyPnl()>=0?GREEN:RED);
        line(content,"Açık pozisyon",futuresPaper.getOpenCount()+"/5",CYAN);
        line(content,"Açık stop riski",fmt.format(futuresPaper.getOpenRisk())+" USDT",MUTED);
        line(content,"Kullanılan demo teminat",fmt.format(futuresPaper.getUsedMargin())+" USDT",MUTED);
        line(content,"Net fonlama (simülasyon)",fmt.format(futuresPaper.getOpenFundingPaid())+" USDT",MUTED);
        Button refresh=button("AÇIK FUTURES POZİSYONLARINI GÜNCELLE");
        refresh.setOnClickListener(v->refreshFuturesDemoPrices());content.addView(refresh);
        for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions()){
            LinearLayout pc=card();int col="LONG".equals(p.direction)?GREEN:RED;
            line(pc,p.symbol+" • "+p.direction,p.isClosed()?"KAPALI":"AÇIK",col);
            line(pc,"Giriş / mark fiyat",fmt.format(p.entryPrice)+" / "+fmt.format(p.getMarkPrice()),WHITE);
            line(pc,"Miktar / kaldıraç",fmt.format(p.quantity)+" • "+fmt.format(p.leverage)+"x",MUTED);
            line(pc,"Stop / hedef",fmt.format(p.stopPrice)+" / "+fmt.format(p.targetPrice),WHITE);
            line(pc,"Tahmini likidasyon",fmt.format(p.getLiquidationPrice())+" USDT",RED);
            line(pc,"Fonlama (simülasyon)",fmt.format(p.getFundingPaid())+" USDT",MUTED);
            if(p.isClosed())line(pc,p.getExitReason()+" net P/L",fmt.format(p.getRealizedPnl())+" USDT",p.getRealizedPnl()>=0?GREEN:RED);
            else{
                line(pc,"Tahmini net P/L",fmt.format(p.getUnrealizedPnl())+" USDT",p.getUnrealizedPnl()>=0?GREEN:RED);
                Button close=button("DEMO POZİSYONU KAPAT");
                close.setOnClickListener(v->{synchronized(sharedWallet){try{futuresPaper.close(p,p.getMarkPrice());syncFuturesPaperTrade(p);saveFuturesPaper();render();}catch(Exception ex){status.setText("Pozisyon kapatılamadı: "+ex.getMessage());}}});
                pc.addView(close);
            }
            content.addView(pc);
        }
        LinearLayout futuresLearning=card();
        futuresLearning.addView(txt("✧  FUTURES DEMO ÖĞRENME ANALİZİ",12,WHITE,true));
        futuresLearning.addView(txt(demoLearningSummary(),10,MUTED,false));
        content.addView(futuresLearning);
        content.addView(txt("DEMO ONLY • Basitleştirilmiş %0,5 bakım teminatı ve 8 saatte bir örnek %0,01 fonlama oranı kullanılır; gerçek Binance fonlama/likidasyon hesabı değildir. Gerçek emir gönderilmez.",10,MUTED,false));
        handler.removeCallbacks(futuresPriceLoop);if(futuresPaper.getOpenCount()>0)handler.postDelayed(futuresPriceLoop,15000);
    }


    /**
     * Autonomous research cycle: scan liquid USDT-M markets, then compare the top
     * three candidates over trailing 30/60/90-day windows from one 90-day snapshot.
     * This is research only: it never opens a paper or exchange position.
     */
    private void runAutomaticFuturesResearch(){
        if(automaticResearchBusy)return;
        automaticResearchBusy=true;
        automaticResearchStatus="Likiditesi yüksek Futures pariteleri taranıyor…";
        if(page.equals("FUTURES")||page.equals("HIZLI"))runOnUiThread(()->{if(page.equals("FUTURES")||page.equals("HIZLI"))render();});
        worker.execute(()->{
            StringBuilder report=new StringBuilder("IRIS OTOMATİK ARAŞTIRMA • ");
            int checked=0, errors=0, tested=0;
            try{
                JSONArray market=new JSONArray(getFutures("/fapi/v1/ticker/24hr"));
                ArrayList<JSONObject> liquid=new ArrayList<>();
                for(int i=0;i<market.length();i++){
                    JSONObject item=market.getJSONObject(i);
                    String symbol=item.optString("symbol","");
                    if(symbol.endsWith("USDT")&&"TRADING".equals(item.optString("status","TRADING"))
                            &&!isStablecoinPair(symbol)&&item.optDouble("quoteVolume")>=5000000){
                        liquid.add(item);
                    }
                }
                liquid.sort((a,b)->Double.compare(b.optDouble("quoteVolume"),a.optDouble("quoteVolume")));
                ArrayList<FuturesSignalEngine.Result> candidates=new ArrayList<>();
                for(int i=0;i<Math.min(12,liquid.size());i++){
                    String symbol=liquid.get(i).optString("symbol");
                    try{
                        double[][] h1=closedFuturesCandles(symbol,"1h");
                        double[][] m15=closedFuturesCandles(symbol,"15m");
                        double[][] m5=closedFuturesCandles(symbol,"5m");
                        if(h1==null||m15==null||m5==null)continue;
                        FuturesSignalEngine.Result signal=FuturesSignalEngine.analyzeMultiTimeframe(
                                symbol,h1[0],h1[1],h1[2],h1[3],h1[4],
                                m15[0],m15[1],m15[2],m15[3],m15[4],
                                m5[0],m5[1],m5[2],m5[3],m5[4]);
                        if(signal!=null)candidates.add(signal);
                        checked++;
                    }catch(Exception ignored){errors++;}
                    try{Thread.sleep(120);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();break;}
                }
                candidates.sort((a,b)->Double.compare(b.rewardRisk,a.rewardRisk));
                report.append(checked).append(" parite incelendi • ").append(errors)
                        .append(" tarama hatası\n");
                int limit=Math.min(3,candidates.size());
                if(limit==0)report.append("Şu an çoklu zaman dilimi onayı alan aday yok.");
                for(int i=0;i<limit;i++){
                    FuturesSignalEngine.Result candidate=candidates.get(i);
                    try{
                        long end=System.currentTimeMillis();
                        long start=end-90L*24L*60L*60L*1000L;
                        FuturesHistoricalDataProvider.Dataset snapshot=
                                FuturesHistoricalDataProvider.fetch(candidate.symbol,start,end);
                        report.append("\n").append(candidate.symbol).append(" • ")
                                .append(candidate.direction).append(" • RR ")
                                .append(String.format(Locale.US,"%.2f",candidate.rewardRisk)).append("\n");
                        for(int days:new int[]{30,60,90}){
                            FuturesBacktestEngine.Result result=snapshot.windowDays(days)
                                    .runBacktest(FuturesBacktestEngine.Config.conservativeDefaults());
                            recordDirectionalResearch(candidate.symbol,candidate.score,days,result);
                            report.append(days).append("g: ")
                                    .append(result.trades.size()).append(" işlem • net ")
                                    .append(String.format(Locale.US,"%+.2f",result.netPnl)).append(" USDT • PF ")
                                    .append(String.format(Locale.US,"%.2f",result.profitFactor)).append(" • DD ")
                                    .append(String.format(Locale.US,"%.2f",result.maxDrawdownPct)).append("% • WR ")
                                    .append(String.format(Locale.US,"%.1f",result.winRatePct)).append("%\n");
                            tested++;
                        }
                        FuturesResearchJournal.EvidenceScore evidence=
                                futuresResearchJournal.getEvidenceScore(candidate.symbol,candidate.direction);
                        report.append("IRIS yön kanıt puanı: ")
                                .append(evidence.ready?evidence.score+"/100":"VERİ YETERSİZ")
                                .append(" • ").append(evidence.explanation).append("\n");
                    }catch(Exception ex){
                        report.append(candidate.symbol).append(" tarihsel veri hatası: ")
                                .append(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage())
                                .append("\n");
                    }
                }
            }catch(Exception ex){
                report.append("Tarama başarısız: ")
                        .append(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String completed=report.toString().trim();
            final int completedTests=tested;
            runOnUiThread(()->{
                automaticResearchBusy=false;
                lastAutomaticResearchAt=System.currentTimeMillis();
                automaticResearchStatus=completedTests>0
                        ? completed+"\nTamamlanan dönem testi: "+completedTests+"/9 • yalnızca araştırma/demo."
                        : completed+"\nGeçerli tarihsel test üretilemedi; sonraki otomatik döngüde yeniden denenecek.";
                prefs.edit().putString("auto_research_status",automaticResearchStatus)
                        .putLong("auto_research_last_at",lastAutomaticResearchAt).apply();
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
                if(status!=null)status.setText("IRIS otomatik 30/60/90 araştırması "+(completedTests>0?"tamamlandı.":"veri bekliyor."));
            });
        });
    }


    /** Store LONG and SHORT backtest outcomes separately; the engine trades both directions. */
    private void recordDirectionalResearch(String symbol,int signalScore,int days,
            FuturesBacktestEngine.Result result) {
        long testedAt=System.currentTimeMillis();
        for(String direction:new String[]{"LONG","SHORT"}) {
            int count=0,wins=0;
            double net=0,grossWin=0,grossLoss=0,equity=1000.0,peak=1000.0,maxDd=0;
            for(FuturesBacktestEngine.Trade trade:result.trades) {
                if(!direction.equals(trade.direction))continue;
                count++;
                net+=trade.netPnl;
                if(trade.netPnl>0){wins++;grossWin+=trade.netPnl;}
                else if(trade.netPnl<0)grossLoss+=Math.abs(trade.netPnl);
                equity+=trade.netPnl;
                peak=Math.max(peak,equity);
                if(peak>0)maxDd=Math.max(maxDd,(peak-equity)/peak*100.0);
            }
            double pf=grossLoss>0?grossWin/grossLoss:(grossWin>0?3.0:0.0);
            double winRate=count==0?0:wins*100.0/count;
            futuresResearchJournal.record(symbol,direction,signalScore,days,count,net,pf,maxDd,winRate,testedAt);
        }
    }

    /** Fetches public Binance history and runs a local-only 30-day Futures simulation. */
    private void runHistoricalFuturesBacktest(){
        if(historicalBacktestBusy||quickSignals.isEmpty())return;
        final String symbol=quickSignals.get(0).symbol;
        final int testDays=historicalBacktestDays;
        historicalBacktestBusy=true;
        historicalBacktestStatus=symbol+" için "+testDays+" günlük Binance geçmiş verileri indiriliyor…";
        render();
        worker.execute(()->{
            String outcome;
            try{
                long end=System.currentTimeMillis();
                long start=end-testDays*24L*60L*60L*1000L;
                FuturesHistoricalDataProvider.Dataset data=
                        FuturesHistoricalDataProvider.fetch(symbol,start,end);
                FuturesBacktestEngine.Result result=
                        data.runBacktest(FuturesBacktestEngine.Config.conservativeDefaults());
                outcome=String.format(Locale.US,
                        "%s • %d gün • %d işlem (%d kâr / %d zarar) • kazanma %.1f%% • net P/L %.2f USDT • bakiye %.2f USDT • PF %.2f • max düşüş %.2f%% • kapanış mumlarıyla ölçüm",
                        symbol,testDays,result.trades.size(),result.wins,result.losses,result.winRatePct,
                        result.netPnl,result.endingEquity,result.profitFactor,result.maxDrawdownPct);
                if(result.trades.isEmpty())outcome+=" • Bu aralıkta strateji sinyal üretmedi.";
            }catch(Exception ex){
                outcome=symbol+" backtest başarısız: "+(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String finalOutcome=outcome;
            runOnUiThread(()->{
                historicalBacktestBusy=false;
                historicalBacktestStatus=finalOutcome;
                status.setText(finalOutcome.contains("backtest başarısız:")
                        ? "Tarihsel backtest başarısız." : "Tarihsel Futures backtest tamamlandı.");
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
            });
        });
    }

    /** Runs four fixed risk/cost scenarios over one shared 90-day historical snapshot. */
    private void runIrisStrategyLab(String symbol){
        if(strategyLabBusy)return;
        strategyLabBusy=true;
        strategyLabStatus=symbol+" için aynı 90 günlük Binance geçmişi indiriliyor…";
        render();
        worker.execute(()->{
            String outcome;
            try{
                long end=System.currentTimeMillis();
                long start=end-90L*24L*60L*60L*1000L;
                FuturesHistoricalDataProvider.Dataset snapshot=
                        FuturesHistoricalDataProvider.fetch(symbol,start,end);
                List<IrisStrategyLab.ProfileResult> profiles=IrisStrategyLab.run(snapshot);
                StringBuilder report=new StringBuilder("IRIS STRATEJİ LABORATUVARI • "+symbol+"\n");
                report.append("Aynı tarihsel veri anlık görüntüsü • gerçek fonlama kayıtları • 30/60/90 gün\n");
                for(IrisStrategyLab.ProfileResult profile:profiles){
                    report.append("\n").append(profile.name).append(" — ").append(profile.description).append("\n");
                    for(IrisStrategyLab.WindowResult window:profile.windows){
                        String pf=Double.isInfinite(window.profitFactor)?"∞":String.format(Locale.US,"%.2f",window.profitFactor);
                        report.append(String.format(Locale.US,
                                "%dg: %d işlem • net %+.2f USDT • WR %.1f%% • PF %s • DD %.2f%%\n",
                                window.days,window.trades,window.netPnl,window.winRatePct,pf,window.maxDrawdownPct));
                    }
                }
                report.append("\nYORUM: En yüksek net kâr tek başına seçim ölçütü değildir. Düşüş, işlem sayısı ve maliyet stresini birlikte değerlendir. Bu deneyler gelecekteki getiriyi kanıtlamaz; otomatik ayar değişikliği yapmaz.");
                outcome=report.toString().trim();
            }catch(Exception ex){
                outcome=symbol+" strateji laboratuvarı başarısız: "+
                        (ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String completed=outcome;
            runOnUiThread(()->{
                strategyLabBusy=false;strategyLabStatus=completed;
                prefs.edit().putString("strategy_lab_status",strategyLabStatus).apply();
                status.setText(completed.contains("başarısız:")?"Strateji laboratuvarı tamamlanamadı.":"IRIS strateji senaryoları tamamlandı • araştırma/demo.");
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
            });
        });
    }

    /** Runs four chronological out-of-sample windows for each fixed G scenario. */
    private void runIrisWalkForward(String symbol){
        if(walkForwardBusy)return;
        walkForwardBusy=true;
        walkForwardStatus=symbol+" için 90 günlük geçmiş indiriliyor…";
        render();
        worker.execute(()->{
            String outcome;
            try{
                long end=System.currentTimeMillis();
                long start=end-90L*24L*60L*60L*1000L;
                FuturesHistoricalDataProvider.Dataset snapshot=
                        FuturesHistoricalDataProvider.fetch(symbol,start,end);
                List<IrisWalkForwardValidator.ProfileResult> profiles=IrisWalkForwardValidator.run(snapshot);
                StringBuilder report=new StringBuilder("IRIS WALK-FORWARD • "+symbol+"\n");
                report.append("İlk 30 gün ısınma • 4 × 15 gün ileri test • her pencere 1000 USDT başlangıç bakiyesi\n");
                for(IrisWalkForwardValidator.ProfileResult profile:profiles){
                    IrisWalkForwardAssessment.Result evidence=IrisWalkForwardAssessment.evaluate(profile);
                    report.append("\n").append(profile.name)
                            .append(" • kanıt endeksi ").append(evidence.score).append("/100 • ")
                            .append(evidence.label).append("\n")
                            .append(evidence.explanation).append("\n");
                    report.append("\n").append(profile.name)
                            .append(" • toplam net ").append(String.format(Locale.US,"%+.2f",profile.totalNetPnl))
                            .append(" USDT • ").append(profile.totalTrades).append(" işlem • birleşik WR ")
                            .append(String.format(Locale.US,"%.1f%%",profile.combinedWinRatePct))
                            .append(" • en yüksek pencere DD ")
                            .append(String.format(Locale.US,"%.2f%%",profile.maxFoldDrawdownPct)).append("\n");
                    for(IrisWalkForwardValidator.FoldResult fold:profile.folds){
                        report.append(String.format(Locale.US,"Gün %d–%d: %d işlem • net %+.2f USDT • WR %.1f%% • DD %.2f%%\n",
                                fold.startDay,fold.endDay,fold.trades,fold.netPnl,fold.winRatePct,fold.maxDrawdownPct));
                    }
                }
                report.append("\nNOT: Bu test parametre eğitimi yapmaz; sabit stratejinin daha sonraki dönemlerdeki davranışını ölçer. Pencereler ayrı 1000 USDT hesaplar; toplam P/L bileşik getiri değildir. Sonuçlar kârlılık garantisi değildir ve emir yetkisi açmaz.");
                outcome=report.toString().trim();
            }catch(Exception ex){
                outcome=symbol+" ileri test başarısız: "+(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String completed=outcome;
            runOnUiThread(()->{
                walkForwardBusy=false;walkForwardStatus=completed;
                prefs.edit().putString("walk_forward_status",walkForwardStatus).apply();
                status.setText(completed.contains("ileri test başarısız:")?"Walk-forward testi tamamlanamadı.":"IRIS walk-forward doğrulaması tamamlandı • araştırma/demo.");
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
            });
        });
    }

    /** Historical regime robustness and transaction-cost stress; research-only. */
    private void runIrisRegimeRobustness(String symbol){
        if(regimeRobustnessBusy)return;
        regimeRobustnessBusy=true;
        regimeRobustnessStatus=symbol+" için 90 günlük Binance geçmişi indiriliyor…";
        render();
        worker.execute(()->{
            String outcome;
            try{
                long end=System.currentTimeMillis(),start=end-90L*24L*60L*60L*1000L;
                FuturesHistoricalDataProvider.Dataset snapshot=FuturesHistoricalDataProvider.fetch(symbol,start,end);
                IrisRegimeRobustness.Report report=IrisRegimeRobustness.run(snapshot);
                StringBuilder out=new StringBuilder("IRIS PİYASA REJİMİ DAYANIKLILIK • "+symbol+"\n");
                out.append("Sınıflandırılan 7 günlük bölüm: ").append(report.classifiedBlocks)
                        .append(" • atlanan: ").append(report.skippedBlocks).append("\n");
                for(IrisRegimeRobustness.RegimeResult r:report.regimes){
                    out.append("\n").append(IrisRegimeRobustness.label(r.regime))
                            .append(" • ").append(r.blocks).append(" bölüm • ").append(r.trades).append(" işlem\n")
                            .append("Temel maliyet net P/L: ").append(String.format(Locale.US,"%+.2f",r.basePnl))
                            .append(" USDT • stres maliyeti: ").append(String.format(Locale.US,"%+.2f",r.stressedPnl))
                            .append(" USDT • en yüksek DD: ").append(String.format(Locale.US,"%.2f%%",r.maxDrawdownPct)).append("\n");
                }
                out.append("\nTemel: komisyon %0,05 + kayma %0,05 / taraf. Stres: komisyon %0,08 + kayma %0,10 / taraf. ");
                out.append("Rejim etiketi geçmiş 7 günlük fiyat davranışına göre geriye dönük sınıflandırılır; gelecek tahmini değildir. Sonuçlar kârlılık garantisi veya işlem yetkisi oluşturmaz.");
                outcome=out.toString().trim();
            }catch(Exception ex){
                outcome=symbol+" rejim dayanıklılık testi başarısız: "+(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String completed=outcome;
            runOnUiThread(()->{
                regimeRobustnessBusy=false;regimeRobustnessStatus=completed;
                prefs.edit().putString("regime_robustness_status",regimeRobustnessStatus).apply();
                status.setText(completed.contains("testi başarısız:")?"Rejim dayanıklılık testi tamamlanamadı.":"IRIS rejim dayanıklılık testi tamamlandı • araştırma/demo.");
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
            });
        });
    }

    /** Combines prior regime robustness with chronological out-of-sample profile evidence. */
    private void runIrisEvidenceSelection(String symbol){
        if(evidenceSelectionBusy)return;
        evidenceSelectionBusy=true;evidenceSelectionStatus=symbol+" için ortak 90 günlük veri indiriliyor…";render();
        worker.execute(()->{
            String outcome;
            try{
                long end=System.currentTimeMillis(),start=end-90L*24L*60L*60L*1000L;
                FuturesHistoricalDataProvider.Dataset snapshot=FuturesHistoricalDataProvider.fetch(symbol,start,end);
                IrisRegimeRobustness.Regime current=IrisRegimeRobustness.classifyLatest(snapshot.oneHour,snapshot.toTime());
                if(current==null)throw new IllegalStateException("Son 7 gün için yeterli kapanmış 1 saatlik mum yok.");
                IrisRegimeRobustness.Report regimeReport=IrisRegimeRobustness.run(snapshot);
                IrisRegimeRobustness.RegimeResult historical=null;
                for(IrisRegimeRobustness.RegimeResult item:regimeReport.regimes)if(item.regime==current){historical=item;break;}
                List<IrisWalkForwardValidator.ProfileResult> profiles=IrisWalkForwardValidator.run(snapshot);
                ArrayList<IrisEvidenceStrategySelector.Candidate> candidates=new ArrayList<>();
                for(IrisWalkForwardValidator.ProfileResult profile:profiles){
                    IrisWalkForwardAssessment.Result evidence=IrisWalkForwardAssessment.evaluate(profile);
                    double worst=Double.POSITIVE_INFINITY;
                    for(IrisWalkForwardValidator.FoldResult fold:profile.folds)worst=Math.min(worst,fold.netPnl);
                    candidates.add(new IrisEvidenceStrategySelector.Candidate(profile.name,profile.riskPct,
                            evidence.score,profile.totalTrades,profile.totalNetPnl,worst,
                            profile.maxFoldDrawdownPct,evidence.sufficientSample));
                }
                IrisEvidenceStrategySelector.Decision decision;
                if(historical==null)throw new IllegalStateException("Bu rejim için geçmiş karşılaştırma bulunamadı.");
                decision=IrisEvidenceStrategySelector.choose(current,historical.blocks,historical.trades,
                        historical.basePnl,historical.stressedPnl,historical.maxDrawdownPct,candidates);
                StringBuilder out=new StringBuilder("IRIS K • KANITA GÖRE PROFİL SEÇİMİ\n");
                out.append("Sembol: ").append(symbol).append(" • Güncel rejim: ").append(decision.regime).append("\n");
                out.append("Önceki aynı rejim: ").append(historical.blocks).append(" bölüm • ")
                        .append(historical.trades).append(" işlem • temel P/L ")
                        .append(String.format(Locale.US,"%+.2f",historical.basePnl)).append(" USDT • stres P/L ")
                        .append(String.format(Locale.US,"%+.2f",historical.stressedPnl)).append(" USDT • DD ")
                        .append(String.format(Locale.US,"%.2f%%",historical.maxDrawdownPct)).append("\n");
                if(decision.selected){
                    out.append("\nÖNERİLEN PROFİL: ").append(decision.profile).append("\n")
                            .append("İşlem başı risk: %").append(String.format(Locale.US,"%.2f",decision.riskPct))
                            .append(" • kanıt endeksi: ").append(decision.evidenceScore).append("/100\n");
                }else out.append("\nSONUÇ: YETERLİ KANIT YOK • OTOMATİK SEÇİM YAPILMADI\n");
                out.append(decision.explanation).append("\n\n");
                for(IrisWalkForwardValidator.ProfileResult profile:profiles){
                    IrisWalkForwardAssessment.Result e=IrisWalkForwardAssessment.evaluate(profile);
                    out.append(profile.name).append(": ").append(e.score).append("/100 • ")
                            .append(e.label).append(" • ").append(profile.totalTrades).append(" işlem • net ")
                            .append(String.format(Locale.US,"%+.2f",profile.totalNetPnl)).append(" USDT • DD ")
                            .append(String.format(Locale.US,"%.2f%%",profile.maxFoldDrawdownPct)).append("\n");
                }
                out.append("\nGüncel rejim sınıflandırması son 7 günün kapanmış mumlarından yapılır; aynı dönem tarihsel seçim havuzuna dahil edilmez. Öneri ayarları değiştirmez, demo emri açmaz ve gelecekteki kâr olasılığı değildir.");
                outcome=out.toString().trim();
            }catch(Exception ex){
                outcome=symbol+" kanıta dayalı seçim başarısız: "+(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage());
            }
            final String completed=outcome;
            runOnUiThread(()->{
                evidenceSelectionBusy=false;evidenceSelectionStatus=completed;
                prefs.edit().putString("evidence_selection_status",evidenceSelectionStatus).apply();
                status.setText(completed.contains("seçim başarısız:")?"Kanıta dayalı seçim tamamlanamadı.":"IRIS kanıt değerlendirmesi tamamlandı • öneri/araştırma.");
                if(page.equals("FUTURES")||page.equals("HIZLI"))render();
            });
        });
    }

    private void ensureFuturesDay(){
        String today=autoDemoToday();
        if(!today.equals(futuresDay)){futuresDay=today;futuresDayStart=futuresPaper.getRealizedTotal();if(prefs!=null)prefs.edit().putString("futures_day",futuresDay).putFloat("futures_day_start",(float)futuresDayStart).apply();}
    }
    private void saveFuturesPaper(){rebuildSharedWallet();if(prefs!=null)prefs.edit().putString("futures_paper_state",futuresPaper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();}
    private void rebuildSharedWallet(){
        synchronized(sharedWallet){
        double realized=paper.getRealizedTotal()+futuresPaper.getRealizedTotal();
        StringBuilder snapshot=new StringBuilder("@SHARED|1000.0|").append(realized);
        int index=0;
        for(PaperTradingEngine.Position p:paper.getPositions())if(!p.isClosed()){
            double reserve=p.quantity*p.entryPrice*1.001;
            snapshot.append("\nSPOT|SPOT:").append(p.symbol).append(":").append(index++).append("|").append(reserve);
        }
        index=0;
        for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions())if(!p.isClosed()){
            double reserve=p.getMargin()+p.entryPrice*p.quantity*0.001;
            snapshot.append("\nFUTURES|FUTURES:").append(p.symbol).append(":").append(index++).append("|").append(reserve);
        }
        sharedWallet.restoreState(snapshot.toString());
        }
    }
    private double sharedUnrealizedPnl(){return paper.getUnrealizedTotal()+futuresPaperUnrealized();}
    private double futuresPaperUnrealized(){double total=0;for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions())if(!p.isClosed())total+=p.getUnrealizedPnl();return total;}
    private double sharedEquity(){return Math.max(0.01,sharedWallet.getEquity(sharedUnrealizedPnl()));}
    private double futuresEquity(){return Math.max(1,sharedEquity());}
    private double futuresDailyPnl(){ensureFuturesDay();double value=futuresPaper.getRealizedTotal()-futuresDayStart;for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions())if(!p.isClosed())value+=p.getUnrealizedPnl();return value;}
    private void openTopFuturesDemo(){
        synchronized(sharedWallet){
        ensureFuturesDay();int opened=0;ArrayList<String> messages=new ArrayList<>();
        if(!riskAllowsNewEntry()){status.setText("Futures açılışı durduruldu: "+riskProtection.getLockReason());return;}
        for(FuturesSignalEngine.Result signal:quickSignals){
            if(opened>=5||futuresPaper.getOpenCount()>=5)break;
            double commonEquity=futuresEquity();
            double commonMarginLimit=Math.min(50.0,Math.max(0.0,(sharedWallet.getAvailableBalance()+futuresPaper.getUsedMargin())*0.95/commonEquity*100.0));
            if(commonMarginLimit<=0){messages.add("Ortak kasada kullanılabilir teminat kalmadı.");break;}
            double leverage=Math.min(IrisRiskProtection.MAX_LEVERAGE,FuturesLeveragePolicy.forSignal(signal));
            double remainingAggregateRiskPct=Math.max(0.0,(commonEquity*IrisRiskProtection.MAX_AGGREGATE_RISK_PERCENT/100.0-spotOpenRisk())/commonEquity*100.0);
            if(remainingAggregateRiskPct<=0){messages.add("Spot + Futures toplam %3 risk sınırı doldu.");break;}
            FuturesPaperTradingEngine.OpenResult result=futuresPaper.open(signal,commonEquity,futuresDailyPnl(),5,0.2,remainingAggregateRiskPct,leverage,0.05,0.05,commonMarginLimit);
            if(result.opened())opened++;messages.add(result.message);
        }
        saveFuturesPaper();status.setText(opened+" yeni demo pozisyon açıldı • "+String.join(" | ",messages));render();
        }
    }
    private void refreshFuturesDemoPrices(){
        if(futuresPriceBusy)return;
        ArrayList<FuturesPaperTradingEngine.Position> open=new ArrayList<>();
        for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions())if(!p.isClosed())open.add(p);
        if(open.isEmpty()){status.setText("Güncellenecek açık Futures pozisyonu yok.");return;}
        futuresPriceBusy=true;status.setText("Futures demo fiyatları güncelleniyor…");
        worker.execute(()->{
            int updated=0,closed=0;String errorMessage=null;
            try{
                JSONArray quotes=new JSONArray(getFutures("/fapi/v1/premiumIndex"));
                HashMap<String,Double> prices=new HashMap<>();
                for(int i=0;i<quotes.length();i++){JSONObject q=quotes.getJSONObject(i);prices.put(q.optString("symbol"),q.optDouble("markPrice"));}
                synchronized(sharedWallet){for(FuturesPaperTradingEngine.Position p:open){Double price=prices.get(p.symbol);if(price!=null&&price>0){List<FuturesPaperTradingEngine.Position> done=futuresPaper.updatePrice(p.symbol,price);updated++;closed+=done.size();for(FuturesPaperTradingEngine.Position completed:done)syncFuturesPaperTrade(completed);}}saveFuturesPaper();}
            }catch(Exception error){errorMessage=error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();}if(updated>0)futuresLastUpdatedAt=System.currentTimeMillis();final int u=updated,c=closed;final String failure=errorMessage;futuresPriceBusy=false;
            runOnUiThread(()->{if(u>0)status.setText(u+" Futures fiyatı güncellendi • "+c+" pozisyon stop/hedef ile kapandı • "+clock(futuresLastUpdatedAt));else if(failure!=null)status.setText("Futures fiyat yenileme hatası: "+failure+(futuresLastUpdatedAt>0?" • Son başarılı: "+clock(futuresLastUpdatedAt):""));else if(futuresLastUpdatedAt>0)status.setText("Yeni Futures fiyatı alınamadı • Son başarılı: "+clock(futuresLastUpdatedAt));if(page.equals("HIZLI")||page.equals("FUTURES"))render();});
        });
    }

    private void scanFuturesMarket(){
        if(quickBusy)return;
        quickBusy=true;quickSignals.clear();render();
        worker.execute(()->{
            ArrayList<FuturesSignalEngine.Result> found=new ArrayList<>();
            int checked=0,errors=0;
            try{
                JSONArray market=new JSONArray(getFutures("/fapi/v1/ticker/24hr"));
                ArrayList<JSONObject> candidates=new ArrayList<>();
                for(int i=0;i<market.length();i++){
                    JSONObject o=market.getJSONObject(i);String sym=o.optString("symbol");
                    if(sym.endsWith("USDT")&&"TRADING".equals(o.optString("status","TRADING"))
                            &&!isStablecoinPair(sym)&&o.optDouble("quoteVolume")>=1000000)
                        candidates.add(o);
                }
                candidates.sort((a,b)->Double.compare(b.optDouble("quoteVolume"),a.optDouble("quoteVolume")));
                int limit=Math.min(15,candidates.size());
                String trendInterval="15m".equals(quickInterval)?"4h":"1h";
                String structureInterval="15m".equals(quickInterval)?"1h":"15m";
                for(int i=0;i<limit;i++){
                    String sym=candidates.get(i).optString("symbol");
                    try{
                        double[][] trend=closedFuturesCandles(sym,trendInterval);
                        double[][] structure=closedFuturesCandles(sym,structureInterval);
                        double[][] entry=closedFuturesCandles(sym,quickInterval);
                        if(trend==null||structure==null||entry==null)continue;
                        FuturesSignalEngine.Result r=FuturesSignalEngine.analyzeMultiTimeframe(
                                sym,trend[0],trend[1],trend[2],trend[3],trend[4],
                                structure[0],structure[1],structure[2],structure[3],structure[4],
                                entry[0],entry[1],entry[2],entry[3],entry[4]);
                        if(r!=null)found.add(r);
                        checked++;
                    }catch(Exception ex){errors++;}
                    try{Thread.sleep(100);}catch(InterruptedException ex){Thread.currentThread().interrupt();break;}
                }
            }catch(Exception ex){errors++;}
            found.sort((a,b)->Double.compare(b.rewardRisk,a.rewardRisk));
            ArrayList<FuturesSignalEngine.Result> top=new ArrayList<>(found.subList(0,Math.min(10,found.size())));
            final int ok=checked,fail=errors;
            runOnUiThread(()->{quickSignals.clear();quickSignals.addAll(top);quickBusy=false;page="FUTURES";status.setText("Futures çoklu zaman analizi • "+ok+" kontrol • "+fail+" veri hatası • "+top.size()+" teyitli aday");render();});
        });
    }

    private String getFutures(String path)throws Exception{
        String[] hosts={"https://fapi.binance.com","https://fapi1.binance.com","https://fapi2.binance.com"};
        String error="Bağlantı kurulamadı";
        for(String host:hosts){HttpURLConnection c=null;try{
            c=(HttpURLConnection)new URL(host+path).openConnection();c.setConnectTimeout(6500);c.setReadTimeout(9000);
            c.setRequestProperty("User-Agent","IRIS-Trading/1.0");int code=c.getResponseCode();
            InputStream in=(code>=200&&code<300)?c.getInputStream():c.getErrorStream();StringBuilder body=new StringBuilder();
            if(in!=null){BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8"));String line;while((line=br.readLine())!=null)body.append(line);br.close();}
            if(code>=200&&code<300)return body.toString();error="HTTP "+code+" "+body;
            if(code==418||code==429)Thread.sleep(300);
        }catch(Exception ex){error=ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage();}
        finally{if(c!=null)c.disconnect();}}
        throw new Exception("Binance Futures verisi alınamadı: "+error);
    }

    private void scanTopCoins(){
        if(scanBusy||tickers.isEmpty())return;
        scanBusy=true;scanResults.clear();render();
        ArrayList<JSONObject> candidates=new ArrayList<>(tickers.subList(0,Math.min(20,tickers.size())));
        worker.execute(()->{
            ArrayList<String> results=new ArrayList<>();
            for(JSONObject item:candidates){
                String symbol=item.optString("symbol");
                try{
                    JSONArray candles=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval="+interval+"&limit=100"));
                    Analysis a=analyze(candles);
                    results.add(String.format(Locale.US,"%s  •  %s  •  puan %+d  •  RSI %.1f",symbol,a.verdict,a.score,a.rsi));
                }catch(Exception ignored){results.add(symbol+"  •  veri alınamadı");}
                try{Thread.sleep(180);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
            }
            Collections.sort(results,(x,y)->{
                int sx=signalRank(x),sy=signalRank(y);return Integer.compare(sy,sx);
            });
            runOnUiThread(()->{scanResults.clear();scanResults.addAll(results);scanBusy=false;render();});
        });
    }
    private int signalRank(String row){
        if(row.contains("• AL •"))return 3;
        if(row.contains("• BEKLE •"))return 2;
        if(row.contains("• SAT •"))return 1;
        return 0;
    }
    private static class Analysis{double price,rsi,ema9,ema21,ema50,macd,signal,upper,lower,volRatio,atr,support,resistance;double[] opens,highs,lows,closes,volumes;long[] candleCloseTimes;String verdict,reason,pattern,structure,candleSignal,event;IrisScanEngine.Result core;SmartMoneyAnalysis.Result smc;List<PatternDetector.Result> patterns=Collections.emptyList();int score;}
    // Binance kline index 6 is close time (milliseconds). Keep a candle only after it has closed.
    private int closedKlineCount(JSONArray klines)throws Exception{
        int count=klines.length();long now=System.currentTimeMillis();
        while(count>0&&klines.getJSONArray(count-1).getLong(6)>=now)count--;
        return count;
    }
    private Analysis analyze(JSONArray k)throws Exception{return analyze(selected,k);}
    private Analysis analyze(String symbol,JSONArray k)throws Exception{
        // Binance son mum henüz açık olabilir; yalnızca kapanmış mumları kullan.
        int n=closedKlineCount(k);
        if(n<60)throw new Exception("Analiz için en az 60 kapanmış mum gerekli.");
        double[] o=new double[n],c=new double[n],vol=new double[n],high=new double[n],low=new double[n];long[] closeTimes=new long[n];
        for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);o[i]=x.getDouble(1);high[i]=x.getDouble(2);low[i]=x.getDouble(3);c[i]=x.getDouble(4);vol[i]=x.getDouble(5);closeTimes[i]=x.getLong(6);}
        TechnicalAnalysis.Result r=TechnicalAnalysis.analyze(c,vol);
        Analysis a=new Analysis();a.opens=o;a.highs=high;a.lows=low;a.closes=c;a.volumes=vol;a.candleCloseTimes=closeTimes;a.price=r.lastPrice;a.rsi=r.rsi14;a.ema9=r.ema9;a.ema21=r.ema21;a.ema50=r.ema50;
        a.macd=r.macd;a.signal=r.macdSignal;a.upper=r.bollingerUpper;a.lower=r.bollingerLower;
        a.volRatio=r.volumeRatio;
        PriceActionAnalysis.Result pa=PriceActionAnalysis.analyze(o,high,low,c,vol);
        a.atr=pa.atr;a.support=pa.support;a.resistance=pa.resistance;
        a.structure=pa.structure;a.candleSignal=pa.candleSignal;a.event=pa.event;
        a.smc=SmartMoneyAnalysis.analyze(o,high,low,c,vol);
        List<PatternDetector.Result> patterns=PatternDetector.detectAll(high,low,c,1.5,3.0);a.patterns=patterns;
        PatternDetector.Result pattern=patterns.isEmpty()?null:patterns.get(0);
        int patternScore=0;
        if(pattern==null)a.pattern="Teyitli formasyon bulunamadı";
        else {
            StringBuilder summary=new StringBuilder();
            for(int i=0;i<Math.min(4,patterns.size());i++){
                PatternDetector.Result candidate=patterns.get(i);
                if(i>0)summary.append("\\n");
                summary.append(candidate.name).append(" • ").append(candidate.bias).append(" • ").append(candidate.status)
                    .append(" • uyum %").append(String.format(Locale.US,"%.0f",candidate.similarityPercent));
            }
            a.pattern=summary.toString();
            if(pattern.confirmed)patternScore="NEGATİF".equals(pattern.bias)?-2:"POZİTİF".equals(pattern.bias)?2:0;
        }
        a.core=IrisScanEngine.analyze(symbol,o,high,low,c,vol);
        a.score=a.core.score;
        a.verdict=a.core.verdict;
        ArrayList<String> why=new ArrayList<>(a.core.reasons);
        if(pattern!=null)why.add(pattern.name+" • "+pattern.status+" • "+pattern.bias);
        a.reason=String.join(" • ",why);
        if(learningJournal!=null)learningJournal.observe(symbol,a.verdict,a.closes,a.candleCloseTimes,a.score);
        return a;
    }
    private class CandleChartView extends View{
        private double[] o,h,l,c,v;private final double support,resistance;private final SmartMoneyAnalysis.Result smc;private final List<PatternDetector.Result> patterns;
        private final Paint p=new Paint(3);
        CandleChartView(double[] o,double[] h,double[] l,double[] c,double[] v,double support,double resistance,SmartMoneyAnalysis.Result smc,List<PatternDetector.Result> patterns){super(MainActivity.this);this.o=o;this.h=h;this.l=l;this.c=c;this.v=v;this.support=support;this.resistance=resistance;this.smc=smc;this.patterns=patterns;setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void updateLiveCandle(long openTime,double open,double high,double low,double close,double volume){
            if(c.length==0)return;
            if(liveOpenTime!=openTime){o=Arrays.copyOf(o,o.length+1);h=Arrays.copyOf(h,h.length+1);l=Arrays.copyOf(l,l.length+1);c=Arrays.copyOf(c,c.length+1);v=Arrays.copyOf(v,v.length+1);int n=c.length-1;o[n]=open;h[n]=high;l[n]=low;c[n]=close;v[n]=volume;liveOpenTime=openTime;}
            else{int n=c.length-1;o[n]=open;h[n]=high;l[n]=low;c[n]=close;v[n]=volume;}
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);float w=getWidth(),height=getHeight();canvas.drawColor(PANEL);
            float left=dp(12),right=w-dp(12),top=dp(18),bottom=height-dp(44),volTop=height-dp(37);int count=Math.min(64,c.length),start=c.length-count;
            double min=Double.MAX_VALUE,max=-Double.MAX_VALUE,maxVol=0;for(int i=start;i<c.length;i++){min=Math.min(min,l[i]);max=Math.max(max,h[i]);maxVol=Math.max(maxVol,v[i]);}
            double pad=(max-min)*0.10;if(pad<=0)pad=Math.max(0.00000001,max*0.01);min-=pad;max+=pad;
            p.setStrokeWidth(dp(1));p.setColor(Color.rgb(38,52,72));for(int i=0;i<4;i++){float y=top+(bottom-top)*i/3f;canvas.drawLine(left,y,right,y,p);}
            float step=(right-left)/count,candle=Math.max(dp(2),step*0.56f);
            for(int i=start;i<c.length;i++){int ix=i-start;float x=left+step*(ix+0.5f);float yH=priceY(h[i],min,max,top,bottom),yL=priceY(l[i],min,max,top,bottom),yO=priceY(o[i],min,max,top,bottom),yC=priceY(c[i],min,max,top,bottom);int color=c[i]>=o[i]?GREEN:RED;
                p.setColor(color);p.setStrokeWidth(dp(1));canvas.drawLine(x,yH,x,yL,p);float y=Math.min(yO,yC),bh=Math.max(dp(2),Math.abs(yC-yO));p.setStyle(Paint.Style.FILL);canvas.drawRect(x-candle/2,y,x+candle/2,y+bh,p);
                float vh=maxVol<=0?0:(float)(v[i]/maxVol)*(height-volTop-dp(3));p.setAlpha(145);canvas.drawRect(x-candle/2,volTop+(height-dp(5)-volTop-vh),x+candle/2,height-dp(5),p);p.setAlpha(255);
            }
            drawLevel(canvas,left,right,min,max,top,bottom,support,CYAN,"DESTEK");drawLevel(canvas,left,right,min,max,top,bottom,resistance,RED,"DİRENÇ");
            drawTrendChannel(canvas,left,right,min,max,top,bottom,start,c.length);
            drawPatternLevels(canvas,left,right,min,max,top,bottom);
            drawSmartMoneyZones(canvas,left,right,min,max,top,bottom);
            p.setColor(MUTED);p.setTextSize(dp(9));canvas.drawText("CANLI MUM + "+(count-1)+" ÖNCEKİ MUM  •  HACİM + ANALİZ ÇİZİMLERİ",left,dp(12),p);
            p.setColor(MUTED);p.setTextSize(dp(9));canvas.drawText(fmt.format(c[c.length-1]),left,bottom+dp(14),p);
        }
        private float priceY(double value,double min,double max,float top,float bottom){return bottom-(float)((value-min)/(max-min))*(bottom-top);}
        private void drawLevel(Canvas canvas,float left,float right,double min,double max,float top,float bottom,double value,int color,String label){if(value<=min||value>=max)return;float y=priceY(value,min,max,top,bottom);p.setColor(color);p.setStrokeWidth(dp(1));p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(5),dp(4)},0));canvas.drawLine(left,y,right,y,p);p.setPathEffect(null);p.setTextSize(dp(9));canvas.drawText(label+" "+fmt.format(value),right-dp(100),y-dp(3),p);}
        private void drawSmartMoneyZones(Canvas canvas,float left,float right,double min,double max,float top,float bottom){
            if(smc==null)return;float zoneLeft=left+(right-left)*0.58f;
            if(smc.orderBlockHigh>smc.orderBlockLow&&smc.orderBlockLow>min&&smc.orderBlockHigh<max){
                float y1=priceY(smc.orderBlockHigh,min,max,top,bottom),y2=priceY(smc.orderBlockLow,min,max,top,bottom);
                p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(20,190,130));p.setAlpha(48);canvas.drawRect(zoneLeft,Math.min(y1,y2),right,Math.max(y1,y2),p);p.setAlpha(255);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(GREEN);canvas.drawRect(zoneLeft,Math.min(y1,y2),right,Math.max(y1,y2),p);p.setStyle(Paint.Style.FILL);p.setTextSize(dp(8));canvas.drawText("ORDER BLOCK",zoneLeft+dp(4),Math.min(y1,y2)-dp(3),p);
            }
            if(smc.fvgHigh>smc.fvgLow&&smc.fvgLow>min&&smc.fvgHigh<max){
                float y1=priceY(smc.fvgHigh,min,max,top,bottom),y2=priceY(smc.fvgLow,min,max,top,bottom);
                p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(30,150,240));p.setAlpha(42);canvas.drawRect(zoneLeft,Math.min(y1,y2),right,Math.max(y1,y2),p);p.setAlpha(255);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(Color.rgb(70,170,255));canvas.drawRect(zoneLeft,Math.min(y1,y2),right,Math.max(y1,y2),p);p.setStyle(Paint.Style.FILL);p.setTextSize(dp(8));canvas.drawText("FAIR VALUE GAP",zoneLeft+dp(4),Math.min(y1,y2)-dp(3),p);
            }
        }
        private void drawPatternLevels(Canvas canvas,float left,float right,double min,double max,float top,float bottom){
            if(patterns==null||patterns.isEmpty())return;
            for(int i=0;i<Math.min(2,patterns.size());i++){PatternDetector.Result item=patterns.get(i);double level=item.neckline;if(level<=min||level>=max)continue;float y=priceY(level,min,max,top,bottom);p.setColor(item.confirmed?CYAN:Color.rgb(180,150,255));p.setStrokeWidth(dp(1));p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(3),dp(3)},0));canvas.drawLine(left,y,right,y,p);p.setPathEffect(null);p.setTextSize(dp(8));canvas.drawText(item.name+(item.confirmed?" • TEYİT":" • ADAY"),left+dp(4),y-dp(3),p);}
        }
        private void drawTrendChannel(Canvas canvas,float left,float right,double min,double max,float top,float bottom,int start,int end){
            int from=Math.max(start,end-28),n=end-from;if(n<8)return;
            double sumX=0,sumH=0,sumL=0,sumXX=0,sumXH=0,sumXL=0;
            for(int i=0;i<n;i++){double x=i;sumX+=x;sumH+=h[from+i];sumL+=l[from+i];sumXX+=x*x;sumXH+=x*h[from+i];sumXL+=x*l[from+i];}
            double den=n*sumXX-sumX*sumX;if(Math.abs(den)<1e-9)return;
            double slopeH=(n*sumXH-sumX*sumH)/den,interH=(sumH-slopeH*sumX)/n;
            double slopeL=(n*sumXL-sumX*sumL)/den,interL=(sumL-slopeL*sumX)/n;
            double h0=interH,h1=interH+slopeH*(n-1),l0=interL,l1=interL+slopeL*(n-1);
            if(h0<min||h0>max||h1<min||h1>max||l0<min||l0>max||l1<min||l1>max)return;
            float x0=left+(right-left)*(from-start+0.5f)/Math.max(1,end-start),x1=right;
            p.setColor(Color.rgb(120,145,180));p.setStrokeWidth(dp(1));p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(4),dp(4)},0));
            canvas.drawLine(x0,priceY(h0,min,max,top,bottom),x1,priceY(h1,min,max,top,bottom),p);
            canvas.drawLine(x0,priceY(l0,min,max,top,bottom),x1,priceY(l1,min,max,top,bottom),p);p.setPathEffect(null);
        }
    }
    private void loadMultiTimeframe(TextView target,String symbol,String activeFrame){
        worker.execute(()->{String[] frames={"15m","1h","4h","1d"};int total=0,valid=0;ArrayList<String> rows=new ArrayList<>();
            for(String frame:frames){try{JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval="+frame+"&limit=100"));Analysis a=analyze(k);total+=a.score;valid++;rows.add(frame+"  "+a.verdict+"  ("+a.score+")");}catch(Exception ignored){}}
            final int score=valid==0?0:total;final int count=valid;final String details=String.join("     •     ",rows);
            runOnUiThread(()->{if(!page.equals("TARAMA")||!selected.equals(symbol)||!interval.equals(activeFrame))return;if(count==0){target.setText("Çoklu zaman dilimi verisi alınamadı.");return;}int avg=score/count;String bias=avg>=4?"POZİTİF EĞİLİM":avg<=-4?"NEGATİF EĞİLİM":"KARMA / NÖTR";target.setText(bias+"  •  Ortalama puan "+avg+"\n"+details+"\nNot: Zaman dilimleri aynı yönde değilse sinyal teyidi zayıflar.");});
        });
    }

    private void backtestPage(){
        heading("STRATEJİ LABORATUVARI");        content.addView(txt("Binance geçmiş mumları üzerinde long-only spot strateji testi. Sinyal kapanışta hesaplanır, emir sonraki mum açılışında varsayılır.",11,MUTED,false));
        LinearLayout settings=card();
        settings.addView(txt("Parite: "+selected,13,CYAN,true));
        LinearLayout frameRow=new LinearLayout(this);
        for(String frame:new String[]{"15m","1h","4h","1d"}){Button b=button(frame);b.setOnClickListener(v->{interval=frame;render();});frameRow.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
        settings.addView(frameRow);
        settings.addView(txt("Başlangıç: 1.000 USDT | Risk: %1 | Stop: %2 | Hedef: 2R\nKomisyon: %0,10 / taraf | Kayma: %0,05 / taraf\nEMA 9/21 kesişimi + RSI filtresi",11,WHITE,false));
        content.addView(settings);
        Button run=button("GEÇMİŞ VERİDE TEST ET");content.addView(run);
        TextView output=txt("Test başlatılmayı bekliyor.",12,MUTED,false);content.addView(output);
        LinearLayout equityHolder=card();equityHolder.addView(txt("SERMAYE EĞRİSİ",10,CYAN,true));content.addView(equityHolder);
        TextView tradeHistory=txt("İşlem geçmişi test tamamlandığında burada görünecek.",11,MUTED,false);tradeHistory.setPadding(dp(4),dp(10),dp(4),dp(8));content.addView(tradeHistory);
        run.setOnClickListener(v->{run.setEnabled(false);run.setText("TEST ÇALIŞIYOR…");output.setText("Binance geçmiş mumları indiriliyor…");
            worker.execute(()->{try{
                JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+selected+"&interval="+interval+"&limit=1000"));
                // Binance son kaydı devam eden mum olabilir; yalnızca kapanmış mumları test et.
                int n=closedKlineCount(k);if(n<100)throw new Exception("Yeterli kapanmış geçmiş mum bulunamadı.");
                double[] o=new double[n],h=new double[n],l=new double[n],c=new double[n];
                for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);o[i]=x.getDouble(1);h[i]=x.getDouble(2);l[i]=x.getDouble(3);c[i]=x.getDouble(4);}
                int[] signals=new int[n];double fast=c[0],slow=c[0];double af=2.0/10,as=2.0/22;
                for(int i=1;i<n;i++){double pf=fast,ps=slow;fast=c[i]*af+fast*(1-af);slow=c[i]*as+slow*(1-as);double rsi=backtestRsi(c,i,14);
                    if(pf<=ps&&fast>slow&&rsi>=45&&rsi<=70)signals[i]=1;
                    else if(pf>=ps&&fast<slow||rsi>78)signals[i]=-1;
                }
                BacktestEngine.Result result=BacktestEngine.run(o,h,l,c,signals,1000,1,2,2,0.10,0.05);
                String report=String.format(Locale.US,"SONUÇ • %s / %s\nBaşlangıç: %.2f USDT\nBitiş: %.2f USDT\nNet getiri: %.2f%%\nİşlem: %d | Kazanan: %d | Kaybeden: %d\nKazanma oranı: %.1f%%\nProfit factor: %s\nMaksimum düşüş: %.2f%%\nKomisyon ve kayma dahil; aynı mumda stop/hedef çakışırsa stop önce varsayılır.",selected,interval,result.initialCapital,result.finalCapital,result.netReturnPercent,result.trades,result.wins,result.losses,result.winRatePercent,Double.isInfinite(result.profitFactor)?"∞":String.format(Locale.US,"%.2f",result.profitFactor),result.maxDrawdownPercent);
                StringBuilder history=new StringBuilder("SON İŞLEMLER\n");
                int from=Math.max(0,result.tradeList.size()-12);
                for(int j=result.tradeList.size()-1;j>=from;j--){BacktestEngine.Trade t=result.tradeList.get(j);history.append(String.format(Locale.US,"#%d  %s  Giriş %.6f → Çıkış %.6f  |  Net %+.2f USDT  |  %.2fR\n",j+1,t.exitReason,t.entryPrice,t.exitPrice,t.netPnl,t.rMultiple));}
                if(result.tradeList.isEmpty())history.append("Seçilen dönemde işlem oluşmadı.");
                final String historyText=history.toString();
                runOnUiThread(()->{run.setEnabled(true);run.setText("YENİDEN TEST ET");output.setText(report);tradeHistory.setText(historyText);equityHolder.removeViews(1,equityHolder.getChildCount()-1);equityHolder.addView(new BacktestEquityView(result.tradeList,result.initialCapital),new LinearLayout.LayoutParams(-1,dp(150)));});
            }catch(Exception e){runOnUiThread(()->{run.setEnabled(true);run.setText("TEKRAR DENE");output.setText("Backtest başarısız: "+e.getMessage());});}});
        });
    }
    private class BacktestEquityView extends View{
        private final List<BacktestEngine.Trade> trades; private final double initial;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        BacktestEquityView(List<BacktestEngine.Trade> trades,double initial){super(MainActivity.this);this.trades=trades;this.initial=initial;}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);float w=getWidth(),h=getHeight();canvas.drawColor(PANEL);
            float left=dp(12),right=w-dp(12),top=dp(14),bottom=h-dp(22);
            ArrayList<Double> values=new ArrayList<>();double equity=initial,min=initial,max=initial;values.add(equity);
            for(BacktestEngine.Trade trade:trades){equity+=trade.netPnl;values.add(equity);min=Math.min(min,equity);max=Math.max(max,equity);}
            double pad=Math.max(1,(max-min)*0.15);min-=pad;max+=pad;
            paint.setColor(Color.rgb(42,57,78));paint.setStrokeWidth(dp(1));
            for(int n=0;n<3;n++){float y=top+(bottom-top)*n/2f;canvas.drawLine(left,y,right,y,paint);}
            paint.setColor(CYAN);paint.setStrokeWidth(dp(2.2f));paint.setStyle(Paint.Style.STROKE);
            android.graphics.Path path=new android.graphics.Path();
            for(int n=0;n<values.size();n++){float x=left+(right-left)*(values.size()==1?0:(float)n/(values.size()-1));float y=bottom-(float)((values.get(n)-min)/(max-min))*(bottom-top);if(n==0)path.moveTo(x,y);else path.lineTo(x,y);}
            canvas.drawPath(path,paint);paint.setStyle(Paint.Style.FILL);paint.setColor(MUTED);paint.setTextSize(dp(9));
            canvas.drawText(String.format(Locale.US,"%.2f USDT",max),left,dp(10),paint);
            canvas.drawText(String.format(Locale.US,"%.2f USDT",min),left,h-dp(4),paint);
            paint.setColor(equity>=initial?GREEN:RED);canvas.drawText(String.format(Locale.US,"Son: %.2f USDT",equity),Math.max(left,right-dp(105)),h-dp(4),paint);
        }
    }
    // Wilder RSI: seed with the first period's average gain/loss, then smooth recursively.
    private double backtestRsi(double[] close,int index,int period){
        if(index<period)return 50;
        double avgGain=0,avgLoss=0;
        for(int i=1;i<=period;i++){double change=close[i]-close[i-1];if(change>0)avgGain+=change;else avgLoss-=change;}
        avgGain/=period;avgLoss/=period;
        for(int i=period+1;i<=index;i++){double change=close[i]-close[i-1];double gain=Math.max(change,0),loss=Math.max(-change,0);avgGain=((avgGain*(period-1))+gain)/period;avgLoss=((avgLoss*(period-1))+loss)/period;}
        if(avgLoss==0)return avgGain==0?50:100;
        double rs=avgGain/avgLoss;return 100-(100/(1+rs));
    }
    private String clock(long time){return new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new java.util.Date(time));}
    private void stopLiveChart(){handler.removeCallbacks(liveChartLoop);liveChart=null;liveQuote=null;liveSymbol="";liveOpenTime=-1L;liveLastUpdatedAt=0L;}
    private void startLiveChart(){stopLiveChart();liveSymbol=selected;handler.post(liveChartLoop);}
    private void showAnalysis(Analysis a){
        stopLiveChart();content.removeAllViews();heading(selected+"  /  "+interval.toUpperCase(Locale.ROOT));
        LinearLayout hero=card();int col=a.verdict.equals("AL")?GREEN:a.verdict.equals("SAT")?RED:CYAN;
        TextView v=txt(a.verdict,28,col,true);v.setGravity(Gravity.CENTER);hero.addView(v);
        TextView sc=txt("Teknik puan: "+a.score+"  •  Başarı olasılığı değildir",10,MUTED,false);sc.setGravity(Gravity.CENTER);hero.addView(sc);
        line(hero,"Son fiyat",fmt.format(a.price),WHITE);line(hero,"RSI (14)",String.format(Locale.US,"%.2f",a.rsi),a.rsi>70?RED:CYAN);
        line(hero,"EMA 9 / 21 / 50",fmt.format(a.ema9)+" / "+fmt.format(a.ema21)+" / "+fmt.format(a.ema50),WHITE);
        line(hero,"MACD / Sinyal",fmt.format(a.macd)+" / "+fmt.format(a.signal),WHITE);
        line(hero,"Bollinger üst / alt",fmt.format(a.upper)+" / "+fmt.format(a.lower),WHITE);
        line(hero,"Hacim / 20 mum ort.",String.format(Locale.US,"%.2fx",a.volRatio),WHITE);content.addView(hero);
        heading("CANLI GRAFİK  •  MUM + HACİM + FORMASYON");
        content.addView(txt("Kesikli çizgiler: trend kanalı ve formasyon seviyesi • Yeşil alan: Order Block • Mavi alan: FVG",9,MUTED,false));
        liveQuote=txt("● CANLI VERİ BAĞLANIYOR…",10,GREEN,true);liveQuote.setPadding(dp(2),dp(6),0,dp(6));content.addView(liveQuote);
        liveChart=new CandleChartView(a.opens,a.highs,a.lows,a.closes,a.volumes,a.support,a.resistance,a.smc,a.patterns);
        LinearLayout.LayoutParams chartParams=new LinearLayout.LayoutParams(-1,dp(300));chartParams.setMargins(0,0,0,dp(10));content.addView(liveChart,chartParams);
        content.addView(txt("Son mum anlık güncellenir; teknik göstergeler kapanmış mum üzerinden hesaplanır.",9,MUTED,false));
        startLiveChart();
        heading("ÇOKLU ZAMAN DİLİMİ");
        LinearLayout mtf=card();TextView mtfText=txt("15m / 1h / 4h / 1d verileri karşılaştırılıyor…",11,MUTED,false);mtf.addView(mtfText);content.addView(mtf);loadMultiTimeframe(mtfText,selected,interval);
        heading("SMART MONEY CONCEPTS");
        LinearLayout smcCard=card();
        line(smcCard,"Yapı / kırılım",a.smc.structure,a.smc.score>=0?GREEN:RED);
        line(smcCard,"Likidite",a.smc.liquidity,CYAN);
        line(smcCard,"Order block",a.smc.orderBlock,WHITE);
        line(smcCard,"Fair Value Gap",a.smc.fairValueGap,WHITE);
        line(smcCard,"SMC puanı",String.format(Locale.US,"%+d",a.smc.score),a.smc.score>0?GREEN:a.smc.score<0?RED:CYAN);
        content.addView(smcCard);
        heading("PRICE ACTION");
        LinearLayout paCard=card();
        line(paCard,"Piyasa yapısı",a.structure,WHITE);
        line(paCard,"Son mum",a.candleSignal,WHITE);
        line(paCard,"Piyasa olayı",a.event,CYAN);
        line(paCard,"ATR (14)",fmt.format(a.atr),WHITE);
        line(paCard,"Destek / direnç",fmt.format(a.support)+" / "+fmt.format(a.resistance),WHITE);
        content.addView(paCard);
        heading("FORMASYON TESPİTİ");content.addView(txt(a.pattern,12,CYAN,true));
        heading("SİNYAL GEREKÇELERİ");content.addView(txt(a.reason,12,MUTED,false));
        Button w=button(watch.contains(selected)?"İZLEME LİSTESİNDEN ÇIKAR":"İZLEME LİSTESİNE EKLE");w.setOnClickListener(vw->{if(!watch.add(selected))watch.remove(selected);prefs.edit().putString("watchlist",String.join(",",watch)).apply();render();});content.addView(w);
        Button back=button("← "+("SONUÇLAR".equals(previousPage)?"EN İYİ 10 COİNE DÖN":"PİYASAYA DÖN"));back.setOnClickListener(vw->{page=previousPage;render();});content.addView(back);
        if(!a.verdict.equals("BEKLE")){String alertKey=selected+"|"+interval+"|"+a.verdict+"|"+fmt.format(a.price);if(notifiedAlerts.add(alertKey)){synchronized(signals){signals.add(0,selected+" • "+interval+" • "+a.verdict+" • "+fmt.format(a.price));if(signals.size()>50)signals.remove(signals.size()-1);}notifySignal(selected,interval,a.verdict,a.price);}}
    }
    private void watchPage(){heading("İZLEME LİSTEM");if(watch.isEmpty()){content.addView(txt("Henüz coin eklenmedi. Piyasa veya analiz ekranından ekleyebilirsin.",12,MUTED,false));return;}for(String s:new ArrayList<>(watch)){JSONObject o=find(s);if(o!=null)content.addView(tickerRow(o));else content.addView(txt(s,13,WHITE,true));}}
    private void createAlertChannel(){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel channel=new NotificationChannel(ALERT_CHANNEL,"IRIS işlem sinyalleri",NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Teknik analiz AL/SAT sinyal bildirimleri");
            ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }
    private void requestAlertPermission(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},701);
    }
    private void notifySignal(String symbol,String frame,String verdict,double price){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,ALERT_CHANNEL):new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("IRIS • "+verdict+" sinyali")
                .setContentText(symbol+" / "+frame+" • "+fmt.format(price)+" USDT")
                .setAutoCancel(true);
        ((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify((symbol+frame).hashCode(),builder.build());
    }

    private void signalPage(){heading("SON SİNYALLER");content.addView(txt("Binance Spot • 1 saatlik kapanmış mumlar • İlk 40 yüksek hacimli USDT paritesi • Uygulama açıkken 5 dakikada bir otomatik tarama.",10,MUTED,false));if(signals.isEmpty())content.addView(txt("Henüz analiz sinyali oluşmadı. Tarama ekranından analiz başlat.",12,MUTED,false));for(String s:signals){LinearLayout c=card();c.addView(txt(s,12,WHITE,true));content.addView(c);}}
    private String autoDemoToday(){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}
    private double combinedDailyPnl(){
        ensureAutoDemoDay();ensureFuturesDay();
        double pnl=paper.getRealizedTotal()-autoDemoDayStart+futuresDailyPnl();
        for(PaperTradingEngine.Position p:paper.getPositions())if(!p.isClosed())pnl+=p.getUnrealizedPnl();
        return pnl;
    }
    private double spotOpenRisk(){
        double total=0;
        for(PaperTradingEngine.Position p:paper.getPositions())if(!p.isClosed())
            total+=Math.abs(p.entryPrice-p.stopPrice)*p.quantity+(p.entryPrice+p.stopPrice)*p.quantity*p.feeRate;
        return total;
    }
    private boolean riskAllowsNewEntry(){
        boolean allowed=riskProtection.canOpen(autoDemoToday(),sharedEquity(),combinedDailyPnl());
        if(prefs!=null)prefs.edit().putString("iris_risk_protection_state",riskProtection.exportState()).apply();
        if(!allowed)autoDemoStatus="RİSK KİLİDİ: "+riskProtection.getLockReason();
        return allowed;
    }
    private void toggleEmergencyStop(){
        riskProtection.setEmergencyStop(!riskProtection.isEmergencyStop());
        if(prefs!=null)prefs.edit().putString("iris_risk_protection_state",riskProtection.exportState()).apply();
        render();
    }
    private void resetRiskProtection(){
        boolean hasOpenSpot=false;for(PaperTradingEngine.Position p:paper.getPositions())if(!p.isClosed())hasOpenSpot=true;
        if(hasOpenSpot||futuresPaper.getOpenCount()>0){
            Toast.makeText(this,"Risk kilidini sıfırlamak için önce açık demo pozisyonlarını kapat.",Toast.LENGTH_LONG).show();
            return;
        }
        riskProtection.reset(autoDemoToday(),sharedEquity());
        if(prefs!=null)prefs.edit().putString("iris_risk_protection_state",riskProtection.exportState()).apply();
        render();
    }
    private void ensureAutoDemoDay(){
        String today=autoDemoToday();
        if(!today.equals(autoDemoDay)){
            autoDemoDay=today;autoDemoDayStart=paper.getRealizedTotal();
            if(prefs!=null)prefs.edit().putString("auto_demo_day",autoDemoDay).putFloat("auto_demo_day_start",(float)autoDemoDayStart).apply();
        }
    }
    private void executeAutoDemo(List<ScanCandidate> candidates){
        synchronized(sharedWallet){
        ensureAutoDemoDay();
        ArrayList<AutoPaperTrader.Opportunity> opportunities=new ArrayList<>();
        for(ScanCandidate c:candidates){
            if(c.analysis==null)continue;
            JSONObject live=find(c.symbol);
            double price=live==null?c.analysis.price:live.optDouble("lastPrice",c.analysis.price);
            opportunities.add(new AutoPaperTrader.Opportunity(c.symbol,c.verdict,c.score,price,c.analysis.atr));
        }
        double equity=sharedEquity();
        double dailyLoss=combinedDailyPnl();
        try{
            if(!riskAllowsNewEntry())return;
            int qualifiedSignals=0;for(AutoPaperTrader.Opportunity o:opportunities)if(o!=null&&"AL".equals(o.verdict)&&o.score>=22)qualifiedSignals++;
            IrisAutonomousDemoGate.Decision gate=IrisAutonomousDemoGate.evaluate(forwardDemoValidator.report(),riskProtection.isLocked(),riskProtection.isEmergencyStop(),qualifiedSignals);
            if(!gate.allowed){autoDemoStatus="O AŞAMASI BEKLEMEDE: "+gate.reason;return;}
            autoDemoStatus=gate.reason;
            paper.syncAvailableBalanceFromSharedWallet(sharedWallet.getAvailableBalance());
            double remainingAggregateRiskPct=Math.max(0.0,(equity*IrisRiskProtection.MAX_AGGREGATE_RISK_PERCENT/100.0-futuresPaper.getOpenRisk())/equity*100.0);
            if(remainingAggregateRiskPct<=0){autoDemoStatus="Toplam %3 risk sınırı doldu.";return;}
            AutoPaperTrader.Result result=AutoPaperTrader.execute(paper,opportunities,equity,sharedWallet.getAvailableBalance(),
                    dailyLoss,1000.0,IrisRiskProtection.MAX_SINGLE_TRADE_RISK_PERCENT,remainingAggregateRiskPct,gate.warmup?1:3,0.30,0.1);
            rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();
            if(result.opened>0)autoDemoStatus=result.opened+" sanal pozisyon açıldı • "+result.skipped+" aday atlandı";
            else if(!result.messages.isEmpty())autoDemoStatus=result.messages.get(0);
        }catch(Exception e){autoDemoStatus="Güvenli duruş: "+e.getMessage();}
        }
    }
    /**
     * Runs the USDT-M Futures scanner alongside the Spot scan while IRIS autonomous
     * demo mode is enabled. This path is simulation-only and never submits exchange orders.
     */
    private double[][] closedFuturesCandles(String symbol,String interval) throws Exception {
        JSONArray rows=new JSONArray(getFutures("/fapi/v1/klines?symbol="+symbol+"&interval="+interval+"&limit=120"));
        int n=rows.length();long now=System.currentTimeMillis();
        while(n>0&&rows.getJSONArray(n-1).getLong(6)>=now)n--;
        if(n<60)return null;
        double[] o=new double[n],h=new double[n],l=new double[n],cl=new double[n],vol=new double[n];
        for(int i=0;i<n;i++){JSONArray k=rows.getJSONArray(i);o[i]=k.getDouble(1);h[i]=k.getDouble(2);l[i]=k.getDouble(3);cl[i]=k.getDouble(4);vol[i]=k.getDouble(5);}
        return new double[][]{o,h,l,cl,vol};
    }

    /**
     * Independent Futures analysis. Auto-entry remains locked until a
     * reproducible historical/out-of-sample validation gate is implemented.
     */
    private void scanAndExecuteAutoFutures(){
        if(!autoFuturesDemoEnabled||autoFuturesBusy)return;
        autoFuturesBusy=true;
        worker.execute(()->{
            ArrayList<FuturesSignalEngine.Result> found=new ArrayList<>();
            int checked=0,errors=0;
            try{
                JSONArray market=new JSONArray(getFutures("/fapi/v1/ticker/24hr"));
                ArrayList<JSONObject> candidates=new ArrayList<>();
                for(int i=0;i<market.length();i++){
                    JSONObject o=market.getJSONObject(i);String sym=o.optString("symbol");
                    if(sym.endsWith("USDT")&&"TRADING".equals(o.optString("status","TRADING"))
                            &&!isStablecoinPair(sym)&&o.optDouble("quoteVolume")>=1000000)
                        candidates.add(o);
                }
                candidates.sort((a,b)->Double.compare(b.optDouble("quoteVolume"),a.optDouble("quoteVolume")));
                int limit=Math.min(15,candidates.size());
                for(int i=0;i<limit;i++){
                    String sym=candidates.get(i).optString("symbol");
                    try{
                        double[][] h1=closedFuturesCandles(sym,"1h");
                        double[][] m15=closedFuturesCandles(sym,"15m");
                        double[][] m5=closedFuturesCandles(sym,"5m");
                        if(h1==null||m15==null||m5==null)continue;
                        FuturesSignalEngine.Result signal=FuturesSignalEngine.analyzeMultiTimeframe(
                                sym,h1[0],h1[1],h1[2],h1[3],h1[4],
                                m15[0],m15[1],m15[2],m15[3],m15[4],
                                m5[0],m5[1],m5[2],m5[3],m5[4]);
                        if(signal!=null)found.add(signal);
                        checked++;
                    }catch(Exception ex){errors++;}
                    try{Thread.sleep(100);}catch(InterruptedException ex){Thread.currentThread().interrupt();break;}
                }
            }catch(Exception ex){errors++;}
            found.sort((a,b)->Double.compare(b.rewardRisk,a.rewardRisk));
            autoFuturesStatus="Futures 2.0 • 1h/15m/5m: "+checked+" analiz • "+found.size()
                    +" çoklu zaman dilimi adayı • "+errors+" veri hatası • OTOMATİK AÇILIŞ KİLİTLİ: geçmiş ve ileri test doğrulaması bekleniyor.";
            autoFuturesBusy=false;
            if(activityResumed&&page.equals("FUTURES"))runOnUiThread(()->{if(page.equals("FUTURES"))render();});
        });
    }

    private void toggleAutoSpotDemo(){
        autoSpotDemoEnabled=!autoSpotDemoEnabled;autoDemoEnabled=autoSpotDemoEnabled||autoFuturesDemoEnabled;
        prefs.edit().putBoolean("auto_spot_demo_enabled",autoSpotDemoEnabled).putBoolean("auto_demo_enabled",autoDemoEnabled).apply();
        handler.removeCallbacks(autoScanLoop);if(autoSpotDemoEnabled){ensureAutoDemoDay();if(activityResumed)handler.post(autoScanLoop);}
        render();
    }
    private void toggleAutoFuturesDemo(){
        autoFuturesDemoEnabled=!autoFuturesDemoEnabled;autoDemoEnabled=autoSpotDemoEnabled||autoFuturesDemoEnabled;
        prefs.edit().putBoolean("auto_futures_demo_enabled",autoFuturesDemoEnabled).putBoolean("auto_demo_enabled",autoDemoEnabled).apply();
        handler.removeCallbacks(autoFuturesLoop);if(autoFuturesDemoEnabled){ensureFuturesDay();if(activityResumed)handler.post(autoFuturesLoop);}
        render();
    }
    /** Collect closed local demo outcomes and retain them beyond visible trade history. */
    private void syncDemoLearningLedger(){
        java.util.ArrayList<IrisDemoAdaptiveLearning.Trade> trades=new java.util.ArrayList<>();
        for(PaperTradingEngine.Position p:paper.getPositions())if(p!=null&&p.isClosed()){
            double fees=(p.entryPrice+p.getMarkPrice())*p.quantity*p.feeRate;
            String id="spot-"+p.symbol+"-"+p.getClosedSequence()+"-"+Double.toString(p.entryPrice)
                    +"-"+Double.toString(p.quantity)+"-"+Double.toString(p.getRealizedPnl());
            trades.add(new IrisDemoAdaptiveLearning.Trade(id,"SPOT","LONG",p.getExitReason(),
                    p.getRealizedPnl(),fees,1.0));
        }
        for(FuturesPaperTradingEngine.Position p:futuresPaper.getPositions())if(p!=null&&p.isClosed()){
            double costs=p.getFeesPaid()+p.getSlippageCost()+Math.abs(p.getFundingPaid());
            String id="futures-"+p.symbol+"-"+p.direction+"-"+p.getEntryTime()
                    +"-"+Double.toString(p.entryPrice)+"-"+Double.toString(p.quantity);
            trades.add(new IrisDemoAdaptiveLearning.Trade(id,"FUTURES",p.direction,p.getExitReason(),
                    p.getRealizedPnl(),costs,p.leverage));
        }
        demoLearningLedger.recordAll(trades);
        if(prefs!=null)prefs.edit().putString("iris_demo_learning_ledger",demoLearningLedger.exportState()).apply();
    }

    /** L stage: report from the persistent, de-duplicated local demo ledger. */
    private String demoLearningSummary(){
        syncDemoLearningLedger();
        return IrisDemoAdaptiveLearning.summarize(demoLearningLedger.getTrades());
    }

    private void paperPage(){
        riskProtection.update(autoDemoToday(),sharedEquity(),combinedDailyPnl());
        if(prefs!=null)prefs.edit().putString("iris_risk_protection_state",riskProtection.exportState()).apply();
        heading("DEMO / SANAL İŞLEM");
        LinearLayout protection=card();
        boolean locked=riskProtection.isLocked();
        line(protection,"IRIS RİSK KORUMASI",locked?"KİLİTLİ":"AKTİF",locked?RED:GREEN);
        line(protection,"Günlük zarar limiti","%3",WHITE);
        line(protection,"Maksimum portföy düşüşü","%6",WHITE);
        line(protection,"İşlem / toplam açık risk","%1 / %3",WHITE);
        line(protection,"Azami Futures kaldıraç","10x",WHITE);
        line(protection,"Anlık düşüş",String.format(Locale.US,"%.2f%%",riskProtection.getDrawdownPercent(sharedEquity())),riskProtection.isDrawdownLocked()?RED:CYAN);
        if(locked)protection.addView(txt("Kilit nedeni: "+riskProtection.getLockReason(),10,RED,true));
        Button stopButton=button(riskProtection.isEmergencyStop()?"ACİL DURDURMAYI KAPAT":"ACİL DURDURMAYI ETKİNLEŞTİR");
        protection.addView(stopButton);stopButton.setOnClickListener(v->toggleEmergencyStop());
        Button resetProtection=button("RİSK KİLİTLERİNİ SIFIRLA");
        protection.addView(resetProtection);resetProtection.setOnClickListener(v->resetRiskProtection());
        content.addView(protection);
        IrisForwardDemoValidator.Report forward=forwardDemoValidator.report();
        LinearLayout forwardCard=card();
        forwardCard.addView(txt("N • İLERİ DEMO KANITI / O • OTONOM GİRİŞ KAPISI",12,WHITE,true));
        line(forwardCard,"Kapanmış demo / farklı gün",forward.trades+" / "+forward.distinctDays,CYAN);
        line(forwardCard,"Net P/L / pozitif oran",String.format(Locale.US,"%+.2f USDT / %.1f%%",forward.netPnl,forward.winRatePercent),forward.netPnl>0?GREEN:RED);
        line(forwardCard,"Maksimum ileri DD",String.format(Locale.US,"%.2f%%",forward.maxDrawdownPercent),forward.maxDrawdownPercent<=IrisForwardDemoValidator.MAX_DRAWDOWN_PERCENT?CYAN:RED);
        forwardCard.addView(txt(forward.explanation,10,forward.eligible?GREEN:MUTED,false));
        content.addView(forwardCard);
        content.addView(txt("Yalnızca sanal portföy. Binance'e emir gönderilmez; gerçek bakiye kullanılmaz.",10,MUTED,false));
        LinearLayout auto=card();
        line(auto,"SPOT otonom demo",autoSpotDemoEnabled?"AÇIK":"KAPALI",autoSpotDemoEnabled?GREEN:CYAN);
        auto.addView(txt("Spot tarama: "+autoDemoStatus,11,autoDemoStatus.contains("açıldı")?GREEN:MUTED,false));
        auto.addView(txt("Ortak Spot/Futures demo kasası • 1.000 USDT başlangıç • Spot işlem başına %1 risk • en fazla 3 açık pozisyon • günlük %3 zarar durdurma. Futures işlemleri bu ekranda gösterilmez.",10,MUTED,false));
        Button autoButton=button(autoSpotDemoEnabled?"SPOT OTOMASYONUNU DURDUR":"SPOT OTOMASYONUNU BAŞLAT");auto.addView(autoButton);autoButton.setOnClickListener(v->toggleAutoSpotDemo());
        content.addView(auto);
        LinearLayout form=card();
        EditText symbol=field("Parite (örn. BTCUSDT)");symbol.setText(selected);
        EditText qty=field("Miktar (coin)");EditText entry=field("Giriş fiyatı");EditText stop=field("Stop fiyatı");EditText target=field("Kâr hedefi");
        form.addView(symbol);form.addView(qty);form.addView(entry);form.addView(stop);form.addView(target);
        form.addView(txt("Manuel demo işlemlerde işlem başına azami risk %2 ve toplam 5 açık Spot pozisyon sınırı uygulanır. Komisyon sanal bakiyeden düşülür.",10,MUTED,false));
        Button open=button("SANAL POZİSYON AÇ");form.addView(open);
        TextView feedback=txt("Örnek: giriş 100, stop 97, hedef 106.",11,CYAN,false);form.addView(feedback);
        open.setOnClickListener(v->{synchronized(sharedWallet){try{
            String pair=symbol.getText().toString().trim().toUpperCase(Locale.ROOT);
            double q=Double.parseDouble(qty.getText().toString()),en=Double.parseDouble(entry.getText().toString());
            double sl=Double.parseDouble(stop.getText().toString()),tp=Double.parseDouble(target.getText().toString());
            if(!riskAllowsNewEntry())throw new IllegalStateException(riskProtection.getLockReason());
            double plannedRisk=(en-sl)*q+(en+sl)*q*0.001;
            if(!Double.isFinite(plannedRisk)||plannedRisk>sharedEquity()*IrisRiskProtection.MAX_SINGLE_TRADE_RISK_PERCENT/100.0)
                throw new IllegalArgumentException("Tek işlem riski %1 sınırını aşıyor.");
            if(spotOpenRisk()+futuresPaper.getOpenRisk()+plannedRisk>sharedEquity()*IrisRiskProtection.MAX_AGGREGATE_RISK_PERCENT/100.0)
                throw new IllegalArgumentException("Spot + Futures toplam açık risk %3 sınırını aşıyor.");
            double required=q*en*1.001;if(required>sharedWallet.getAvailableBalance()+1e-8)throw new IllegalArgumentException("Ortak Spot/Futures kasasında yeterli kullanılabilir bakiye yok.");
            paper.syncAvailableBalanceFromSharedWallet(sharedWallet.getAvailableBalance());
            PaperTradingEngine.Position p=paper.openLong(pair,q,en,sl,tp,0.1);
            rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();
            android.widget.Toast.makeText(MainActivity.this,"Demo pozisyon açıldı: "+p.symbol,android.widget.Toast.LENGTH_SHORT).show();
            render();
        }catch(Exception ex){android.widget.Toast.makeText(MainActivity.this,"Demo işlem açılmadı: "+ex.getMessage(),android.widget.Toast.LENGTH_LONG).show();}}});
        content.addView(form);
        heading("ORTAK DEMO KASA  •  1.000 USDT BAŞLANGIÇ");
        line(content,"Ortak kasanın başlangıç bakiyesi",fmt.format(paper.getInitialBalance())+" USDT",WHITE);
        line(content,"Ortak kasada kullanılabilir",fmt.format(sharedWallet.getAvailableBalance())+" USDT",CYAN);
        line(content,"Spot + Futures toplam özkaynak",fmt.format(sharedEquity())+" USDT",WHITE);
        line(content,"Futures için ayrılan teminat",fmt.format(sharedWallet.getReservedFutures())+" USDT",MUTED);
        line(content,"Spot gerçekleşen net P/L",fmt.format(paper.getRealizedTotal())+" USDT",paper.getRealizedTotal()>=0?GREEN:RED);
        line(content,"Spot açık pozisyon net P/L",fmt.format(paper.getUnrealizedTotal())+" USDT",paper.getUnrealizedTotal()>=0?GREEN:RED);
        PaperPerformanceStats stats=PaperPerformanceStats.calculate(paper.getPositions(),paper.getInitialBalance());
        heading("IRIS PERFORMANS ANALİZİ");
        line(content,"Kapanan işlem / kazanma oranı",stats.closedTrades+" / "+String.format(Locale.US,"%.1f%%",stats.winRatePercent),CYAN);
        line(content,"Kazanç / kayıp",stats.wins+" / "+stats.losses,WHITE);
        line(content,"Ortalama kazanç",fmt.format(stats.averageWin)+" USDT",GREEN);
        line(content,"Ortalama kayıp",fmt.format(stats.averageLoss)+" USDT",RED);
        line(content,"Kâr faktörü",Double.isInfinite(stats.profitFactor)?"∞":String.format(Locale.US,"%.2f",stats.profitFactor),CYAN);
        line(content,"İşlem başı beklenti",fmt.format(stats.expectancy)+" USDT",stats.expectancy>=0?GREEN:RED);
        line(content,"Maksimum düşüş",String.format(Locale.US,"%.2f%%",stats.maxDrawdownPercent),stats.maxDrawdownPercent>5?RED:CYAN);
        LinearLayout learning=card();
        learning.addView(txt("✧  IRIS ÖĞRENME GÜNLÜĞÜ",12,WHITE,true));
        learning.addView(txt(learningJournal==null?"Öğrenme günlüğü başlatılıyor…":learningJournal.getSummary(),9,MUTED,false));
        content.addView(learning);
        LinearLayout demoLearning=card();
        demoLearning.addView(txt("✧  DEMO İŞLEMLERİNDEN ÇIKARILAN DERSLER",12,WHITE,true));
        demoLearning.addView(txt(demoLearningSummary(),10,MUTED,false));
        content.addView(demoLearning);
        boolean any=false;
        for(PaperTradingEngine.Position p:paper.getPositions()){
            any=true;LinearLayout c=card();
            c.addView(txt(p.symbol+"  •  "+(p.isClosed()?"KAPALI":"AÇIK"),13,p.isClosed()?MUTED:CYAN,true));
            line(c,"Giriş / anlık",fmt.format(p.entryPrice)+" / "+fmt.format(p.getMarkPrice()),WHITE);
            line(c,"Miktar",fmt.format(p.quantity),WHITE);
            line(c,"Stop / hedef",fmt.format(p.stopPrice)+" / "+fmt.format(p.targetPrice),WHITE);
            if(p.isClosed())line(c,p.getExitReason()+" net P/L",fmt.format(p.getRealizedPnl())+" USDT",p.getRealizedPnl()>=0?GREEN:RED);
            else{
                line(c,"Tahmini net P/L",fmt.format(p.getUnrealizedPnl())+" USDT",p.getUnrealizedPnl()>=0?GREEN:RED);
                Button close=button("GÜNCEL FİYATTAN KAPAT");
                close.setOnClickListener(v->{synchronized(sharedWallet){JSONObject t=find(p.symbol);if(t==null){feedback.setText("Güncel fiyat henüz alınmadı.");return;}try{paper.close(p,t.optDouble("lastPrice"));syncSpotPaperTrade(p);rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();render();}catch(Exception ex){feedback.setText("Pozisyon kapatılamadı.");}}});
                c.addView(close);
            }
            content.addView(c);
        }
        if(!any)content.addView(txt("Henüz demo pozisyon yok. Yukarıdan sanal işlem açabilirsin.",12,MUTED,false));
        Button refresh=button("FİYATLARI YENİLE");refresh.setOnClickListener(v->loadTickers());content.addView(refresh);
        LinearLayout backupCard=card();
        backupCard.addView(txt("IRIS YEDEKLEME / GERİ YÜKLEME",12,WHITE,true));
        backupCard.addView(txt("Demo portföyü, işlem kanıtları, risk durumu ve öğrenme günlüklerini çevrimdışı JSON dosyasına aktar.",10,MUTED,false));
        Button exportBackup=button("YEDEK DOSYASI OLUŞTUR");backupCard.addView(exportBackup);exportBackup.setOnClickListener(v->exportIrisBackup());
        Button importBackup=button("YEDEKTEN GERİ YÜKLE");backupCard.addView(importBackup);importBackup.setOnClickListener(v->importIrisBackup());
        content.addView(backupCard);
        Button reset=button("SPOT GEÇMİŞİNİ SIFIRLA");
        reset.setOnClickListener(v->new android.app.AlertDialog.Builder(MainActivity.this)
                .setTitle("Spot geçmişini sıfırla")
                .setMessage("Kapanmış Spot işlem kayıtları listeden temizlenecek. Ortak kasadaki bakiye, gerçekleşmiş kâr/zarar ve açık Spot/Futures pozisyonları korunacak. Devam edilsin mi?")
                .setNegativeButton("VAZGEÇ",null)
                .setPositiveButton("SIFIRLA",(dialog,which)->{
                    try{paper.clearClosedHistory();rebuildSharedWallet();prefs.edit().putString("paper_state",paper.exportState()).putString("shared_demo_wallet_state",sharedWallet.exportState()).apply();render();}
                    catch(Exception ex){new android.app.AlertDialog.Builder(MainActivity.this).setMessage(ex.getMessage()).setPositiveButton("TAMAM",null).show();}
                }).show());
        content.addView(reset);
    }

    private void exportIrisBackup(){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE,"IRIS-demo-yedegi-"+new SimpleDateFormat("yyyyMMdd-HHmm",Locale.US).format(new Date())+".json");
        startActivityForResult(i,7301);
    }
    private void importIrisBackup(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/json"); startActivityForResult(i,7302);
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK||data==null||data.getData()==null)return; Uri uri=data.getData();
        if(requestCode==7301){
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){ if(out==null)throw new java.io.IOException("Dosya açılamadı."); syncDemoLearningLedger(); out.write(IrisBackupManager.create(this).toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8)); out.flush(); Toast.makeText(this,"IRIS yedeği oluşturuldu.",Toast.LENGTH_LONG).show(); }
            catch(Exception e){Toast.makeText(this,"Yedek oluşturulamadı: "+e.getMessage(),Toast.LENGTH_LONG).show();}
        }else if(requestCode==7302){
            new AlertDialog.Builder(this).setTitle("IRIS yedeğini geri yükle").setMessage("Mevcut demo ve öğrenme verileri yedekteki verilerle değiştirilecek. Önce mevcut durumun için yedek al. Devam edilsin mi?").setNegativeButton("VAZGEÇ",null).setPositiveButton("GERİ YÜKLE",(d,w)->{
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){ if(in==null)throw new java.io.IOException("Dosya okunamadı."); java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n; while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>5*1024*1024)throw new java.io.IOException("Yedek dosyası çok büyük.");} int count=IrisBackupManager.restore(this,new JSONObject(new String(b.toByteArray(),java.nio.charset.StandardCharsets.UTF_8))); Toast.makeText(this,"Yedek geri yüklendi ("+count+" alan). IRIS yeniden başlatılıyor.",Toast.LENGTH_LONG).show(); recreate(); }
                catch(Exception e){Toast.makeText(this,"Geri yükleme başarısız: "+e.getMessage(),Toast.LENGTH_LONG).show();}
            }).show();
        }
    }
    private void riskPage(){
        heading("RİSK / POZİSYON HESAPLAYICI");LinearLayout c=card();
        EditText balance=field("Toplam bakiye (USDT)");EditText risk=field("İşlem başına risk (%)");EditText entry=field("Giriş fiyatı");EditText stop=field("Stop fiyatı");
        c.addView(balance);c.addView(risk);c.addView(entry);c.addView(stop);Button calc=button("POZİSYON BOYUTUNU HESAPLA");c.addView(calc);
        TextView result=txt("Sonuç burada gösterilir.",12,CYAN,true);c.addView(result);calc.setOnClickListener(v->{try{double b=Double.parseDouble(balance.getText().toString()),rp=Double.parseDouble(risk.getText().toString()),en=Double.parseDouble(entry.getText().toString()),st=Double.parseDouble(stop.getText().toString());RiskCalculator.Result rr=RiskCalculator.calculate(b,rp,en,st,0.1,0.1);result.setText("Risk bütçesi: "+fmt.format(rr.riskBudget)+" USDT\nMiktar: "+fmt.format(rr.quantity)+"\nPozisyon büyüklüğü: "+fmt.format(rr.notional)+" USDT\nStop mesafesi: %"+fmt.format(rr.stopDistancePercent)+"\nKomisyon/kayma payı dahil yaklaşık hesap.");}catch(Exception ex){result.setText("Geçerli değer gir. İşlem riski en fazla %5 olabilir; giriş ve stop farklı olmalı.");}});content.addView(c);
        content.addView(txt("Hesaplama komisyon, kayma ve ani fiyat boşluklarını içermez. Pozisyon miktarı tek başına güvenli işlem anlamına gelmez.",10,MUTED,false));
    }
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setInputType(8194);return e;}
    @Override protected void onDestroy(){super.onDestroy();handler.removeCallbacks(refreshLoop);handler.removeCallbacks(autoScanLoop);handler.removeCallbacks(autoFuturesLoop);handler.removeCallbacks(liveChartLoop);handler.removeCallbacks(futuresPriceLoop);worker.shutdownNow();}
}