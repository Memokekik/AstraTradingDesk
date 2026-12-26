package com.astra.tradingdesk;

import com.astra.tradingdesk.core.TechnicalAnalysis;
import com.astra.tradingdesk.core.RiskCalculator;
import com.astra.tradingdesk.core.PaperTradingEngine;
import com.astra.tradingdesk.core.PatternDetector;
import com.astra.tradingdesk.core.PriceActionAnalysis;
import com.astra.tradingdesk.core.SmartMoneyAnalysis;
import com.astra.tradingdesk.core.BacktestEngine;

import android.app.*;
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
    private final PaperTradingEngine paper=new PaperTradingEngine();
    private LinearLayout root, content, nav;
    private TextView status, backNav;
    private RefreshScrollView scrollContainer;
    private boolean analysisVisible=false, refreshScanAfterTickerLoad=false;
    private String page="PİYASA", interval="1h", selected="BTCUSDT", marketFilter="TÜMÜ";
    private EditText search;
    private boolean busy=false;
    private CandleChartView liveChart;
    private TextView liveQuote;
    private boolean liveFetchBusy=false;
    private String liveSymbol="";
    private long liveOpenTime=-1L;
    private final DecimalFormat fmt=new DecimalFormat("#,##0.########");
    private final Runnable refreshLoop=new Runnable(){public void run(){loadTickers();handler.postDelayed(this,30000);}};
    private final Runnable autoScanLoop=new Runnable(){public void run(){scanOneHourMarket();handler.postDelayed(this,300000);}};
    private final Runnable liveChartLoop=new Runnable(){public void run(){
        if(liveChart==null||!page.equals("TARAMA")||!selected.equals(liveSymbol)||liveFetchBusy)return;
        liveFetchBusy=true;final String symbol=liveSymbol,frame=interval;
        worker.execute(()->{try{
            JSONArray rows=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval="+frame+"&limit=2"));
            if(rows.length()>0){JSONArray k=rows.getJSONArray(rows.length()-1);long openTime=k.getLong(0);double op=k.getDouble(1),hi=k.getDouble(2),lo=k.getDouble(3),cl=k.getDouble(4),vol=k.getDouble(5);
                runOnUiThread(()->{if(liveChart!=null&&page.equals("TARAMA")&&selected.equals(symbol)){liveChart.updateLiveCandle(openTime,op,hi,lo,cl,vol);if(liveQuote!=null)liveQuote.setText("● CANLI  "+fmt.format(cl)+" USDT  •  Mum içi fiyat güncelleniyor");}});
            }
        }catch(Exception ignored){}finally{liveFetchBusy=false;if(liveChart!=null&&page.equals("TARAMA")&&selected.equals(symbol))handler.postDelayed(this,2500);}});
    }};

    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);prefs=getSharedPreferences("astra_local",MODE_PRIVATE);String saved=prefs.getString("watchlist","");if(!saved.isEmpty())watch.addAll(Arrays.asList(saved.split(",")));paper.restoreState(prefs.getString("paper_state",""));createAlertChannel();requestAlertPermission();buildShell();loadTickers();handler.postDelayed(refreshLoop,30000);}
    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable rounded(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));if(stroke>0)d.setStroke(dp(1),stroke);return d;}
    private void buildShell(){
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(dp(18),dp(8),dp(18),dp(8));setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{root.setPadding(dp(18),insets.getSystemWindowInsetTop()+dp(8),dp(18),insets.getSystemWindowInsetBottom()+dp(8));return insets;});
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setPadding(0,dp(8),0,dp(14));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);
        TextView logo=txt("IRIS",27,RED,true);logo.setLetterSpacing(0.10f);brand.addView(logo);
        brand.addView(txt("TRADING INTELLIGENCE  /  BINANCE SPOT",9,MUTED,true));
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView live=txt("● CANLI",10,GREEN,true);live.setPadding(dp(10),dp(8),dp(10),dp(8));live.setBackground(rounded(Color.rgb(10,42,43),GREEN));top.addView(live);
        backNav=txt("‹ GERİ",11,CYAN,true);backNav.setPadding(dp(10),dp(8),dp(2),dp(8));backNav.setVisibility(View.GONE);backNav.setOnClickListener(v->navigateBack());top.addView(backNav);
        root.addView(top);
        status=txt("Binance Spot verileri bekleniyor…",10,MUTED,false);status.setPadding(dp(2),0,0,dp(14));root.addView(status);
        scrollContainer=new RefreshScrollView(this);scrollContainer.setFillViewport(true);scrollContainer.setClipToPadding(false);scrollContainer.setVerticalScrollBarEnabled(false);content=new LinearLayout(this);content.setOrientation(1);content.setPadding(0,0,0,dp(18));scrollContainer.addView(content);
        root.addView(scrollContainer,new LinearLayout.LayoutParams(-1,0,1));
        nav=null;page="PİYASA";render();
    }
    private void buildNavSelection(){ /* Tek ekranlı yeni akışta alt menü yok. */ }
    private class RefreshScrollView extends ScrollView {
        private float downY; private boolean startedAtTop;
        RefreshScrollView(android.content.Context context){super(context);}
        @Override public boolean onTouchEvent(android.view.MotionEvent event){
            if(event.getAction()==android.view.MotionEvent.ACTION_DOWN){downY=event.getY();startedAtTop=getScrollY()<=0;}
            boolean handled=super.onTouchEvent(event);
            if(event.getAction()==android.view.MotionEvent.ACTION_UP && startedAtTop && event.getY()-downY>dp(88)) refreshPageData();
            return handled;
        }
    }
    private void refreshPageData(){
        if(busy){status.setText("↻ Yenileme zaten sürüyor…");return;}
        status.setText("↻ Piyasa verileri yenileniyor…");
        refreshScanAfterTickerLoad="SONUÇLAR".equals(page)||("TARAMA".equals(page)&&!analysisVisible);
        loadTickers();
    }
    private void navigateBack(){
        if(analysisVisible){analysisVisible=false;stopLiveChart();page="SONUÇLAR";render();return;}
        if(!"PİYASA".equals(page)){page="PİYASA";render();return;}
        super.onBackPressed();
    }
    @Override public void onBackPressed(){if(analysisVisible||!"PİYASA".equals(page)){navigateBack();}else{super.onBackPressed();}}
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
            runOnUiThread(()->{tickers.clear();tickers.addAll(top);for(JSONObject item:top){try{paper.updatePrice(item.optString("symbol"),item.optDouble("lastPrice"));}catch(Exception ignored){}}prefs.edit().putString("paper_state",paper.exportState()).apply();busy=false;status.setText("● CANLI  •  "+top.size()+" USDT paritesi  •  30 sn otomatik yenileme");if(refreshScanAfterTickerLoad){refreshScanAfterTickerLoad=false;scanOneHourMarket();}else if(!analysisVisible)render();});
        }catch(Exception e){runOnUiThread(()->{busy=false;status.setText("Bağlantı hatası: "+e.getMessage());});}});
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
    private void render(){if(backNav!=null)backNav.setVisibility((analysisVisible||!"PİYASA".equals(page))?View.VISIBLE:View.GONE);if(scrollContainer!=null)scrollContainer.scrollTo(0,0);content.removeAllViews();switch(page){case "SONUÇLAR":resultsPage();break;case "TARAMA":scanPage();break;default:analysisVisible=false;homePage();break;}}
    /** Animated IRIS scanner: a stylized eye with rotating red scan rings. */
    private class IrisScanView extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF oval=new RectF();
        private boolean scanning=false;
        private final long started=SystemClock.uptimeMillis();
        IrisScanView(android.content.Context context){super(context);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        void setScanning(boolean value){scanning=value;invalidate();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float cx=getWidth()/2f,cy=getHeight()/2f;
            float unit=dp(1),base=Math.min(getWidth()*0.31f,getHeight()*0.40f);
            long elapsed=SystemClock.uptimeMillis()-started;
            float phase=(elapsed%2400L)/2400f;
            float pulse=(float)(0.5+0.5*Math.sin(elapsed/420.0));
            p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(13,8,18));canvas.drawCircle(cx,cy,base*1.30f,p);
            p.setStyle(Paint.Style.STROKE);
            for(int i=0;i<4;i++){
                float wave=(phase+i*0.25f)%1f;
                float radius=base*(0.72f+wave*0.68f);
                p.setColor(Color.argb((int)(scanning?170*(1-wave):75*(1-wave)),255,28,55));
                p.setStrokeWidth((scanning?2.0f:1.1f)*unit);canvas.drawCircle(cx,cy,radius,p);
            }
            p.setColor(Color.argb(scanning?220:130,255,35,62));p.setStrokeWidth(2.2f*unit);
            oval.set(cx-base*1.17f,cy-base*1.17f,cx+base*1.17f,cy+base*1.17f);
            canvas.drawArc(oval,(elapsed/8f)%360f,scanning?105:65,false,p);
            canvas.drawArc(oval,(elapsed/8f+180f)%360f,scanning?55:30,false,p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(40,8,20));canvas.drawCircle(cx,cy,base*0.63f,p);
            p.setStyle(Paint.Style.STROKE);p.setColor(Color.rgb(255,54,78));p.setStrokeWidth(2.4f*unit);
            oval.set(cx-base*0.55f,cy-base*0.29f,cx+base*0.55f,cy+base*0.29f);canvas.drawOval(oval,p);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.rgb(190,12,42));canvas.drawCircle(cx,cy,base*0.25f,p);
            p.setColor(Color.rgb(12,4,12));canvas.drawCircle(cx,cy,base*0.13f,p);
            p.setColor(Color.argb((int)(130+100*pulse),255,70,88));canvas.drawCircle(cx-base*0.07f,cy-base*0.08f,base*0.045f,p);
            if(scanning){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f*unit);p.setColor(Color.argb(150,255,35,60));
                canvas.drawLine(cx-base*1.45f,cy,cx+base*1.45f,cy,p);
                canvas.drawLine(cx,cy-base*1.45f,cx,cy+base*1.45f,p);
            }
            postInvalidateDelayed(scanning?32:70);
        }
    }

    private void homePage(){
        analysisVisible=false;
        LinearLayout intro=card();intro.setPadding(dp(18),dp(18),dp(18),dp(18));
        intro.addView(txt("IRIS YAPAY ZEKÂ ASİSTANI",10,RED,true));
        TextView headline=txt("Piyasayı IRIS analiz etsin.",24,WHITE,true);headline.setPadding(0,dp(10),0,dp(8));intro.addView(headline);
        intro.addView(txt("Binance Spot • 1 saatlik kapanmış mumlar • Price Action + SMC + formasyon analizi",12,MUTED,false));content.addView(intro);
        View space=new View(this);content.addView(space,new LinearLayout.LayoutParams(1,dp(8)));
        IrisScanView iris=new IrisScanView(this);iris.setScanning(scanBusy);iris.setOnClickListener(v->{if(!scanBusy)scanOneHourMarket();});
        iris.setContentDescription("IRIS yapay zekâ taramasını başlat");
        content.addView(iris,new LinearLayout.LayoutParams(-1,dp(238)));
        TextView irisName=txt("I R I S",18,RED,true);irisName.setGravity(Gravity.CENTER);irisName.setLetterSpacing(0.24f);content.addView(irisName);
        TextView irisState=txt(scanBusy?"PİYASA TARAMASI SÜRÜYOR":"BAŞLAMAK İÇİN IRIS'E DOKUN",10,MUTED,true);irisState.setGravity(Gravity.CENTER);irisState.setPadding(0,dp(5),0,dp(14));content.addView(irisState);
        TextView hint=txt("IRIS, en yüksek hacimli 60 USDT paritesini tarar ve en güçlü 10 adayı sıralar.",11,MUTED,false);hint.setGravity(Gravity.CENTER);hint.setPadding(dp(4),0,dp(4),dp(18));content.addView(hint);
        Button chat=button("🎙  IRIS İLE KONUŞ  •  YAPAY ZEKÂ AJANI");chat.setTextColor(WHITE);chat.setAllCaps(false);chat.setBackground(rounded(Color.rgb(44,13,28),RED));chat.setOnClickListener(v->startActivity(new android.content.Intent(this,AgentActivity.class)));LinearLayout.LayoutParams chatP=new LinearLayout.LayoutParams(-1,dp(52));chatP.bottomMargin=dp(12);content.addView(chat,chatP);
        LinearLayout quick=card();line(quick,"Piyasa","Binance Spot",WHITE);line(quick,"Zaman dilimi","1 Saat",CYAN);line(quick,"Tarama evreni","En yüksek hacimli 60 uygun USDT paritesi",WHITE);line(quick,"Emir modu","Sadece analiz • Otomatik emir yok",GREEN);content.addView(quick);
        if(!scanCandidates.isEmpty()){heading("SON TARAMA");for(int i=0;i<Math.min(3,scanCandidates.size());i++)content.addView(candidateRow(scanCandidates.get(i),i+1));TextView more=txt("İlk 10 sonucu görüntüle →",12,CYAN,true);more.setPadding(dp(4),dp(10),0,dp(8));more.setOnClickListener(v->{page="SONUÇLAR";render();});content.addView(more);}
    }
    private class ScanCandidate{String symbol,verdict,pattern,reason;double price,change,volumeRatio,rsi;int score;Analysis analysis;}
    private LinearLayout candidateRow(ScanCandidate item,int rank){
        int signalColor="AL".equals(item.verdict)?GREEN:"SAT".equals(item.verdict)?RED:CYAN;
        LinearLayout tile=new LinearLayout(this);tile.setOrientation(0);tile.setGravity(Gravity.CENTER_VERTICAL);tile.setPadding(dp(13),dp(14),dp(13),dp(14));
        tile.setBackground(rounded(Color.rgb(15,22,39),signalColor));tile.setElevation(dp(3));
        LinearLayout rankBox=new LinearLayout(this);rankBox.setGravity(Gravity.CENTER);rankBox.setBackground(rounded(Color.rgb(31,20,48),Color.rgb(139,78,255)));
        TextView number=txt(String.format(Locale.US,"%02d",rank),15,Color.rgb(190,145,255),true);rankBox.addView(number);
        tile.addView(rankBox,new LinearLayout.LayoutParams(dp(42),dp(48)));
        LinearLayout details=new LinearLayout(this);details.setOrientation(1);details.setPadding(dp(12),0,dp(4),0);
        details.addView(txt(item.symbol.replace("USDT","")+" / USDT",15,WHITE,true));
        details.addView(txt(item.pattern==null||item.pattern.trim().isEmpty()?"Formasyon teyidi bekleniyor":item.pattern,10,MUTED,false));
        TextView volume=txt(String.format(Locale.US,"HACİM  %.2fx",item.volumeRatio),9,CYAN,true);volume.setPadding(0,dp(5),0,0);details.addView(volume);
        tile.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout right=new LinearLayout(this);right.setOrientation(1);right.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        right.addView(txt(fmt.format(item.price)+" USDT",12,WHITE,true));
        right.addView(txt(String.format(Locale.US,"%+.2f%%",item.change),10,item.change>=0?GREEN:RED,true));
        TextView verdict=txt(item.verdict+"  "+(item.score>=0?"+":"")+item.score,10,signalColor,true);verdict.setGravity(Gravity.RIGHT);verdict.setPadding(dp(7),dp(5),dp(7),dp(5));verdict.setBackground(rounded(Color.rgb(27,31,47),signalColor));
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-2,-2);vp.topMargin=dp(5);right.addView(verdict,vp);
        tile.addView(right);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.bottomMargin=dp(9);tile.setLayoutParams(params);
        tile.setOnClickListener(v->{selected=item.symbol;interval="1h";page="TARAMA";analysisVisible=true;showAnalysis(item.analysis);});return tile;
    }
    private void resultsPage(){
        analysisVisible=false;
        LinearLayout intro=card();intro.setPadding(dp(16),dp(16),dp(16),dp(16));intro.setBackground(rounded(Color.rgb(24,14,39),Color.rgb(143,75,255)));
        intro.addView(txt("IRIS  /  AKILLI TARAMA",10,Color.rgb(190,145,255),true));
        intro.addView(txt("EN GÜÇLÜ 10 COİN",21,WHITE,true));
        intro.addView(txt("1 saatlik kapanmış mumlar • 60 yüksek hacimli aday • Teknik puana göre sıralama",10,MUTED,false));content.addView(intro);
        TextView refreshHint=txt("↓ Yenilemek için listeyi aşağı çek",9,MUTED,false);refreshHint.setPadding(dp(2),dp(8),0,dp(10));content.addView(refreshHint);
        if(scanBusy)content.addView(txt("Tarama devam ediyor…",12,CYAN,true));
        if(scanCandidates.isEmpty()){content.addView(txt("Henüz tarama sonucu yok. Ana ekrandaki Yapay Zekâ düğmesine bas.",12,MUTED,false));return;}
        for(int i=0;i<Math.min(10,scanCandidates.size());i++)content.addView(candidateRow(scanCandidates.get(i),i+1));
    }
    private LinearLayout statTile(String label,String value,int color){
        LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(12),dp(11),dp(12),dp(11));tile.setBackground(rounded(PANEL,Color.rgb(31,47,68)));
        tile.addView(txt(label,9,MUTED,true));TextView v=txt(value,16,color,true);v.setPadding(0,dp(5),0,0);tile.addView(v);return tile;
    }
    private void marketPage(){
        heading("PİYASA KOKPİTİ");
        JSONObject btc=find("BTCUSDT"),eth=find("ETHUSDT");
        double totalVolume=0;int up=0,down=0;
        for(JSONObject o:tickers){totalVolume+=o.optDouble("quoteVolume");double change=o.optDouble("priceChangePercent");if(change>0)up++;else if(change<0)down++;}
        LinearLayout row1=new LinearLayout(this);row1.setOrientation(0);
        LinearLayout btcTile=statTile("BITCOIN / USDT",btc==null?"—":fmt.format(btc.optDouble("lastPrice")),CYAN);
        LinearLayout ethTile=statTile("ETHEREUM / USDT",eth==null?"—":fmt.format(eth.optDouble("lastPrice")),CYAN);
        row1.addView(btcTile,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(0,-2,1);ep.setMargins(dp(8),0,0,0);row1.addView(ethTile,ep);content.addView(row1);
        LinearLayout row2=new LinearLayout(this);row2.setOrientation(0);row2.setPadding(0,dp(8),0,0);
        row2.addView(statTile("YÜKSELEN",String.valueOf(up),GREEN),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams dp2=new LinearLayout.LayoutParams(0,-2,1);dp2.setMargins(dp(8),0,0,0);row2.addView(statTile("DÜŞEN",String.valueOf(down),RED),dp2);
        LinearLayout.LayoutParams row2p=new LinearLayout.LayoutParams(-1,-2);row2p.bottomMargin=dp(8);content.addView(row2,row2p);
        LinearLayout volume=card();line(volume,"24 saatlik toplam USDT hacmi",totalVolume>=1_000_000_000?String.format(Locale.US,"%.2fB USDT",totalVolume/1_000_000_000):String.format(Locale.US,"%.2fM USDT",totalVolume/1_000_000),CYAN);content.addView(volume);
        heading("SPOT PARİTELERİ");
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Coin veya parite ara…");search.setTextSize(14);search.setPadding(dp(13),dp(11),dp(13),dp(11));search.setBackground(rounded(PANEL,Color.rgb(31,47,68)));content.addView(search);
        LinearLayout filters=new LinearLayout(this);filters.setOrientation(0);filters.setPadding(0,dp(9),0,dp(9));
        String[] modes={"TÜMÜ","YÜKSELEN","DÜŞEN","İZLENEN"};
        LinearLayout list=new LinearLayout(this);list.setOrientation(1);
        TextView count=txt("",10,MUTED,false);
        Runnable draw=()->{
            list.removeAllViews();String q=search.getText().toString().toUpperCase(Locale.ROOT);int n=0;
            for(JSONObject o:tickers){
                String sym=o.optString("symbol");double change=o.optDouble("priceChangePercent");
                if(!sym.contains(q))continue;
                if("YÜKSELEN".equals(marketFilter)&&change<=0)continue;
                if("DÜŞEN".equals(marketFilter)&&change>=0)continue;
                if("İZLENEN".equals(marketFilter)&&!watch.contains(sym))continue;
                list.addView(tickerRow(o));if(++n>=100)break;
            }
            count.setText(n+" parite gösteriliyor  •  hacme göre sıralı");
            if(n==0)list.addView(txt("Bu filtrede eşleşen parite bulunamadı.",12,MUTED,false));
        };
        for(String mode:modes){
            TextView chip=txt(mode,9,mode.equals(marketFilter)?CYAN:MUTED,true);chip.setGravity(Gravity.CENTER);chip.setPadding(dp(9),dp(9),dp(9),dp(9));
            if(mode.equals(marketFilter))chip.setBackground(rounded(Color.rgb(8,48,57),0));
            chip.setOnClickListener(v->{marketFilter=mode;for(int i=0;i<filters.getChildCount();i++){TextView c=(TextView)filters.getChildAt(i);boolean active=c.getText().toString().equals(marketFilter);c.setTextColor(active?CYAN:MUTED);c.setBackground(active?rounded(Color.rgb(8,48,57),0):rounded(BG,0));}draw.run();});
            filters.addView(chip,new LinearLayout.LayoutParams(0,dp(36),1));
        }
        content.addView(filters);content.addView(count);content.addView(list);        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){draw.run();}public void afterTextChanged(Editable e){}});draw.run();
        Button ref=button("↻  PİYASAYI YENİLE");ref.setOnClickListener(v->loadTickers());content.addView(ref);
    }
    private LinearLayout tickerRow(JSONObject o){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(dp(10),dp(11),dp(10),dp(11));
        String sym=o.optString("symbol"),base=sym.replace("USDT","");double ch=o.optDouble("priceChangePercent");
        LinearLayout identity=new LinearLayout(this);identity.setOrientation(1);
        TextView a=txt(base,14,WHITE,true);TextView pair=txt("USDT SPOT",9,MUTED,false);identity.addView(a);identity.addView(pair);
        TextView b=txt(fmt.format(o.optDouble("lastPrice")),12,WHITE,true);b.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        TextView c=txt(String.format(Locale.US,"%+.2f%%",ch),11,ch>=0?GREEN:RED,true);c.setGravity(Gravity.CENTER);
        c.setPadding(dp(8),dp(6),dp(8),dp(6));c.setBackground(rounded(ch>=0?Color.rgb(8,48,42):Color.rgb(55,22,36),0));
        r.addView(identity,new LinearLayout.LayoutParams(0,-2,1.0f));r.addView(b,new LinearLayout.LayoutParams(0,-2,1.25f));r.addView(c);
        View divider=new View(this);divider.setBackgroundColor(Color.rgb(26,37,54));
        LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(1);wrap.addView(r);wrap.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        wrap.setOnClickListener(v->{selected=sym;page="TARAMA";render();buildNavSelection();});return wrap;
    }
    private JSONObject find(String s){for(JSONObject o:tickers)if(s.equals(o.optString("symbol")))return o;return null;}
    private void scanPage(){
        analysisVisible=false;stopLiveChart();
        TextView back=txt("← EN İYİ 10 COİNE DÖN",11,CYAN,true);back.setPadding(0,dp(4),0,dp(12));back.setOnClickListener(v->{page="SONUÇLAR";render();});content.addView(back);
        TextView wait=txt(selected+" / 1 SAATLİK GRAFİK YÜKLENİYOR…",11,MUTED,false);content.addView(wait);
        worker.execute(()->{try{JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+selected+"&interval=1h&limit=200"));Analysis a=analyze(k);runOnUiThread(()->showAnalysis(a));}catch(Exception e){runOnUiThread(()->wait.setText("Analiz alınamadı: "+e.getMessage()));}});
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
            for(JSONObject ticker:candidates){
                String symbol=ticker.optString("symbol");
                try{
                    JSONArray candles=new JSONArray(get("/api/v3/klines?symbol="+symbol+"&interval=1h&limit=120"));
                    if(closedKlineCount(candles)<60)continue;
                    Analysis a=analyze(candles);ScanCandidate item=new ScanCandidate();item.symbol=symbol;item.verdict=a.verdict;item.price=a.price;item.change=ticker.optDouble("priceChangePercent");item.volumeRatio=a.volRatio;item.rsi=a.rsi;item.score=a.score;item.pattern=a.pattern;item.reason=a.reason;item.analysis=a;found.add(item);
                }catch(Exception ignored){}
                try{Thread.sleep(120);}catch(InterruptedException e){Thread.currentThread().interrupt();break;}
            }
            Collections.sort(found,(x,y)->{int rankX="AL".equals(x.verdict)?2:"BEKLE".equals(x.verdict)?1:0;int rankY="AL".equals(y.verdict)?2:"BEKLE".equals(y.verdict)?1:0;if(rankX!=rankY)return Integer.compare(rankY,rankX);return Integer.compare(y.score,x.score);});
            ArrayList<ScanCandidate> top=new ArrayList<>(found.subList(0,Math.min(10,found.size())));
            runOnUiThread(()->{scanCandidates.clear();scanCandidates.addAll(top);scanResults.clear();for(ScanCandidate x:top)scanResults.add(x.symbol+" • "+x.verdict+" • puan "+x.score);scanBusy=false;page="SONUÇLAR";status.setText("IRIS taramayı tamamladı • "+found.size()+" parite analiz edildi • en iyi 10 sıralandı");render();});
        });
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
    private static class Analysis{double price,rsi,ema9,ema21,ema50,macd,signal,upper,lower,volRatio,atr,support,resistance;double[] opens,highs,lows,closes,volumes;String verdict,reason,pattern,structure,candleSignal,event;SmartMoneyAnalysis.Result smc;List<PatternDetector.Result> patterns=Collections.emptyList();int score;}
    // Binance kline index 6 is close time (milliseconds). Keep a candle only after it has closed.
    private int closedKlineCount(JSONArray klines)throws Exception{
        int count=klines.length();long now=System.currentTimeMillis();
        while(count>0&&klines.getJSONArray(count-1).getLong(6)>=now)count--;
        return count;
    }
    private Analysis analyze(JSONArray k)throws Exception{
        // Binance son mum henüz açık olabilir; yalnızca kapanmış mumları kullan.
        int n=closedKlineCount(k);
        if(n<60)throw new Exception("Analiz için en az 60 kapanmış mum gerekli.");
        double[] o=new double[n],c=new double[n],vol=new double[n],high=new double[n],low=new double[n];
        for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);o[i]=x.getDouble(1);high[i]=x.getDouble(2);low[i]=x.getDouble(3);c[i]=x.getDouble(4);vol[i]=x.getDouble(5);}
        TechnicalAnalysis.Result r=TechnicalAnalysis.analyze(c,vol);
        Analysis a=new Analysis();a.opens=o;a.highs=high;a.lows=low;a.closes=c;a.volumes=vol;a.price=r.lastPrice;a.rsi=r.rsi14;a.ema9=r.ema9;a.ema21=r.ema21;a.ema50=r.ema50;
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
        a.score=r.score+pa.score+patternScore+a.smc.score;
        ArrayList<String> why=new ArrayList<>(r.reasons);why.addAll(pa.reasons);why.addAll(a.smc.reasons);
        if(pattern!=null)why.add(pattern.name+" • "+pattern.status+" • "+pattern.bias+(pattern.confirmed?" teyitli formasyon puana dahil edildi":" henüz puana dahil edilmedi"));
        boolean overbought=r.rsi14>=80;
        boolean overextended=r.lastPrice>r.bollingerUpper;
        boolean hardBear=pattern!=null&&"NEGATİF".equals(pattern.bias)&&pa.score<=0;
        boolean hardBull=pattern!=null&&"POZİTİF".equals(pattern.bias)&&pa.score>=0;
        if(overbought)why.add("RSI 80 üzerinde: yeni AL için aşırı alım filtresi");
        if(overextended)why.add("Fiyat üst Bollinger bandı üzerinde: kovalamaca riski");
        if(hardBear)why.add("Negatif formasyon ve zayıf Price Action: AL engellendi");
        if(hardBull)why.add("Pozitif formasyon ve güçlü Price Action: SAT engellendi");
        a.verdict=(a.score>=4&&!overbought&&!(overextended&&!pa.bullishBreakout)&&!hardBear)?"AL":
                (a.score<=-4&&!hardBull)?"SAT":"BEKLE";
        a.reason=String.join(" • ",why);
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
    private void stopLiveChart(){handler.removeCallbacks(liveChartLoop);liveChart=null;liveQuote=null;liveSymbol="";liveOpenTime=-1L;}
    private void startLiveChart(){stopLiveChart();liveSymbol=selected;handler.post(liveChartLoop);}
    private void showAnalysis(Analysis a){
        analysisVisible=true;stopLiveChart();content.removeAllViews();heading(selected+"  /  "+interval.toUpperCase(Locale.ROOT));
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
        Button back=button("10 COİN LİSTESİNE DÖN");back.setOnClickListener(vw->{analysisVisible=false;stopLiveChart();page="SONUÇLAR";render();});content.addView(back);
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
    private void paperPage(){
        heading("DEMO / SANAL İŞLEM");
        content.addView(txt("Yalnızca sanal portföy. Binance'e emir gönderilmez; gerçek bakiye kullanılmaz.",10,MUTED,false));
        LinearLayout form=card();
        EditText symbol=field("Parite (örn. BTCUSDT)");symbol.setText(selected);
        EditText qty=field("Miktar (coin)");EditText entry=field("Giriş fiyatı");EditText stop=field("Stop fiyatı");EditText target=field("Kâr hedefi");
        form.addView(symbol);form.addView(qty);form.addView(entry);form.addView(stop);form.addView(target);
        Button open=button("SANAL POZİSYON AÇ");form.addView(open);
        TextView feedback=txt("Örnek: giriş 100, stop 97, hedef 106.",11,CYAN,false);form.addView(feedback);
        open.setOnClickListener(v->{try{
            String pair=symbol.getText().toString().trim().toUpperCase(Locale.ROOT);
            double q=Double.parseDouble(qty.getText().toString()),en=Double.parseDouble(entry.getText().toString());
            double sl=Double.parseDouble(stop.getText().toString()),tp=Double.parseDouble(target.getText().toString());
            PaperTradingEngine.Position p=paper.openLong(pair,q,en,sl,tp,0.1);
            prefs.edit().putString("paper_state",paper.exportState()).apply();            feedback.setText("Demo pozisyon açıldı: "+p.symbol+" • "+fmt.format(p.quantity)+" adet");
            render();
        }catch(Exception ex){feedback.setText("Bilgileri kontrol et. Long işlemde stop girişin altında, hedef üstünde olmalı.");}});
        content.addView(form);
        heading("SANAL PORTFÖY");
        line(content,"Gerçekleşen net P/L",fmt.format(paper.getRealizedTotal())+" USDT",paper.getRealizedTotal()>=0?GREEN:RED);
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
                close.setOnClickListener(v->{JSONObject t=find(p.symbol);if(t==null){feedback.setText("Güncel fiyat henüz alınmadı.");return;}try{paper.close(p,t.optDouble("lastPrice"));prefs.edit().putString("paper_state",paper.exportState()).apply();render();}catch(Exception ex){feedback.setText("Pozisyon kapatılamadı.");}});
                c.addView(close);
            }
            content.addView(c);
        }
        if(!any)content.addView(txt("Henüz demo pozisyon yok. Yukarıdan sanal işlem açabilirsin.",12,MUTED,false));
        Button refresh=button("FİYATLARI YENİLE");refresh.setOnClickListener(v->loadTickers());content.addView(refresh);
    }

    private void riskPage(){
        heading("RİSK / POZİSYON HESAPLAYICI");LinearLayout c=card();
        EditText balance=field("Toplam bakiye (USDT)");EditText risk=field("İşlem başına risk (%)");EditText entry=field("Giriş fiyatı");EditText stop=field("Stop fiyatı");
        c.addView(balance);c.addView(risk);c.addView(entry);c.addView(stop);Button calc=button("POZİSYON BOYUTUNU HESAPLA");c.addView(calc);
        TextView result=txt("Sonuç burada gösterilir.",12,CYAN,true);c.addView(result);calc.setOnClickListener(v->{try{double b=Double.parseDouble(balance.getText().toString()),rp=Double.parseDouble(risk.getText().toString()),en=Double.parseDouble(entry.getText().toString()),st=Double.parseDouble(stop.getText().toString());RiskCalculator.Result rr=RiskCalculator.calculate(b,rp,en,st,0.1,0.1);result.setText("Risk bütçesi: "+fmt.format(rr.riskBudget)+" USDT\nMiktar: "+fmt.format(rr.quantity)+"\nPozisyon büyüklüğü: "+fmt.format(rr.notional)+" USDT\nStop mesafesi: %"+fmt.format(rr.stopDistancePercent)+"\nKomisyon/kayma payı dahil yaklaşık hesap.");}catch(Exception ex){result.setText("Geçerli değer gir. İşlem riski en fazla %5 olabilir; giriş ve stop farklı olmalı.");}});content.addView(c);
        content.addView(txt("Hesaplama komisyon, kayma ve ani fiyat boşluklarını içermez. Pozisyon miktarı tek başına güvenli işlem anlamına gelmez.",10,MUTED,false));
    }
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setInputType(8194);return e;}
    @Override protected void onDestroy(){super.onDestroy();handler.removeCallbacks(refreshLoop);handler.removeCallbacks(autoScanLoop);handler.removeCallbacks(liveChartLoop);worker.shutdownNow();}
}