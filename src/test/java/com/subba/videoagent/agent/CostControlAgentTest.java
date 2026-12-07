package com.subba.videoagent.agent;

import com.subba.videoagent.agent.CostControlAgent.BudgetExceededException;
import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CostControlAgentTest {

    @TempDir
    Path workDir;

    private CostControlAgent agent(double budget) throws Exception {
        return new CostControlAgent(workDir.toString(), budget);
    }

    private static VideoJob job() {
        return new VideoJob("Shiva, the great");   // comma also exercises CSV escaping
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(agent(0).name()).isEqualTo("CostControlAgent");
    }

    @Test
    void freeRunIsRecordedInMemoryJobTotalsAndCsv() throws Exception {
        CostControlAgent agent = agent(0);
        VideoJob job = job();

        agent.recordRun(job, "ScriptAgent", 0, 10);

        assertThat(job.getEstimatedCostInr()).isZero();
        assertThat(job.getFlowCreditsUsed()).isEqualTo(10);
        assertThat(agent.getTodayTotalInr()).isZero();
        assertThat(agent.getTodayFlowCredits()).isEqualTo(10);
        Path csv = workDir.resolve("cost-log.csv");
        assertThat(csv).exists();
        assertThat(Files.readString(csv))
                .contains("timestamp,topic,agent,cost_inr,flow_credits")
                .contains("Shiva  the great")       // comma replaced by space
                .contains("ScriptAgent");
    }

    @Test
    void paidStepInFreeOnlyModeThrows() throws Exception {
        CostControlAgent agent = agent(0);
        VideoJob job = job();

        assertThatThrownBy(() -> agent.recordRun(job, "VideoAgent", 42.5, 0))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("Free-only mode");
        // the run is still recorded before the guard fires
        assertThat(job.getEstimatedCostInr()).isEqualTo(42.5);
    }

    @Test
    void budgetCapStopsWhenTodayTotalPassesIt() throws Exception {
        CostControlAgent agent = agent(100);
        VideoJob job = job();

        agent.recordRun(job, "A", 60, 0);
        assertThatThrownBy(() -> agent.recordRun(job, "B", 50, 0))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("Daily budget exceeded");
        assertThat(agent.getTodayTotalInr()).isEqualTo(110.0);
    }

    @Test
    void spendExactlyAtBudgetIsAllowed() throws Exception {
        CostControlAgent agent = agent(100);
        agent.recordRun(job(), "A", 100, 0);
        assertThat(agent.getTodayTotalInr()).isEqualTo(100.0);
    }

    @Test
    void todayTotalsSurviveRestartViaCsvReload() throws Exception {
        CostControlAgent first = agent(0);
        first.recordRun(job(), "ScriptAgent", 0, 30);

        CostControlAgent second = agent(0);
        assertThat(second.getTodayFlowCredits()).isEqualTo(30);
    }

    @Test
    void malformedCsvRowsFromTodayAreSkippedOnLoad() throws Exception {
        String today = LocalDate.now().toString();
        Files.writeString(workDir.resolve("cost-log.csv"),
                "timestamp,topic,agent,cost_inr,flow_credits\n"
                + today + " 09:00:00,shortrow\n"                       // too few fields
                + today + " 09:01:00,Topic,Agent,not-a-number,5\n");   // bad number
        CostControlAgent agent = agent(0);
        assertThat(agent.getTodayTotalInr()).isZero();
    }

    @Test
    void oldCsvRowsAreNotCountedAsToday() throws Exception {
        Files.writeString(workDir.resolve("cost-log.csv"),
                "timestamp,topic,agent,cost_inr,flow_credits\n"
                + "2001-01-01 09:00:00,Old,Agent,500.0,99\n");
        CostControlAgent agent = agent(0);
        assertThat(agent.getTodayTotalInr()).isZero();
        assertThat(agent.getTodayFlowCredits()).isZero();
    }

    @Test
    void noteProviderUseCountsAndWritesUsageCsv() throws Exception {
        CostControlAgent agent = agent(0);

        agent.noteProviderUse("gemini");
        agent.noteProviderUse("gemini");
        agent.noteProviderUse("openai");

        assertThat(agent.getProviderUseCounts())
                .containsEntry("gemini", 2)
                .containsEntry("openai", 1);
        assertThat(Files.readString(workDir.resolve("provider-usage.csv")))
                .contains("timestamp,provider")
                .contains("gemini");
    }

    @Test
    void noteProviderUseSwallowsIoFailure() throws Exception {
        CostControlAgent agent = agent(0);
        // a directory where the usage file should be -> writes fail, agent must not
        Files.createDirectory(workDir.resolve("provider-usage.csv"));

        agent.noteProviderUse("gemini");

        assertThat(agent.getProviderUseCounts()).containsEntry("gemini", 1);
    }

    @Test
    void runProbeDoesNotThrowOrChangeTotals() throws Exception {
        CostControlAgent agent = agent(0);
        agent.run(job());
        assertThat(agent.getTodayTotalInr()).isZero();
    }

    @Test
    void unwritableCostLogFailsTheRecord() throws Exception {
        Files.createDirectory(workDir.resolve("cost-log.csv"));   // blocks appends
        CostControlAgent agent = agent(0);

        assertThatThrownBy(() -> agent.recordRun(job(), "A", 0, 0))
                .isInstanceOf(UncheckedIOException.class);
    }

    @Test
    void dailyBudgetGetter() throws Exception {
        assertThat(agent(250).getDailyBudgetInr()).isEqualTo(250.0);
    }
}
