package com.subba.videoagent.service;

import com.subba.videoagent.agent.ComplianceAgent;
import com.subba.videoagent.agent.FactCheckAgent;
import com.subba.videoagent.agent.ResearchAgent;
import com.subba.videoagent.agent.TopicSelectionAgent;
import com.subba.videoagent.agent.TrendAnalysisAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * RESEARCH CHAIN — runs the five research agents in order for a niche:
 *
 *   TrendAnalysis -> TopicSelection -> Research -> FactCheck -> Compliance
 *
 * Returns every intermediate output plus the final fact-checked brief.
 * Feed result.brief() into POST /api/pipeline/run as "brief" and
 * ScriptAgent will write from it instead of inventing facts.
 * A compliance FAIL does not hide the brief — it is returned with
 * compliancePassed=false so a human decides.
 */
@Service
public class ResearchService {

    private static final Logger log = LoggerFactory.getLogger(ResearchService.class);

    /** Everything one research run produced. */
    public record ResearchResult(
            String niche,
            String trends,
            String selection,
            String selectedTopic,
            String research,
            String brief,
            String compliance,
            boolean compliancePassed) {}

    private final TrendAnalysisAgent trendAnalysisAgent;
    private final TopicSelectionAgent topicSelectionAgent;
    private final ResearchAgent researchAgent;
    private final FactCheckAgent factCheckAgent;
    private final ComplianceAgent complianceAgent;

    public ResearchService(TrendAnalysisAgent trendAnalysisAgent,
                           TopicSelectionAgent topicSelectionAgent,
                           ResearchAgent researchAgent,
                           FactCheckAgent factCheckAgent,
                           ComplianceAgent complianceAgent) {
        this.trendAnalysisAgent = trendAnalysisAgent;
        this.topicSelectionAgent = topicSelectionAgent;
        this.researchAgent = researchAgent;
        this.factCheckAgent = factCheckAgent;
        this.complianceAgent = complianceAgent;
    }

    public ResearchResult research(String niche) {
        if (niche == null || niche.isBlank()) {
            throw new IllegalArgumentException("Research needs a niche, e.g. \"Shiva stories for Karthika Masam\".");
        }
        String trends = trendAnalysisAgent.analyse(niche);
        log.info("Research '{}': trends collected", niche);

        String selection = topicSelectionAgent.select(niche, trends);
        String topic = TopicSelectionAgent.parseTopic(selection);
        if (topic == null || topic.isBlank()) {
            throw new IllegalStateException("TopicSelectionAgent did not return a TOPIC line. Got: " + selection);
        }
        log.info("Research '{}': selected topic '{}'", niche, topic);

        String raw = researchAgent.research(topic);
        String brief = factCheckAgent.check(topic, raw);
        String compliance = complianceAgent.check(topic, brief);
        boolean passed = ComplianceAgent.passed(compliance);
        log.info("Research '{}': brief checked, compliance {}", niche, passed ? "PASS" : "FAIL");

        return new ResearchResult(niche, trends, selection, topic, raw, brief, compliance, passed);
    }
}
