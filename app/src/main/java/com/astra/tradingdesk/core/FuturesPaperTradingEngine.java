package com.astra.tradingdesk.core;
import java.util.*;

/** Local-only multi-position USDT-M futures paper simulator. No exchange orders. */
public final class FuturesPaperTradingEngine {
 public static final class Position {
  public final String symbol,direction; public final double quantity,entryPrice,stopPrice,targetPrice,leverage;
  private final double feeRate,slippageRate; private double markPrice,realizedPnl; private boolean closed; private String exitReason="";
  private Position(String s,String d,double q,double e,double sl,double tp,double fee,double slip,double lev){symbol=s;direction=d;quantity=q;entryPrice=e;stopPrice=sl;targetPrice=tp;feeRate=fee/100;slippageRate=slip/100;leverage=lev;markPrice=e;}
  public boolean isClosed(){return closed;} public double getMarkPrice(){return markPrice;} public double getRealizedPnl(){return realizedPnl;} public String getExitReason(){return exitReason;}
  public double getMargin(){return quantity*entryPrice/leverage;}
  public double getStopRisk(){return closed?0:(Math.abs(entryPrice-stopPrice)+entryPrice*2*(feeRate+slippageRate))*quantity;}
  public double getUnrealizedPnl(){if(closed)return 0;double gross=("LONG".equals(direction)?markPrice-entryPrice:entryPrice-markPrice)*quantity;return gross-(entryPrice+markPrice)*quantity*(feeRate+slippageRate);}
 }
 public static final class OpenResult {public final Position position;public final String message;private OpenResult(Position p,String m){position=p;message=m;}public boolean opened(){return position!=null;}}
 private final ArrayList<Position> positions=new ArrayList<>(); private double realizedTotal;
 public synchronized OpenResult open(FuturesSignalEngine.Result s,double equity,double dailyPnl,int maxPositions,double riskPct,double totalRiskPct,double leverage,double feePct,double slipPct,double maxMarginPct){
  if(s==null||!pos(equity)||!Double.isFinite(dailyPnl)||maxPositions<1||maxPositions>5||!pos(riskPct)||riskPct>1||!pos(totalRiskPct)||totalRiskPct>3||!pos(leverage)||leverage>3||!Double.isFinite(feePct)||feePct<0||feePct>0.5||!Double.isFinite(slipPct)||slipPct<0||slipPct>1||!pos(maxMarginPct)||maxMarginPct>50)throw new IllegalArgumentException("Futures demo risk ayarları geçersiz.");
  if(dailyPnl<=-equity*0.03)return new OpenResult(null,"Günlük %3 zarar sınırı doldu.");
  int count=0;double riskUsed=0,marginUsed=0;
  for(Position p:positions)if(!p.closed){count++;riskUsed+=p.getStopRisk();marginUsed+=p.getMargin();if(p.symbol.equalsIgnoreCase(s.symbol))return new OpenResult(null,"Bu coinde açık pozisyon var.");}
  if(count>=maxPositions)return new OpenResult(null,"En fazla 5 açık pozisyon olabilir.");
  if(!pos(s.entry)||!pos(Math.abs(s.entry-s.stop)))return new OpenResult(null,"Sinyal stop mesafesi geçersiz.");
  double lossPerUnit=Math.abs(s.entry-s.stop)+s.entry*2*(feePct+slipPct)/100;
  double riskBudget=equity*riskPct/100,remainingRisk=equity*totalRiskPct/100-riskUsed;
  double remainingMargin=equity*maxMarginPct/100-marginUsed;
  double qty=Math.min(riskBudget/lossPerUnit,remainingRisk/lossPerUnit);
  qty=Math.min(qty,remainingMargin*leverage/s.entry);
  if(!pos(qty)||qty*s.entry<5)return new OpenResult(null,"Toplam risk/teminat sınırı yeni pozisyonu engelledi.");
  Position p=new Position(s.symbol,s.direction,qty,s.entry,s.stop,s.target,feePct,slipPct,leverage);positions.add(p);
  return new OpenResult(p,String.format(Locale.US,"%s %s demo açıldı • tahmini stop riski %.2f USDT",p.symbol,p.direction,p.getStopRisk()));
 }
 public synchronized List<Position> updatePrice(String symbol,double price){
  if(symbol==null||!pos(price))return Collections.emptyList();ArrayList<Position> closedNow=new ArrayList<>();
  for(Position p:positions)if(!p.closed&&p.symbol.equalsIgnoreCase(symbol)){p.markPrice=price;
   boolean stop="LONG".equals(p.direction)?price<=p.stopPrice:price>=p.stopPrice;
   boolean target="LONG".equals(p.direction)?price>=p.targetPrice:price<=p.targetPrice;
   if(stop||target){double exit=price*(1+("LONG".equals(p.direction)?-p.slippageRate:p.slippageRate));closeInternal(p,exit,stop?"STOP":"HEDEF");closedNow.add(p);}
  }return Collections.unmodifiableList(closedNow);
 }
 public synchronized double close(Position p,double price){if(p==null||!positions.contains(p)||p.closed||!pos(price))throw new IllegalArgumentException("Açık demo pozisyon bulunamadı.");double exit=price*(1+("LONG".equals(p.direction)?-p.slippageRate:p.slippageRate));closeInternal(p,exit,"MANUEL");return p.realizedPnl;}
 private void closeInternal(Position p,double exit,String reason){double gross=("LONG".equals(p.direction)?exit-p.entryPrice:p.entryPrice-exit)*p.quantity;p.realizedPnl=gross-(p.entryPrice+exit)*p.quantity*p.feeRate-p.entryPrice*p.quantity*p.slippageRate;p.markPrice=exit;p.closed=true;p.exitReason=reason;realizedTotal+=p.realizedPnl;}
 public synchronized List<Position> getPositions(){return Collections.unmodifiableList(new ArrayList<>(positions));}
 public synchronized int getOpenCount(){int n=0;for(Position p:positions)if(!p.closed)n++;return n;}
 public synchronized double getRealizedTotal(){return realizedTotal;}
 public synchronized double getOpenRisk(){double x=0;for(Position p:positions)x+=p.getStopRisk();return x;}
 public synchronized double getUsedMargin(){double x=0;for(Position p:positions)if(!p.closed)x+=p.getMargin();return x;}
 public synchronized String exportState(){StringBuilder b=new StringBuilder();for(Position p:positions){if(b.length()>0)b.append('\n');b.append(p.symbol).append('|').append(p.direction).append('|').append(p.quantity).append('|').append(p.entryPrice).append('|').append(p.stopPrice).append('|').append(p.targetPrice).append('|').append(p.feeRate).append('|').append(p.slippageRate).append('|').append(p.leverage).append('|').append(p.markPrice).append('|').append(p.closed).append('|').append(p.realizedPnl).append('|').append(p.exitReason);}return b.toString();}
 public synchronized void restoreState(String snapshot){\n  positions.clear();realizedTotal=0;if(snapshot==null||snapshot.trim().isEmpty())return;\n  HashSet<String> openSymbols=new HashSet<>();int openCount=0;\n  for(String row:snapshot.split("\\n"))try{\n   String[] v=row.split("\\|",-1);if(v.length!=13||!v[0].matches("[A-Z0-9]{2,20}USDT")||!("LONG".equals(v[1])||"SHORT".equals(v[1])))continue;\n   double q=Double.parseDouble(v[2]),e=Double.parseDouble(v[3]),sl=Double.parseDouble(v[4]),tp=Double.parseDouble(v[5]);\n   double fee=Double.parseDouble(v[6])*100,slip=Double.parseDouble(v[7])*100,lev=Double.parseDouble(v[8]),mark=Double.parseDouble(v[9]),pnl=Double.parseDouble(v[11]);\n   if(!"true".equalsIgnoreCase(v[10])&&!"false".equalsIgnoreCase(v[10]))continue;boolean closed=Boolean.parseBoolean(v[10]);\n   if(!pos(q)||!pos(e)||!pos(sl)||!pos(tp)||!pos(mark)||!pos(lev)||lev>3||!Double.isFinite(pnl)||!Double.isFinite(fee)||fee<0||fee>0.5||!Double.isFinite(slip)||slip<0||slip>1)continue;\n   if(("LONG".equals(v[1])&&(sl>=e||tp<=e))||("SHORT".equals(v[1])&&(sl<=e||tp>=e)))continue;\n   if(closed&&v[12].isEmpty())continue;if(!closed&&(pnl!=0||!v[12].isEmpty()))continue;\n   if(!closed&&(openCount>=5||!openSymbols.add(v[0])))continue;\n   Position p=new Position(v[0],v[1],q,e,sl,tp,fee,slip,lev);p.markPrice=mark;p.closed=closed;p.realizedPnl=pnl;p.exitReason=v[12];positions.add(p);\n   if(closed)realizedTotal+=pnl;else openCount++;\n  }catch(Exception ignored){}\n }
 private static boolean pos(double x){return Double.isFinite(x)&&x>0;}
}
