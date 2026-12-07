package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoAnalytics;
import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AnalyticsAgentTest {

    @TempDir
    Path workDir;

    private AnalyticsAgent agent() throws Exception {
        return new AnalyticsAgent(workDir.toString());
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(agent().name()).isEqualTo("AnalyticsAgent");
    }

    @Test
    void recordStoresEntryWithIdAndNormalisedPlatform() throws Exception {
        AnalyticsAgent agent = agent();

        VideoAnalytics v = agent.record(" https://youtube.com/shorts/x ", "YouTube", "Title", "job-1");

        assertThat(v.getId()).isNotBlank();
        assertThat(v.getUrl()).isEqualTo("https://youtube.com/shorts/x");
        assertThat(v.getPlatform()).isEqualTo("youtube");
        assertThat(v.getTitle()).isEqualTo("Title");
        assertThat(v.getJobId()).isEqualTo("job-1");
        assertThat(v.getViews()).isZero();
        assertThat(agent.list()).containsExactly(v);
    }

    @Test
    void recordRequiresUrlAndPlatform() throws Exception {
        AnalyticsAgent agent = agent();
        assertThatThrownBy(() -> agent.record(" ", "youtube", "t", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("url is required");
        assertThatThrownBy(() -> agent.record("http://x", null, "t", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("platform is required");
        assertThat(agent.list()).isEmpty();
    }

    @Test
    void recordsSurviveReloadFromDisk() throws Exception {
        agent().record("http://a", "youtube", "A", null);
        agent().record("http://b", "instagram", "B", null);

        AnalyticsAgent reloaded = agent();
        assertThat(reloaded.list()).extracting(VideoAnalytics::getTitle)
                .containsExactly("A", "B");
    }

    @Test
    void updateStatsChangesOnlyNonNullFields() throws Exception {
        AnalyticsAgent agent = agent();
        VideoAnalytics v = agent.record("http://a", "youtube", "A", null);

        VideoAnalytics updated = agent.updateStats(v.getId(), 1200L, null, 25L);

        assertThat(updated.getViews()).isEqualTo(1200L);
        assertThat(updated.getLikes()).isZero();
        assertThat(updated.getComments()).isEqualTo(25L);
    }

    @Test
    void updateStatsWithUnknownIdFails() throws Exception {
        AnalyticsAgent agent = agent();
        assertThatThrownBy(() -> agent.updateStats("nope", 1L, 1L, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown analytics id");
    }

    @Test
    void abWinnerIsRecordedForTheMatchingJobOnly() throws Exception {
        AnalyticsAgent agent = agent();
        VideoAnalytics a = agent.record("http://a", "youtube", "A", "job-1");
        VideoAnalytics b = agent.record("http://b", "youtube", "B", "job-2");

        agent.setAbWinnerForJob("job-2", "Title B wins");

        assertThat(a.getAbWinner()).isNull();
        assertThat(b.getAbWinner()).isEqualTo("Title B wins");
    }

    @Test
    void abWinnerForUnknownOrNullJobIsIgnored() throws Exception {
        AnalyticsAgent agent = agent();
        agent.record("http://a", "youtube", "A", "job-1");

        agent.setAbWinnerForJob("missing", "x");
        agent.setAbWinnerForJob(null, "x");

        assertThat(agent.list().get(0).getAbWinner()).isNull();
    }

    @Test
    void corruptStoreFileFailsConstruction() throws Exception {
        Files.writeString(workDir.resolve("analytics.json"), "not json at all");
        assertThatThrownBy(() -> new AnalyticsAgent(workDir.toString()))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void runIsANoOpProbe() throws Exception {
        agent().run(new VideoJob("Topic"));   // must simply not throw
    }
}
