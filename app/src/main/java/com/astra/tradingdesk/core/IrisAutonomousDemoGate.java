package com.astra.tradingdesk.core;

/**
 * O stage: fail-closed gate for autonomous demo entries.
 * It consumes N-stage forward evidence and M-stage risk state; it cannot place orders.
 */
public final class IrisAutonomousDemoGate {
    public static final class Decision {
        public final boolean allowed;
        public final String reason;
        private Decision(boolean allowed,String reason){this.allowed=allowed;this.reason=reason;}
    }

    private IrisAutonomousDemoGate() {}

    public static Decision evaluate(IrisForwardDemoValidator.Report forwardEvidence,
            boolean riskLocked,boolean emergencyStop,int qualifiedSignalCount) {
        if(riskLocked)return deny("M aşaması risk koruması kilitli; yeni demo girişi durduruldu.");
        if(emergencyStop)return deny("Acil durdurma etkin; otonom demo girişi kapalı.");
        if(forwardEvidence==null)return deny("N aşaması ileri demo kanıtı bulunamadı.");
        if(!forwardEvidence.eligible)return deny("N aşaması geçilmedi: "+forwardEvidence.explanation);
        if(qualifiedSignalCount<1)return deny("Yeterli kalitede teyitli sinyal yok; işlem açılmadı.");
        return new Decision(true,"N ileri demo kanıtı + M risk koruması + sinyal teyidi sağlandı. Yalnızca sanal demo girişi.");
    }

    private static Decision deny(String reason){return new Decision(false,reason);}
}
