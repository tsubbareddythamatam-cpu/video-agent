package com.subba.videoagent.agent;

import com.subba.videoagent.agent.LearningAgent.LearningReport;
import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LearningAgentTest {

    @TempDir
    Path workDir;

    private LearningAgent learning(AnalyticsAgent analytics) {
        return new LearningAgent(workDir.toString(), analytics);
    }

    private AnalyticsAgent analytics() throws Exception {
        return new AnalyticsAgent(workDir.toString());
    }

    private void writeJobJson(String fileName, String json) throws Exception {
        Path jobs = Files.createDirectories(workDir.resolve("jobs"));
        Files.writeString(jobs.resolve(fileName), json);
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(learning(analytics()).name()).isEqualTo("LearningAgent");
    }

    @Test
    void emptyFactoryProducesHumanRulesAndGettingStartedAdvice() throws Exception {
        LearningReport report = learning(analytics()).analyse();

        assertThat(report.humanRules()).isEqualTo(LearningAgent.HUMAN_RULES);
        assertThat(report.learnedRules())
                .anyMatch(r -> r.contains("No published videos recorded yet"));
        assertThat(report.metrics())
                .containsEntry("totalJobs", 0)
                .containsEntry("costLogRows", 0)
                .containsEntry("publishedVideos", 0);
        assertThat(report.generatedAt()).isNotBlank();
        Path md = workDir.resolve("learned-rules.md");
        assertThat(md).exists();
        assertThat(Files.readString(md))
                .contains("HUMAN rules")
                .contains("Male deities NEVER wear a nose ring");
    }

    @Test
    void costLogIsSummedAndMalformedRowsSkipped() throws Exception {
        Files.writeString(workDir.resolve("cost-log.csv"),
                "timestamp,topic,agent,cost_inr,flow_credits\n"
                + "2026-12-01 10:00:00,Topic A,ScriptAgent,10.5,10\n"
                + "2026-12-01 10:01:00,Topic A,VideoAgent,oops,10\n"
                + "2026-12-01 10:02:00,Topic B,VideoAgent,20.0,10\n"
                + "short,row\n");

        LearningReport report = learning(analytics()).analyse();

        assertThat(report.metrics())
                .containsEntry("costLogRows", 2)
                .containsEntry("totalCostInr", 30.5)
                .containsEntry("totalFlowCredits", 20);
    }

    @Test
    void jobCheckpointsDriveQcAndStopMetrics() throws Exception {
        writeJobJson("a.json",
                "{\"topic\":\"A\",\"status\":\"QC_FAILED\",\"qcReport\":\"FAIL blur\"}");
        writeJobJson("b.json",
                "{\"topic\":\"B\",\"status\":\"COPYRIGHT_BLOCKED\",\"qcReport\":\"PASS sharp\"}");
        writeJobJson("c.json",
                "{\"topic\":\"C\",\"status\":\"FAILED\",\"qcReport\":\"pass fine\","
                + "\"rejectionReason\":\"weak title\"}");
        writeJobJson("broken.json", "{ not json");

        LearningReport report = learning(analytics()).analyse();

        assertThat(report.metrics()).containsEntry("totalJobs", 3);
        assertThat(report.metrics()).containsEntry("qcPass", 2L);
        assertThat(report.metrics()).containsEntry("qcFail", 1L);
        @SuppressWarnings("unchecked")
        java.util.Map<String, Long> stops =
                (java.util.Map<String, Long>) report.metrics().get("stopsByStage");
        assertThat(stops).containsEntry("QC", 1L)
                .containsEntry("COPYRIGHT", 1L)
                .containsEntry("HUMAN REJECTION", 1L);
        assertThat(report.learnedRules())
                .anyMatch(r -> r.contains("QC fails 33%"))
                .anyMatch(r -> r.contains("Jobs stop most often at"));
    }

    @Test
    void publishedVideosDriveCostPerVideoAndBestPerformer() throws Exception {
        AnalyticsAgent analytics = analytics();
        var a = analytics.record("http://a", "youtube", "Average Video", "j1");
        analytics.updateStats(a.getId(), 100L, 0L, 0L);
        var b = analytics.record("http://b", "youtube", "Best Video", "j2");
        analytics.updateStats(b.getId(), 5000L, 0L, 0L);
        analytics.setAbWinnerForJob("j1", "Winning Title");
        Files.writeString(workDir.resolve("cost-log.csv"),
                "timestamp,topic,agent,cost_inr,flow_credits\n"
                + "2026-12-01 10:00:00,T,VideoAgent,100.0,20\n");

        LearningReport report = learning(analytics).analyse();

        assertThat(report.metrics()).containsEntry("publishedVideos", 2);
        assertThat(report.metrics()).containsEntry("avgCostInrPerPostedVideo", 50.0);
        assertThat(report.metrics()).containsEntry("bestVideoTitle", "Best Video");
        assertThat(report.metrics()).containsEntry("bestVideoViews", 5000L);
        assertThat(report.metrics()).containsEntry("videosWithAbWinner", 1L);
        assertThat(report.learnedRules())
                .anyMatch(r -> r.contains("Average recorded cost per posted video"))
                .anyMatch(r -> r.contains("Best performer so far"))
                .anyMatch(r -> r.contains("A/B winner"));
    }

    @Test
    void highQcFailRateProducesPromptAdvice() throws Exception {
        writeJobJson("a.json", "{\"topic\":\"A\",\"status\":\"QC_FAILED\",\"qcReport\":\"FAIL\"}");
        writeJobJson("b.json", "{\"topic\":\"B\",\"status\":\"QC_FAILED\",\"qcReport\":\"FAIL\"}");
        writeJobJson("c.json", "{\"topic\":\"C\",\"status\":\"POSTED\",\"qcReport\":\"PASS\"}");

        LearningReport report = learning(analytics()).analyse();

        assertThat(report.learnedRules())
                .anyMatch(r -> r.contains("Prompts need stronger character/look wording"));
    }

    @Test
    void runTriggersAnAnalysis() throws Exception {
        learning(analytics()).run(new VideoJob("Topic"));
        assertThat(workDir.resolve("learned-rules.md")).exists();
    }
}
