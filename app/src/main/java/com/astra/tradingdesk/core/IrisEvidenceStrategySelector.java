package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Conservative, research-only profile selector. It never changes runtime settings.
 * A regime must have repeatable, cost-stressed historical evidence and a profile
 * must pass the separate chronological walk-forward gate.
 */
public final class IrisEvidenceStrategySelector {
    private IrisEvidenceStrategySelector() {}

    public static final class Candidate {
        public final String name;
        public final double riskPct, netPnl, worstFoldPnl, maxDrawdownPct;
        public final int evidenceScore, trades;
        public final boolean sufficientSample;

        public Candidate(String name,double riskPct,int evidenceScore,int trades,double netPnl,
                double worstFoldPnl,double maxDrawdownPct,boolean sufficientSample) {
            if(name==null||name.trim().isEmpty()||!Double.isFinite(riskPct)||riskPct<=0
                    ||!Double.isFinite(netPnl)||!Double.isFinite(worstFoldPnl)
                    ||!Double.isFinite(maxDrawdownPct)||maxDrawdownPct<0||trades<0)
                throw new IllegalArgumentException("Aday kanıt ölçümleri geçersiz.");
            this.name=name;this.riskPct=riskPct;this.evidenceScore=evidenceScore;
            this.trades=trades;this.netPnl=netPnl;this.worstFoldPnl=worstFoldPnl;
            this.maxDrawdownPct=maxDrawdownPct;this.sufficientSample=sufficientSample;
        }
    }

    public static final class Decision {
        public final boolean selected;
        public final String regime, profile, explanation;
        public final double riskPct;
        public final int evidenceScore;
        private Decision(boolean selected,String regime,String profile,double riskPct,
                int evidenceScore,String explanation) {
            this.selected=selected;this.regime=regime;this.profile=profile;
            this.riskPct=riskPct;this.evidenceScore=evidenceScore;this.explanation=explanation;
        }
    }

    public static Decision choose(IrisRegimeRobustness.Regime regime,
            int historicalBlocks,int historicalTrades,double historicalBasePnl,
            double historicalStressedPnl,double historicalMaxDrawdownPct,
            List<Candidate> candidates) {
        if(regime==null||historicalBlocks<0||historicalTrades<0
                ||!Double.isFinite(historicalBasePnl)||!Double.isFinite(historicalStressedPnl)
                ||!Double.isFinite(historicalMaxDrawdownPct)||historicalMaxDrawdownPct<0
                ||candidates==null) throw new IllegalArgumentException("Rejim kanıtı geçersiz.");
        String regimeName=IrisRegimeRobustness.label(regime);
        if(historicalBlocks<2||historicalTrades<20||historicalBasePnl<=0
                ||historicalStressedPnl<=0||historicalMaxDrawdownPct>3.0)
            return wait(regimeName,"Bu rejimde en az 2 tarihsel bölüm, 20 işlem, pozitif stres P/L ve en fazla %3 DD koşulları sağlanmadı.");
        ArrayList<Candidate> eligible=new ArrayList<>();
        for(Candidate c:candidates){
            if(c==null)continue;
            if(c.sufficientSample&&c.trades>=20&&c.evidenceScore>=80
                    &&c.netPnl>0&&c.worstFoldPnl>0&&c.maxDrawdownPct<=3.0)
                eligible.add(c);
        }
        if(eligible.isEmpty())
            return wait(regimeName,"Hiçbir profil walk-forward kanıt eşiğini geçemedi; otomatik seçim yapılmadı.");
        // Prefer the least risky profile; use stronger evidence and lower DD only as tie-breakers.
        Collections.sort(eligible,new Comparator<Candidate>(){
            @Override public int compare(Candidate a,Candidate b){
                int risk=Double.compare(a.riskPct,b.riskPct);if(risk!=0)return risk;
                int score=Integer.compare(b.evidenceScore,a.evidenceScore);if(score!=0)return score;
                return Double.compare(a.maxDrawdownPct,b.maxDrawdownPct);
            }
        });
        Candidate best=eligible.get(0);
        return new Decision(true,regimeName,best.name,best.riskPct,best.evidenceScore,
                "Tarihsel rejim stres testi ve kronolojik ileri test eşiklerini geçen en düşük riskli profil. Bu yalnızca demo/araştırma önerisidir; ayarlar otomatik uygulanmaz.");
    }

    private static Decision wait(String regime,String why){
        return new Decision(false,regime,"SEÇİM YOK",0,0,why+" Yeterli kanıt oluşana kadar bekle.");
    }
}
