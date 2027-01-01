package com.astra.tradingdesk.core;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public class IrisMultiAgentCoordinatorTest {
    private static final class FakeProvider implements IrisAiProvider {
        private final String key, answer;
        FakeProvider(String key,String answer){this.key=key;this.answer=answer;}
        public String id(){return key;}
        public String role(){return "test";}
        public boolean isConfigured(){return true;}
        public String generate(String prompt){return answer;}
    }

    @Test public void reportsMajorityWithoutCallingItProbability() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Arrays.asList(
                new FakeProvider("a","KARAR: AL"),new FakeProvider("b","KARAR: AL"),
                new FakeProvider("c","KARAR: BEKLE")),null);
        IrisMultiAgentCoordinator.Result r=c.analyze("test");
        assertTrue(r.consensus.contains("AL"));
        assertTrue(r.consensus.contains("olasılık") || r.consensus.contains("metin etiketlerinin"));
    }

    @Test public void disagreementDoesNotInventDecision() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Arrays.asList(
                new FakeProvider("a","KARAR: AL"),new FakeProvider("b","KARAR: SAT")),null);
        assertTrue(c.analyze("test").consensus.contains("eşit/karışık"));
    }

    @Test public void noConfiguredAgentsIsGraceful() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Collections.emptyList(),null);
        assertTrue(c.analyze("test").consensus.contains("yanıt alınamadı"));
    }

    @Test public void localAgentParticipates() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Collections.emptyList(),p->"Yerel analiz");
        IrisMultiAgentCoordinator.Result r=c.analyze("test");
        assertEquals(1,r.replies.size());
        assertEquals("QWEN-LOCAL",r.replies.get(0).id);
    }

    @Test public void roleInstructionsUseRealLineBreaks() {
        AtomicReference<String> received=new AtomicReference<>();
        IrisAiProvider provider=new IrisAiProvider() {
            public String id(){return "capture";}
            public String role(){return "test uzmanı";}
            public boolean isConfigured(){return true;}
            public String generate(String prompt){received.set(prompt);return "Analiz tamam.";}
        };
        new IrisMultiAgentCoordinator(Collections.singletonList(provider),null).analyze("BTC analizi");
        assertNotNull(received.get());
        assertTrue(received.get().contains("IRIS ÇOKLU AJAN GÖREVİ\nUzman rolün:"));
        assertFalse(received.get().contains("\\nUzman rolün:"));
        assertTrue(received.get().contains("\n\nBTC analizi"));
    }
    @Test public void narrativeMentionOfDecisionDoesNotBecomeVote() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Collections.singletonList(
                new FakeProvider("narrative","Önceki raporda KARAR: AL yazıyordu; bu yalnızca bir açıklama.")),null);
        assertTrue(c.analyze("test").consensus.contains("Standart KARAR"));
    }

    @Test public void standaloneDecisionLineIsCaseInsensitiveAndCounted() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Collections.singletonList(
                new FakeProvider("explicit","Analiz tamamlandı.\nkarar: bekle\nRisk yüksek.")),null);
        assertTrue(c.analyze("test").consensus.contains("BEKLE (AL 0, SAT 0, BEKLE 1)"));
    }


    @Test public void failedAgentIsReportedAndExcludedFromConsensus() {
        IrisAiProvider failed=new IrisAiProvider() {
            public String id(){return "offline";}
            public String role(){return "risk uzmanı";}
            public boolean isConfigured(){return true;}
            public String generate(String prompt) throws Exception {throw new IllegalStateException("servis çevrimdışı");}
        };
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Arrays.asList(
                new FakeProvider("a","KARAR: AL"),failed),null);
        IrisMultiAgentCoordinator.Result r=c.analyze("test");
        assertEquals(2,r.replies.size());
        assertFalse(r.replies.get(1).success);
        assertTrue(r.replies.get(1).text.contains("servis çevrimdışı"));
        assertTrue(r.consensus.contains("AL"));
        assertTrue(r.consensus.contains("AL (AL 1, SAT 0, BEKLE 0)"));
    }

    @Test public void blankAgentReplyIsNotCountedAsSuccessfulVote() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Arrays.asList(
                new FakeProvider("empty","   "),new FakeProvider("valid","KARAR: BEKLE")),null);
        IrisMultiAgentCoordinator.Result r=c.analyze("test");
        assertFalse(r.replies.get(0).success);
        assertTrue(r.replies.get(1).success);
        assertTrue(r.consensus.contains("BEKLE"));
    }

    @Test public void unstructuredTextDoesNotCreateVote() {
        IrisMultiAgentCoordinator c=new IrisMultiAgentCoordinator(Collections.singletonList(
                new FakeProvider("vague","Bence AL düşünülebilir ama emin değilim.")),null);
        assertTrue(c.analyze("test").consensus.contains("Standart KARAR"));
    }

}
