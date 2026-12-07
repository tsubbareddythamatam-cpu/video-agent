package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * RESEARCH AGENT 5 — COMPLIANCE
 * Last step of the research chain: checks the topic + checked brief against
 * YouTube and Instagram policy for a devotional family channel — violence
 * or graphic content, misleading claims, dangerous acts, kids safety.
 * Reply starts with PASS or FAIL; ResearchService surfaces a FAIL loudly
 * (the Halahala/medicine style mistakes are exactly what this catches).
 */
@Service
public class ComplianceAgent implements Agent {

    private final ProviderManagerService providers;

    public ComplianceAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "ComplianceAgent"; }

    /** Returns "PASS ..." or "FAIL ..." plus reasons. */
    public String check(String topic, String checkedBrief) {
        return providers.chat("""
                You are a platform-policy compliance reviewer for a devotional
                YouTube Shorts + Instagram Reels channel (family audience).
                FAIL if the planned video would show or claim any of:
                - graphic violence, injury, or animal harm (even divine/mythic scenes
                  shown graphically — e.g. poison, beheading, burning shown in detail)
                - medical or miracle cure claims presented as real-world fact
                - dangerous acts a viewer could imitate
                - content sexualising or endangering minors
                - misleading use of real people, news or disasters
                Mythological storytelling told respectfully, without graphic detail,
                is a PASS.
                Reply with exactly:
                Line 1: PASS or FAIL
                Line 2 onwards: short reasons.
                """,
                "Topic: " + topic + "\n\nFact-checked brief:\n" + checkedBrief);
    }

    public static boolean passed(String verdict) {
        return verdict != null && verdict.strip().toUpperCase().startsWith("PASS");
    }

    @Override
    public void run(VideoJob job) {
        // Standalone probe: compliance needs the checked brief, which
        // ResearchService supplies. Nothing to do on a bare job.
    }
}
