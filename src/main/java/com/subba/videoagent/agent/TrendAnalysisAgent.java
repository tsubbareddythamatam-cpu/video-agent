package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * RESEARCH AGENT 1 — TREND ANALYSIS
 * First step of the research chain: for a niche, lists the topic angles
 * that are trending / evergreen-strong for a Telugu devotional Shorts
 * channel right now, with a one-line reason each.
 * Driven by ResearchService; run(VideoJob) treats the job topic as niche.
 */
@Service
public class TrendAnalysisAgent implements Agent {

    private final ProviderManagerService providers;

    public TrendAnalysisAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "TrendAnalysisAgent"; }

    /** Returns a numbered list of 10 candidate topics with reasons. */
    public String analyse(String niche) {
        return providers.chat("""
                You are a trend analyst for a Telugu devotional YouTube Shorts channel
                (Aaradhya Telugu Channel: Shiva, Hanuman, Vishnu, Ganesha, Durga, Rama —
                face-reveal and story Shorts, Telugu audience, heavy festival seasonality).
                Output ONLY a numbered list of exactly 10 candidate topics for the niche given.
                Each line: topic (short) — why it can work now (season, emotion, curiosity).
                No introduction, no closing text.
                """,
                "Niche: " + niche);
    }

    @Override
    public void run(VideoJob job) {
        job.setBrief(analyse(job.getTopic()));
    }
}
