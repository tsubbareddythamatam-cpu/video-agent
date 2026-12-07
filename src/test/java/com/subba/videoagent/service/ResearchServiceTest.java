package com.subba.videoagent.service;

import com.subba.videoagent.agent.*;
import com.subba.videoagent.service.ResearchService.ResearchResult;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ResearchServiceTest {

    private final TrendAnalysisAgent trends = mock(TrendAnalysisAgent.class);
    private final TopicSelectionAgent selection = mock(TopicSelectionAgent.class);
    private final ResearchAgent research = mock(ResearchAgent.class);
    private final FactCheckAgent factCheck = mock(FactCheckAgent.class);
    private final ComplianceAgent compliance = mock(ComplianceAgent.class);

    private ResearchService service() {
        return new ResearchService(trends, selection, research, factCheck, compliance);
    }

    private void stubHappyChain(String verdict) {
        when(trends.analyse("niche")).thenReturn("10 candidates");
        when(selection.select("niche", "10 candidates"))
                .thenReturn("TOPIC: Chosen Topic\nREASON: strong");
        when(research.research("Chosen Topic")).thenReturn("raw brief");
        when(factCheck.check("Chosen Topic", "raw brief")).thenReturn("checked brief");
        when(compliance.check("Chosen Topic", "checked brief")).thenReturn(verdict);
    }

    @Test
    void runsTheFiveAgentsInOrderAndReturnsEverything() {
        stubHappyChain("PASS\nsafe");

        ResearchResult result = service().research("niche");

        assertThat(result.niche()).isEqualTo("niche");
        assertThat(result.trends()).isEqualTo("10 candidates");
        assertThat(result.selection()).contains("TOPIC: Chosen Topic");
        assertThat(result.selectedTopic()).isEqualTo("Chosen Topic");
        assertThat(result.research()).isEqualTo("raw brief");
        assertThat(result.brief()).isEqualTo("checked brief");
        assertThat(result.compliance()).isEqualTo("PASS\nsafe");
        assertThat(result.compliancePassed()).isTrue();

        InOrder order = inOrder(trends, selection, research, factCheck, compliance);
        order.verify(trends).analyse("niche");
        order.verify(selection).select("niche", "10 candidates");
        order.verify(research).research("Chosen Topic");
        order.verify(factCheck).check("Chosen Topic", "raw brief");
        order.verify(compliance).check("Chosen Topic", "checked brief");
    }

    @Test
    void resultRecordsCompareByValue() {
        stubHappyChain("PASS");
        ResearchResult a = service().research("niche");
        ResearchResult b = service().research("niche");
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a.toString()).contains("Chosen Topic");
    }

    @Test
    void complianceFailIsSurfacedNotHidden() {
        stubHappyChain("FAIL\ngraphic poison detail");

        ResearchResult result = service().research("niche");

        assertThat(result.compliancePassed()).isFalse();
        assertThat(result.brief()).isEqualTo("checked brief");
    }

    @Test
    void blankNicheIsRejectedBeforeAnyAgentRuns() {
        ResearchService service = service();
        assertThatThrownBy(() -> service.research("  "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs a niche");
        assertThatThrownBy(() -> service.research(null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(trends, selection, research, factCheck, compliance);
    }

    @Test
    void missingTopicLineStopsTheChain() {
        when(trends.analyse("niche")).thenReturn("candidates");
        when(selection.select("niche", "candidates")).thenReturn("no topic line here");
        ResearchService service = service();

        assertThatThrownBy(() -> service.research("niche"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("did not return a TOPIC line");
        verifyNoInteractions(research, factCheck, compliance);
    }

    @Test
    void agentFailurePropagates() {
        when(trends.analyse("niche")).thenThrow(new RuntimeException("provider down"));
        assertThatThrownBy(() -> service().research("niche"))
                .isInstanceOf(RuntimeException.class).hasMessage("provider down");
    }
}
