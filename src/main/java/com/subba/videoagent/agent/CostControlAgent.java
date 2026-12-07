package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * AGENT 8 — COST CONTROL
 * Every agent run is recorded here with its estimated cost:
 *   - Gemini chat/vision calls on the free tier  -> Rs 0
 *   - Google Flow clip generation               -> 10 Flow credits, Rs 0
 *   - Veo API clip (if ever used)               -> its per-clip estimate in Rs
 * Records live in memory AND are appended to work/cost-log.csv, so the daily
 * total survives restarts (today's total is re-read from the file at startup).
 *
 * Budget rule (video-agent.daily-budget-inr):
 *   0     -> FREE-ONLY mode: any step that would cost money stops the pipeline.
 *   > 0   -> the pipeline stops as soon as today's total passes the budget.
 * A stop is a BudgetExceededException with the numbers in the message.
 */
@Service
public class CostControlAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(CostControlAgent.class);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** One recorded agent run. */
    public record CostEntry(LocalDateTime at, String topic, String agent, double costInr, int flowCredits) {}

    /** Thrown when a run would break the daily budget / free-only rule. */
    public static class BudgetExceededException extends RuntimeException {
        public BudgetExceededException(String message) { super(message); }
    }

    private final List<CostEntry> entries = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> providerUseCounts = new java.util.concurrent.ConcurrentHashMap<>();
    private final Path logFile;
    private final double dailyBudgetInr;

    public CostControlAgent(@Value("${video-agent.work-dir}") String workDir,
                            @Value("${video-agent.daily-budget-inr:0}") double dailyBudgetInr) throws IOException {
        this.dailyBudgetInr = dailyBudgetInr;
        Path dir = Path.of(workDir);
        Files.createDirectories(dir);
        this.logFile = dir.resolve("cost-log.csv");
        loadTodayFromFile();
    }

    /**
     * Record one agent run for a job, update the job's totals, and enforce
     * the budget. Call AFTER the agent has done its work.
     */
    public synchronized void recordRun(VideoJob job, String agentName, double costInr, int flowCredits) {
        CostEntry entry = new CostEntry(LocalDateTime.now(), job.getTopic(), agentName, costInr, flowCredits);
        entries.add(entry);
        appendToFile(entry);

        job.setEstimatedCostInr(job.getEstimatedCostInr() + costInr);
        job.setFlowCreditsUsed(job.getFlowCreditsUsed() + flowCredits);

        double today = getTodayTotalInr();
        log.info("Cost: {} recorded Rs {} ({} Flow credits). Today total: Rs {} / budget Rs {}",
                agentName, costInr, flowCredits, today, dailyBudgetInr);

        if (dailyBudgetInr <= 0 && costInr > 0) {
            throw new BudgetExceededException(
                    "Free-only mode (video-agent.daily-budget-inr = 0) but " + agentName
                    + " cost Rs " + costInr + ". Set a daily budget in application.yml to allow paid steps.");
        }
        if (dailyBudgetInr > 0 && today > dailyBudgetInr) {
            throw new BudgetExceededException(
                    "Daily budget exceeded: spent Rs " + today + " today, budget is Rs " + dailyBudgetInr
                    + ". Pipeline stopped before " + agentName + " could add more cost.");
        }
    }

    @Override
    public String name() { return "CostControlAgent"; }

    /**
     * Cost control is a support agent, not a pipeline stage: PipelineService
     * calls recordRun() after every stage. run() is only a health probe.
     */
    @Override
    public void run(VideoJob job) {
        log.debug("CostControlAgent probe for '{}': today Rs {} / budget Rs {}",
                job.getTopic(), getTodayTotalInr(), dailyBudgetInr);
    }

    /**
     * Provider usage accounting (Phase 2): ProviderManagerService calls this
     * after a provider successfully serves a chat request, so the dashboard
     * can show which provider is doing the work. Also appended to
     * work/provider-usage.csv. Always zero cost on the free tiers we use.
     */
    public synchronized void noteProviderUse(String providerName) {
        providerUseCounts.merge(providerName, 1, Integer::sum);
        try {
            Path usageFile = logFile.resolveSibling("provider-usage.csv");
            boolean fresh = !Files.exists(usageFile);
            String line = (fresh ? "timestamp,provider\n" : "")
                    + TS.format(LocalDateTime.now()) + "," + providerName + "\n";
            Files.writeString(usageFile, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            log.warn("Could not write provider usage log: {}", ex.getMessage());
        }
    }

    /** Provider name -> number of chat calls served (this JVM run). */
    public Map<String, Integer> getProviderUseCounts() {
        return Map.copyOf(providerUseCounts);
    }

    /** Total INR spent today across all jobs. */
    public double getTodayTotalInr() {
        LocalDate today = LocalDate.now();
        return entries.stream()
                .filter(e -> e.at().toLocalDate().equals(today))
                .mapToDouble(CostEntry::costInr)
                .sum();
    }

    /** Total Flow credits used today across all jobs. */
    public int getTodayFlowCredits() {
        LocalDate today = LocalDate.now();
        return entries.stream()
                .filter(e -> e.at().toLocalDate().equals(today))
                .mapToInt(CostEntry::flowCredits)
                .sum();
    }

    public double getDailyBudgetInr() { return dailyBudgetInr; }

    private void appendToFile(CostEntry e) {
        try {
            boolean fresh = !Files.exists(logFile);
            String line = (fresh ? "timestamp,topic,agent,cost_inr,flow_credits\n" : "")
                    + TS.format(e.at()) + ","
                    + e.topic().replace(",", " ") + ","
                    + e.agent() + "," + e.costInr() + "," + e.flowCredits() + "\n";
            Files.writeString(logFile, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not write cost log " + logFile, ex);
        }
    }

    /** Re-read today's rows from the CSV so a restart keeps the same daily total. */
    private void loadTodayFromFile() {
        if (!Files.exists(logFile)) return;
        try {
            String todayPrefix = LocalDate.now().toString(); // yyyy-MM-dd
            for (String line : Files.readAllLines(logFile)) {
                if (!line.startsWith(todayPrefix)) continue;
                String[] p = line.split(",");
                if (p.length < 5) continue;
                entries.add(new CostEntry(
                        LocalDateTime.parse(p[0], TS),
                        p[1],
                        p[2],
                        Double.parseDouble(p[3]),
                        Integer.parseInt(p[4].strip())));
            }
        } catch (IOException | RuntimeException ex) {
            log.warn("Could not reload today's cost log {}: {}", logFile, ex.getMessage());
        }
    }
}
