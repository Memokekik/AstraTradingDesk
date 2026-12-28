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
}