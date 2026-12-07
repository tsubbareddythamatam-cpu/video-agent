package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * AGENT — COMMUNITY (Phase 3)
 * Drafts replies to viewer comments in the channel's voice: warm, grateful,
 * devotional, Telugu script mixed with a little English — the way the
 * channel owner actually talks to his audience.
 *
 * DRAFT ONLY: this agent never posts anything. A human reads the draft and
 * posts it himself. Triggered via POST /api/community/draft-reply.
 */
@Service
public class CommunityAgent implements Agent {

    private final ProviderManagerService providers;

    public CommunityAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "CommunityAgent"; }

    /** Returns one ready-to-paste reply draft for the given viewer comment. */
    public String draftReply(String comment) {
        if (comment == null || comment.isBlank()) {
            throw new IllegalArgumentException("Comment text is required.");
        }
        return providers.chat("""
                You draft comment replies for Aaradhya Telugu Channel (devotional Shorts).
                Voice: warm, humble, grateful; Telugu script mixed with a little English,
                like the channel owner speaking to family. 1-2 short lines maximum.
                Add one suitable emoji. If the comment asks a question, answer it simply
                and correctly; if it is praise, thank them and add a blessing
                (e.g. Har Har Mahadev / Jai Shri Ram as fits the video's deity).
                Never argue, never use harsh words, never promise future videos.
                Reply with ONLY the draft reply text.
                """,
                "Viewer comment: " + comment);
    }

    @Override
    public void run(VideoJob job) {
        // On-demand agent: driven by POST /api/community/draft-reply.
        // run() is a no-op probe so the agent registers cleanly.
    }
}
