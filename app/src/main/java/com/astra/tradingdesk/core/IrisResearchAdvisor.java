package com.astra.tradingdesk.core;
import java.util.*;
/** Cross-window review of historical Futures research; never changes strategy or permissions. */
public final class IrisResearchAdvisor {
 public static final class Observation {
  public final String symbol,direction; public final int days,trades; public final double netPnl,drawdownPct; public final long testedAt;
  public Observation(String s,String d,int w,int n,double p,double dd,long t){symbol=s;direction=d;days=w;trades=n;netPnl=p;drawdownPct=dd;testedAt=t;}
 }
 private static final class Group { final Map<Integer,Observation> latest=new HashMap<>(); final Set<Long> days=new HashSet<>(); }
 private IrisResearchAdvisor(){}
 public static String summarize(List<Observation> source){
  Map<String,Group> groups=new TreeMap<>();
  if(source!=null)for(Observation o:source){if(!valid(o))continue;String k=o.symbol+" "+o.direction;Group g=groups.get(k);if(g==null){g=new Group();groups.put(k,g);}g.days.add(Math.floorDiv(o.testedAt,86400000L));Observation old=g.latest.get(o.days);if(old==null||o.testedAt>old.testedAt)g.latest.put(o.days,o);}
  ArrayList<String> pos=new ArrayList<>(),neg=new ArrayList<>(),mixed=new ArrayList<>();
  for(Map.Entry<String,Group> e:groups.entrySet()){Group g=e.getValue();Observation a=g.latest.get(30),b=g.latest.get(60),c=g.latest.get(90);if(g.days.size()<5||a==null||b==null||c==null||a.trades<5||b.trades<8||c.trades<10)continue;
   boolean p=a.netPnl>0&&b.netPnl>0&&c.netPnl>0,n=a.netPnl<0&&b.netPnl<0&&c.netPnl<0;
   String line=e.getKey()+" • 30g "+fmt(a.netPnl)+" / 60g "+fmt(b.netPnl)+" / 90g "+fmt(c.netPnl)+" USDT • "+g.days.size()+" farklı araştırma günü";
   if(p)pos.add(line);else if(n)neg.add(line);else mixed.add(line);
  }
  StringBuilder out=new StringBuilder("IRIS ÇAPRAZ DÖNEM DEĞERLENDİRMESİ\n");
  if(pos.isEmpty()&&neg.isEmpty()&&mixed.isEmpty())return out.append("Henüz yeterli bağımsız kanıt yok. 30/60/90g pencerelerinin tamamı, en az 5/8/10 işlem ve 5 farklı araştırma günü gerekli.").toString();
  if(!pos.isEmpty()){out.append("ÜÇ DÖNEMDE DE POZİTİF GEÇMİŞ (en fazla 3):\n");append(out,pos);}
  if(!neg.isEmpty()){out.append("ÜÇ DÖNEMDE DE NEGATİF GEÇMİŞ (en fazla 3):\n");append(out,neg);}
  if(!mixed.isEmpty()){out.append("DÖNEMLER ARASI TUTARSIZLIK (en fazla 3):\n");append(out,mixed);}
  return out.append("Bu bir geçmiş veri tutarlılığı kontrolüdür; gelecek tahmini değildir. Örneklem dışı test, maliyetler ve piyasa rejimi ayrıca değerlendirilmelidir. Otomatik işlem veya strateji ayarı değiştirilmez.").toString();
 }
 private static void append(StringBuilder b,List<String> rows){for(int i=0;i<Math.min(3,rows.size());i++)b.append("• ").append(rows.get(i)).append("\n");}
 private static String fmt(double v){return String.format(Locale.US,"%+.2f",v);}
 private static boolean valid(Observation o){return o!=null&&o.symbol!=null&&o.symbol.matches("[A-Z0-9]{2,20}USDT")&&("LONG".equals(o.direction)||"SHORT".equals(o.direction))&&(o.days==30||o.days==60||o.days==90)&&o.trades>=0&&Double.isFinite(o.netPnl)&&Double.isFinite(o.drawdownPct)&&o.drawdownPct>=0&&o.testedAt>0;}
}