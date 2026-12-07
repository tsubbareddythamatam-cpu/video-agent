package com.subba.videoagent.service;

import com.subba.videoagent.agent.Agent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.service.AgentRegistry.AgentInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AgentRegistryTest {

    private static Agent agent(String name, String health) {
        Agent a = mock(Agent.class);
        when(a.name()).thenReturn(name);
        when(a.health()).thenReturn(health);
        return a;
    }

    @Test
    void listIsSortedByNameWithTypeAndHealth() {
        AgentRegistry registry = new AgentRegistry(List.of(
                agent("ZetaAgent", "UP"), agent("AlphaAgent", "UP")));

        List<AgentInfo> list = registry.list();

        assertThat(list).extracting(AgentInfo::name)
                .containsExactly("AlphaAgent", "ZetaAgent");
        assertThat(list.get(0).health()).isEqualTo("UP");
        assertThat(list.get(0).type()).isNotBlank();
    }

    @Test
    void agentInfoRecordsCompareByValue() {
        AgentRegistry registry = new AgentRegistry(List.of(agent("ScriptAgent", "UP")));
        AgentInfo info = registry.list().get(0);
        assertThat(info).isEqualTo(new AgentInfo("ScriptAgent", info.type(), "UP"));
        assertThat(info.hashCode()).isEqualTo(new AgentInfo("ScriptAgent", info.type(), "UP").hashCode());
        assertThat(info.toString()).contains("ScriptAgent");
    }

    @Test
    void countMatchesRegisteredAgents() {
        AgentRegistry registry = new AgentRegistry(List.of(agent("A", "UP"), agent("B", "UP")));
        assertThat(registry.count()).isEqualTo(2);
    }

    @Test
    void emptyRegistry() {
        AgentRegistry registry = new AgentRegistry(List.of());
        assertThat(registry.count()).isZero();
        assertThat(registry.list()).isEmpty();
        assertThat(registry.health("anything")).isEqualTo("UNKNOWN");
    }

    @Test
    void healthByName() {
        AgentRegistry registry = new AgentRegistry(List.of(agent("ScriptAgent", "UP")));
        assertThat(registry.health("ScriptAgent")).isEqualTo("UP");
        assertThat(registry.health("MissingAgent")).isEqualTo("UNKNOWN");
    }

    @Test
    void aThrowingHealthCheckReportsDownInsteadOfBreakingTheList() {
        Agent broken = mock(Agent.class);
        when(broken.name()).thenReturn("BrokenAgent");
        when(broken.health()).thenThrow(new IllegalStateException("no config"));
        AgentRegistry registry = new AgentRegistry(List.of(broken));

        assertThat(registry.health("BrokenAgent")).isEqualTo("DOWN: no config");
        assertThat(registry.list().get(0).health()).isEqualTo("DOWN: no config");
    }

    @Test
    void agentContractDefaults() throws Exception {
        // a minimal Agent implementation gets the interface defaults
        Agent minimal = new Agent() {
            @Override public String name() { return "Minimal"; }
            @Override public void run(VideoJob job) { }
        };
        assertThat(minimal.health()).isEqualTo("UP");
        minimal.run(new VideoJob("t"));   // must not throw
    }
}
