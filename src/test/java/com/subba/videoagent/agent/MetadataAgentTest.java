package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.support.ChatClientMocks;
import com.subba.videoagent.support.TestMedia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MetadataAgentTest {

    @TempDir
    Path dir;

    private static final String FULL =
            "TITLE: Shiva Opens His Eyes 🔱 #shorts\n"
            + "DESCRIPTION: A divine reveal.\nHar Har Mahadev\n"
            + "TAGS: shiva, mahadev, shorts, telugu, devotional, om, namah, shivaya, har, mahakal";

    private VideoJob job() throws Exception {
        Path clip = TestMedia.createClip(dir.resolve("clip.mp4"));
        VideoJob job = new VideoJob("Shiva");
        job.setScript("the script");
        job.setQcReport("PASS");
        job.setVideoFile(clip);
        job.setStatus(VideoJob.Status.COPYRIGHT_PASSED);
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(new MetadataAgent(ChatClientMocks.returning(FULL).builder()).name())
                .isEqualTo("MetadataAgent");
    }

    @Test
    void parsesTitleDescriptionAndTags() throws Exception {
        VideoJob job = job();

        new MetadataAgent(ChatClientMocks.returning(FULL).builder()).run(job);

        assertThat(job.getTitle()).isEqualTo("Shiva Opens His Eyes 🔱 #shorts");
        assertThat(job.getDescription()).startsWith("A divine reveal.");
        assertThat(job.getTags()).startsWith("shiva, mahadev");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.METADATA_READY);
    }

    @Test
    void thumbnailFrameIsExtractedFromTheClip() throws Exception {
        VideoJob job = job();

        new MetadataAgent(ChatClientMocks.returning(FULL).builder()).run(job);

        assertThat(job.getThumbnailFile()).isNotNull();
        assertThat(job.getThumbnailFile()).exists();
    }

    @Test
    void missingLinesLeaveFieldsNull() throws Exception {
        VideoJob job = job();

        new MetadataAgent(ChatClientMocks.returning("TITLE: Only A Title").builder()).run(job);

        assertThat(job.getTitle()).isEqualTo("Only A Title");
        assertThat(job.getDescription()).isNull();
        assertThat(job.getTags()).isNull();
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.METADATA_READY);
    }

    @Test
    void scriptAndQcReportAreSentToTheModel() throws Exception {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning(FULL);
        new MetadataAgent(chat.builder()).run(job());
        assertThat(chat.userCaptor().getValue()).contains("the script").contains("PASS");
    }

    @Test
    void providerFailurePropagates() {
        MetadataAgent agent = new MetadataAgent(
                ChatClientMocks.failing(new RuntimeException("down")).builder());
        VideoJob job = new VideoJob("Shiva");
        job.setVideoFile(dir.resolve("whatever.mp4"));

        assertThatThrownBy(() -> agent.run(job))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
