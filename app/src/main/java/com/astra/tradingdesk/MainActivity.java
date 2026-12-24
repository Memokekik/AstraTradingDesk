package com.astra.tradingdesk;

import android.app.*;
import android.os.*;
import android.graphics.Color;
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
    private static final String API="https://api.binance.com";
    private final int BG=Color.rgb(7,12,24), PANEL=Color.rgb(17,26,44), MUTED=Color.rgb(145,160,183), CYAN=Color.rgb(0,220,210), GREEN=Color.rgb(0,215,145), RED=Color.rgb(255,86,112), WHITE=Color.WHITE;
    private final ExecutorService worker=Executors.newFixedThreadPool(3);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ArrayList<JSONObject> tickers=new ArrayList<>();
    private final HashSet<String> watch=new HashSet<>();
    private final ArrayList<String> signals=new ArrayList<>();
    private LinearLayout root, content, nav;
    private TextView status;
    private String page="PİYASA", interval="1h", selected="BTCUSDT";
    private EditText search;
    private boolean busy=false;
    private final DecimalFormat fmt=new DecimalFormat("#,##0.########");
    private final Runnable refreshLoop=new Runnable(){public void run(){loadTickers();handler.postDelayed(this,30000);}};

    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);buildShell();loadTickers();handler.postDelayed(refreshLoop,30000);}
    private void buildShell(){
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);root.setPadding(16,16,16,8);setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.setOrientation(0);
        TextView logo=txt("ASTRA",23,CYAN,true);top.addView(logo);
        TextView sub=txt("  TRADING DESK  /  SPOT",10,MUTED,true);top.addView(sub);root.addView(top);
        status=txt("Binance bağlantısı hazırlanıyor…",10,MUTED,false);status.setPadding(0,5,0,12);root.addView(status);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);content=new LinearLayout(this);content.setOrientation(1);sc.addView(content);
        root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        nav=new LinearLayout(this);nav.setOrientation(0);nav.setPadding(0,8,0,4);root.addView(nav);
        String[] tabs={"PİYASA","TARAMA","İZLEME","SİNYAL","RİSK"};
        for(String t:tabs){Button b=button(t);b.setTextSize(9);b.setPadding(4,8,4,8);b.setOnClickListener(v->{page=t;render();});nav.addView(b,new LinearLayout.LayoutParams(0,48,1));}
        render();
    }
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
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);if(o.optString("symbol").endsWith("USDT"))list.add(o);}
            list.sort((x,y)->Double.compare(y.optDouble("quoteVolume"),x.optDouble("quoteVolume")));
            ArrayList<JSONObject> top=new ArrayList<>(list.subList(0,Math.min(500,list.size())));
            runOnUiThread(()->{tickers.clear();tickers.addAll(top);busy=false;status.setText("● CANLI  •  "+top.size()+" USDT paritesi  •  30 sn otomatik yenileme");render();});
        }catch(Exception e){runOnUiThread(()->{busy=false;status.setText("Bağlantı hatası: "+e.getMessage());});}});
    }
    private String get(String path)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(12000);c.setRequestProperty("User-Agent","AstraTradingDesk/1.0");
        int code=c.getResponseCode();InputStream is=code>=200&&code<300?c.getInputStream():c.getErrorStream();BufferedReader r=new BufferedReader(new InputStreamReader(is));StringBuilder s=new StringBuilder();String z;while((z=r.readLine())!=null)s.append(z);r.close();c.disconnect();if(code<200||code>=300)throw new Exception("HTTP "+code);return s.toString();
    }
    private void render(){content.removeAllViews();switch(page){case "PİYASA":marketPage();break;case "TARAMA":scanPage();break;case "İZLEME":watchPage();break;case "SİNYAL":signalPage();break;case "RİSK":riskPage();break;}}
    private void marketPage(){
        heading("PİYASA ÖZETİ");
        LinearLayout stats=card();JSONObject btc=find("BTCUSDT"),eth=find("ETHUSDT");
        line(stats,"BTC / USDT",btc==null?"—":fmt.format(btc.optDouble("lastPrice"))+" USDT",CYAN);
        line(stats,"ETH / USDT",eth==null?"—":fmt.format(eth.optDouble("lastPrice"))+" USDT",CYAN);content.addView(stats);
        heading("SPOT PARİTELERİ  •  HACME GÖRE");
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(WHITE);search.setHintTextColor(MUTED);search.setHint("Coin veya parite ara…");search.setPadding(12,8,12,8);search.setBackgroundColor(PANEL);content.addView(search);
        LinearLayout list=new LinearLayout(this);list.setOrientation(1);content.addView(list);
        Runnable draw=()->{list.removeAllViews();String q=search.getText().toString().toUpperCase(Locale.ROOT);int n=0;for(JSONObject o:tickers){String sym=o.optString("symbol");if(!sym.contains(q))continue;list.addView(tickerRow(o));if(++n>=100)break;}};
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){draw.run();}public void afterTextChanged(Editable e){}});draw.run();
        Button ref=button("ŞİMDİ YENİLE");ref.setOnClickListener(v->loadTickers());content.addView(ref);
    }
    private LinearLayout tickerRow(JSONObject o){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(9,13,9,13);
        String sym=o.optString("symbol"),base=sym.replace("USDT","");double ch=o.optDouble("priceChangePercent");
        TextView a=txt(base,13,WHITE,true),b=txt(fmt.format(o.optDouble("lastPrice")),11,WHITE,false),c=txt(String.format(Locale.US,"%+.2f%%",ch),11,ch>=0?GREEN:RED,true);
        r.addView(a,new LinearLayout.LayoutParams(0,-2,1));r.addView(b,new LinearLayout.LayoutParams(0,-2,1.2f));r.addView(c);
        r.setOnClickListener(v->{selected=sym;page="TARAMA";render();});return r;
    }
    private JSONObject find(String s){for(JSONObject o:tickers)if(s.equals(o.optString("symbol")))return o;return null;}
    private void scanPage(){
        heading("AKILLI TEKNİK ANALİZ");TextView p=txt("Seçili parite: "+selected,13,CYAN,true);content.addView(p);
        LinearLayout pick=card();String[] frames={"15m","1h","4h","1d"};for(String f:frames){Button b=button(f);b.setOnClickListener(v->{interval=f;render();});pick.addView(b);}content.addView(pick);
        Button choose=button("PARİTE SEÇ");choose.setOnClickListener(v->{page="PİYASA";render();});content.addView(choose);
        TextView wait=txt("Mum verileri ve indikatörler hesaplanıyor…",11,MUTED,false);content.addView(wait);
        worker.execute(()->{try{JSONArray k=new JSONArray(get("/api/v3/klines?symbol="+selected+"&interval="+interval+"&limit=200"));Analysis a=analyze(k);runOnUiThread(()->showAnalysis(a));}catch(Exception e){runOnUiThread(()->wait.setText("Analiz alınamadı: "+e.getMessage()));}});
    }
    private static class Analysis{double price,rsi,ema9,ema21,ema50,macd,signal,upper,lower,volRatio;String verdict,reason;int score;}
    private Analysis analyze(JSONArray k)throws Exception{
        int n=k.length();double[] c=new double[n],h=new double[n],l=new double[n],vol=new double[n];
        for(int i=0;i<n;i++){JSONArray x=k.getJSONArray(i);h[i]=x.getDouble(2);l[i]=x.getDouble(3);c[i]=x.getDouble(4);vol[i]=x.getDouble(5);}
        Analysis a=new Analysis();a.price=c[n-1];a.ema9=ema(c,9);a.ema21=ema(c,21);a.ema50=ema(c,50);
        a.rsi=rsi(c,14);double fast=ema(c,12),slow=ema(c,26);a.macd=fast-slow;
        double[] macdLine=new double[n];for(int i=0;i<n;i++)macdLine[i]=ema(Arrays.copyOf(c,i+1),12)-ema(Arrays.copyOf(c,i+1),26);a.signal=ema(macdLine,9);
        double mean=0;for(int i=n-20;i<n;i++)mean+=c[i];mean/=20;double sd=0;for(int i=n-20;i<n;i++)sd+=Math.pow(c[i]-mean,2);sd=Math.sqrt(sd/20);a.upper=mean+2*sd;a.lower=mean-2*sd;
        double av=0;for(int i=n-21;i<n-1;i++)av+=vol[i];av/=20;a.volRatio=av==0?0:vol[n-1]/av;
        int score=0;ArrayList<String> why=new ArrayList<>();
        if(a.ema9>a.ema21&&a.ema21>a.ema50){score+=2;why.add("EMA trendi pozitif");}else if(a.ema9<a.ema21&&a.ema21<a.ema50){score-=2;why.add("EMA trendi negatif");}
        if(a.rsi>=50&&a.rsi<=68){score++;why.add("RSI momentum pozitif");}else if(a.rsi<40){score--;why.add("RSI zayıf");}else if(a.rsi>75){score--;why.add("RSI aşırı alım bölgesinde");}
        if(a.macd>a.signal){score++;why.add("MACD yukarı");}else{score--;why.add("MACD aşağı");}
        if(a.price>a.upper){score++;why.add("Üst Bollinger bandı üzerinde");}else if(a.price<a.lower){score--;why.add("Alt Bollinger bandı altında");}
        if(a.volRatio>1.5){score+=(a.price>c[n-2]?1:-1);why.add("Hacim ortalamanın üzerinde");}
        a.score=score;a.verdict=score>=3?"AL":score<=-3?"SAT":"BEKLE";a.reason=String.join(" • ",why);return a;
    }
    private double ema(double[] x,int period){double m=x[0],alpha=2.0/(period+1);for(int i=1;i<x.length;i++)m=x[i]*alpha+m*(1-alpha);return m;}
    private double rsi(double[] x,int period){double g=0,loss=0;for(int i=x.length-period;i<x.length;i++){double d=x[i]-x[i-1];if(d>0)g+=d;else loss-=d;}if(loss==0)return 100;double rs=(g/period)/(loss/period);return 100-100/(1+rs);}
    private void showAnalysis(Analysis a){
        content.removeAllViews();heading(selected+"  /  "+interval.toUpperCase(Locale.ROOT));
        LinearLayout hero=card();int col=a.verdict.equals("AL")?GREEN:a.verdict.equals("SAT")?RED:CYAN;
        TextView v=txt(a.verdict,28,col,true);v.setGravity(Gravity.CENTER);hero.addView(v);
        TextView sc=txt("Teknik puan: "+a.score+"  •  Başarı olasılığı değildir",10,MUTED,false);sc.setGravity(Gravity.CENTER);hero.addView(sc);
        line(hero,"Son fiyat",fmt.format(a.price),WHITE);line(hero,"RSI (14)",String.format(Locale.US,"%.2f",a.rsi),a.rsi>70?RED:CYAN);
        line(hero,"EMA 9 / 21 / 50",fmt.format(a.ema9)+" / "+fmt.format(a.ema21)+" / "+fmt.format(a.ema50),WHITE);
        line(hero,"MACD / Sinyal",fmt.format(a.macd)+" / "+fmt.format(a.signal),WHITE);
        line(hero,"Bollinger üst / alt",fmt.format(a.upper)+" / "+fmt.format(a.lower),WHITE);
        line(hero,"Hacim / 20 mum ort.",String.format(Locale.US,"%.2fx",a.volRatio),WHITE);content.addView(hero);
        heading("SİNYAL GEREKÇELERİ");content.addView(txt(a.reason,12,MUTED,false));
        Button w=button(watch.contains(selected)?"İZLEME LİSTESİNDEN ÇIKAR":"İZLEME LİSTESİNE EKLE");w.setOnClickListener(vw->{if(!watch.add(selected))watch.remove(selected);render();});content.addView(w);
        Button back=button("TARAMAYA DÖN");back.setOnClickListener(vw->{page="TARAMA";render();});content.addView(back);
        if(!a.verdict.equals("BEKLE")){signals.add(0,selected+" • "+interval+" • "+a.verdict+" • "+fmt.format(a.price));if(signals.size()>50)signals.remove(signals.size()-1);}
    }
    private void watchPage(){heading("İZLEME LİSTEM");if(watch.isEmpty()){content.addView(txt("Henüz coin eklenmedi. Piyasa veya analiz ekranından ekleyebilirsin.",12,MUTED,false));return;}for(String s:new ArrayList<>(watch)){JSONObject o=find(s);if(o!=null)content.addView(tickerRow(o));else content.addView(txt(s,13,WHITE,true));}}
    private void signalPage(){heading("SON SİNYALLER");content.addView(txt("Sinyaller yalnızca uygulama açıkken güncellenir. Bildirim izni/arka plan servisi bu sürümde henüz etkin değil.",10,MUTED,false));if(signals.isEmpty())content.addView(txt("Henüz analiz sinyali oluşmadı. Tarama ekranından analiz başlat.",12,MUTED,false));for(String s:signals){LinearLayout c=card();c.addView(txt(s,12,WHITE,true));content.addView(c);}}
    private void riskPage(){
        heading("RİSK / POZİSYON HESAPLAYICI");LinearLayout c=card();
        EditText balance=field("Toplam bakiye (USDT)");EditText risk=field("İşlem başına risk (%)");EditText entry=field("Giriş fiyatı");EditText stop=field("Stop fiyatı");
        c.addView(balance);c.addView(risk);c.addView(entry);c.addView(stop);Button calc=button("POZİSYON BOYUTUNU HESAPLA");c.addView(calc);
        TextView result=txt("Sonuç burada gösterilir.",12,CYAN,true);c.addView(result);calc.setOnClickListener(v->{try{double b=Double.parseDouble(balance.getText().toString()),rp=Double.parseDouble(risk.getText().toString()),en=Double.parseDouble(entry.getText().toString()),st=Double.parseDouble(stop.getText().toString());double dist=Math.abs(en-st);if(b<=0||rp<=0||rp>100||dist<=0)throw new Exception();double riskCash=b*rp/100,qty=riskCash/dist;result.setText("Risk tutarı: "+fmt.format(riskCash)+" USDT\nMiktar: "+fmt.format(qty)+"\nPozisyon büyüklüğü: "+fmt.format(qty*en)+" USDT");}catch(Exception ex){result.setText("Geçerli pozitif değerler gir. Stop ve giriş farklı olmalı.");}});content.addView(c);
        content.addView(txt("Hesaplama komisyon, kayma ve ani fiyat boşluklarını içermez. Pozisyon miktarı tek başına güvenli işlem anlamına gelmez.",10,MUTED,false));
    }
    private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setInputType(8194);return e;}
    @Override protected void onDestroy(){super.onDestroy();handler.removeCallbacks(refreshLoop);worker.shutdownNow();}
}
