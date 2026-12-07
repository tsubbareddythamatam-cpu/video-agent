package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApprovalAgentTest {

    private final ApprovalAgent agent = new ApprovalAgent();

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("ApprovalAgent");
        assertThat(agent.health()).isEqualTo("UP");
    }

    @Test
    void parksJobAtWaitingApproval() {
        VideoJob job = new VideoJob("Shiva");
        job.setStatus(VideoJob.Status.METADATA_READY);
        job.setTitle("A Title");
        job.setTags("a, b");
        job.setQcReport("PASS\nall good");
        job.setCopyrightRisk("LOW");

        agent.run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    @Test
    void toleratesNullMetadataFields() {
        VideoJob job = new VideoJob("Bare topic");
        job.setStatus(VideoJob.Status.METADATA_READY);

        agent.run(job);   // qcReport null -> firstLine falls back to "-"

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    @Test
    void toleratesBlankQcReport() {
        VideoJob job = new VideoJob("Topic");
        job.setQcReport("   ");

        agent.run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }
}
