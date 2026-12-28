package com.astra.tradingdesk.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/** Local-first multi-agent fan-out. Agents only advise; they cannot submit orders. */
public final class IrisMultiAgentCoordinator {
    private static final long TOTAL_TIMEOUT_SECONDS = 15L;
    private static final int MAX_PARALLEL_AGENTS = 4;

    public interface LocalAgent { String generate(String prompt) throws Exception; }

    public static final class AgentReply {
        public final String id, role, text;
        public final boolean success;
        AgentReply(String id, String role, String text, boolean success) {
            this.id=id; this.role=role; this.text=text; this.success=success;
        }
    }

    public static final class Result {
        public final List<AgentReply> replies;
        public final String consensus;
        Result(List<AgentReply> replies, String consensus) {
            this.replies=Collections.unmodifiableList(new ArrayList<>(replies));
            this.consensus=consensus;
        }
        public String format() {
            StringBuilder out=new StringBuilder("IRIS ÇOKLU AJAN RAPORU\n");
            for (AgentReply r:replies) {
                out.append("\n[").append(r.id).append(" • ").append(r.role).append("] ");
                out.append(r.success?r.text:"Yanıt alınamadı: "+r.text).append("\n");
            }
            out.append("\n").append(consensus);
            return out.toString();
        }
    }

    private final List<IrisAiProvider> providers;
    private final LocalAgent local;

    public IrisMultiAgentCoordinator(List<IrisAiProvider> providers, LocalAgent local) {
        this.providers=providers==null?Collections.emptyList():new ArrayList<>(providers);
        this.local=local;
    }

    public Result analyze(String prompt) {
        int workerCount=Math.min(MAX_PARALLEL_AGENTS,Math.max(1,providers.size()+(local==null?0:1)));
        ExecutorService pool=Executors.newFixedThreadPool(workerCount);
        ArrayList<Future<AgentReply>> futures=new ArrayList<>();
        CompletionService<AgentReply> completed=new ExecutorCompletionService<>(pool);
        try {
            if (local!=null) futures.add(completed.submit(() -> {
                try { return new AgentReply("QWEN-LOCAL","Ana koordinatör",safe(local.generate(withRole(prompt,"yerel bağımsız analiz ve eleştirel kontrol"))),true); }
                catch(Exception e) { return new AgentReply("QWEN-LOCAL","Ana koordinatör",message(e),false); }
            }));
            for (IrisAiProvider provider:providers) {
                if (provider==null || !provider.isConfigured()) continue;
                futures.add(pool.submit(() -> {
                    try { return new AgentReply(provider.id(),provider.role(),safe(provider.generate(withRole(prompt,provider.role()))),true); }
                    catch(Exception e) { return new AgentReply(provider.id(),provider.role(),message(e),false); }
                }));
            }

            ArrayList<AgentReply> replies=new ArrayList<>();
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(TOTAL_TIMEOUT_SECONDS);
            int remainingAgents=futures.size();
            while(remainingAgents>0) {
                long remaining=deadline-System.nanoTime();
                if(remaining<=0L) break;
                try {
                    Future<AgentReply> finished=completed.poll(remaining,TimeUnit.NANOSECONDS);
                    if(finished==null) break;
                    remainingAgents--;
                    try {
                        replies.add(finished.get());
                    } catch(ExecutionException e) {
                        Throwable cause=e.getCause();
                        String detail=cause instanceof Exception?message((Exception)cause):"Beklenmeyen ajan hatası.";
                        replies.add(new AgentReply("AJAN","Çalışma hatası",detail,false));
                    }
                } catch(InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if(remainingAgents>0) {
                for(Future<AgentReply> f:futures) if(!f.isDone()) f.cancel(true);
                for(int i=0;i<remainingAgents;i++) replies.add(timeoutReply());
            }
            return new Result(replies,buildConsensus(replies));
        } finally {
            for(Future<AgentReply> f:futures) if(!f.isDone()) f.cancel(true);
            pool.shutdownNow();
        }
    }

    private static String withRole(String prompt, String role) {
        return "IRIS ÇOKLU AJAN GÖREVİ\n"
                + "Uzman rolün: " + role + ".\n"
                + "Görev kriptoyla ilgiliyse rolüne uygun piyasa, teknik analiz veya risk perspektifini kullan; değilse genel amaçlı uzman gibi yanıtla.\n"
                + "Diğer ajanlardan bağımsız değerlendir; onların yanıtlarını görmediğini varsay.\n"
                + "Veri ile varsayımı ayır, eksik bilgiyi uydurma, belirsizliği belirt.\n"
                + "Gerçek emir verme, portföyü değiştirme veya API anahtarı isteme.\n\n"
                + (prompt == null ? "" : prompt);
    }

    private static AgentReply timeoutReply() {
        return new AgentReply("AJAN","Zaman aşımı","Hızlı yanıt için ayrılan toplam 15 saniyelik süre doldu.",false);
    }

    private static String safe(String value) {
        if(value==null || value.trim().isEmpty()) throw new IllegalStateException("Boş yanıt.");
        String s=value.trim(); return s.length()>5000?s.substring(0,5000)+"…":s;
    }
    private static String message(Exception e) {
        String s=e.getMessage(); if(s==null || s.trim().isEmpty()) s=e.getClass().getSimpleName();
        return s.length()>350?s.substring(0,350):s;
    }
    /** Count only a standalone, explicit KARAR line; quoted examples and narrative mentions are not votes. */
    private static boolean hasExplicitVote(String text, String vote) {
        if (text == null) return false;
        String expression = "(?im)^\\s*KARAR\\s*[:：-]\\s*" + vote + "\\s*$";
        return Pattern.compile(expression).matcher(text).find();
    }

    private static String buildConsensus(List<AgentReply> replies) {
        int al=0,sat=0,bekle=0,ok=0;
        for(AgentReply r:replies) if(r.success) {
            ok++; String s=r.text.toUpperCase(Locale.ROOT);
            if(hasExplicitVote(s,"AL")) al++;
            else if(hasExplicitVote(s,"SAT")) sat++;
            else if(hasExplicitVote(s,"BEKLE")) bekle++;
        }
        if(ok==0) return "Uzlaşı: Ajanlardan yanıt alınamadı. Yerel analiz/araç çıktısını kullan.";
        if(al+sat+bekle==0) return "Uzlaşı: Standart KARAR: AL/SAT/BEKLE etiketi bulunmadı; metinler bağımsız görüş olarak sunuldu, otomatik çoğunluk oyu üretilmedi.";
        int max=Math.max(al,Math.max(sat,bekle));
        String vote=max==al?"AL":max==sat?"SAT":"BEKLE";
        boolean tie=(al==sat&&al==max)||(al==bekle&&al==max)||(sat==bekle&&sat==max);
        if(tie) return "Uzlaşı: Görüşler eşit/karışık (AL "+al+", SAT "+sat+", BEKLE "+bekle+"). Otomatik karar yok.";
        return "Ajan oylaması: "+vote+" (AL "+al+", SAT "+sat+", BEKLE "+bekle+"). Bu yalnızca metin etiketlerinin sayımıdır; doğrulanmış olasılık veya işlem emri değildir.";
    }
}