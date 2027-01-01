package com.astra.tradingdesk.core;

/**
 * O stage: risk-gated autonomous demo entries.
 * Before N has enough observations, permits a tightly limited Spot-only warm-up.
 * Once the sample threshold is reached, all N performance requirements apply.
 * This class cannot place orders.
 */
public final class IrisAutonomousDemoGate {
    public static final class Decision {
        public final boolean allowed;
        public final boolean warmup;
        public final String reason;
        private Decision(boolean allowed,boolean warmup,String reason){
            this.allowed=allowed;this.warmup=warmup;this.reason=reason;
        }
    }

    private IrisAutonomousDemoGate() {}

    public static Decision evaluate(IrisForwardDemoValidator.Report forwardEvidence,
            boolean riskLocked,boolean emergencyStop,int qualifiedSignalCount) {
        if(riskLocked)return deny("M aşaması risk koruması kilitli; yeni demo girişi durduruldu.");
        if(emergencyStop)return deny("Acil durdurma etkin; otonom demo girişi kapalı.");
        if(forwardEvidence==null)return deny("N aşaması ileri demo kanıtı okunamadı; güvenli tarafta kalmak için giriş kapalı.");
        if(qualifiedSignalCount<1)return deny("Yeterli kalitede teyitli sinyal yok; işlem açılmadı.");

        boolean sampleIncomplete=forwardEvidence.trades<IrisForwardDemoValidator.MIN_TRADES
                ||forwardEvidence.distinctDays<IrisForwardDemoValidator.MIN_DISTINCT_DAYS;
        if(sampleIncomplete) {
            return new Decision(true,true,
                    "Kontrollü Spot demo başlangıcı: "+forwardEvidence.trades+"/"
                    +IrisForwardDemoValidator.MIN_TRADES+" kapanış ve "
                    +forwardEvidence.distinctDays+"/"
                    +IrisForwardDemoValidator.MIN_DISTINCT_DAYS
                    +" gün. Tek eşzamanlı pozisyon; M risk sınırları ve sinyal teyidi etkin.");
        }
        if(!forwardEvidence.eligible)return deny("N aşaması performans eşiği geçilmedi: "+forwardEvidence.explanation);
        return new Decision(true,false,
                "N ileri demo kanıtı + M risk koruması + sinyal teyidi sağlandı. Yalnızca sanal demo girişi.");
    }

    private static Decision deny(String reason){return new Decision(false,false,reason);}
}
