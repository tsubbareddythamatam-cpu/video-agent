package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ComplianceAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final ComplianceAgent agent = new ComplianceAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("ComplianceAgent");
    }

    @Test
    void checkReturnsTheVerdict() {
        when(providers.chat(anyString(), anyString())).thenReturn("PASS\nSafe.");
        assertThat(agent.check("Topic", "brief")).isEqualTo("PASS\nSafe.");
    }

    @Test
    void passedRecognisesPass() {
        assertThat(ComplianceAgent.passed("PASS")).isTrue();
        assertThat(ComplianceAgent.passed("  pass — fine")).isTrue();
    }

    @Test
    void passedRejectsFailAndNull() {
        assertThat(ComplianceAgent.passed("FAIL\ngraphic detail")).isFalse();
        assertThat(ComplianceAgent.passed(null)).isFalse();
        assertThat(ComplianceAgent.passed("")).isFalse();
    }

    @Test
    void runIsANoOpProbe() {
        VideoJob job = new VideoJob("Topic");
        job.setBrief("brief");
        agent.run(job);
        assertThat(job.getBrief()).isEqualTo("brief");
        verifyNoInteractions(providers);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.check("t", "b"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
