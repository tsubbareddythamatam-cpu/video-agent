package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoAnalytics;
import com.subba.videoagent.model.VideoJob;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * AGENT — LEARNING (Phase 3)
 * Reads the factory's own records — work/cost-log.csv, the job checkpoints
 * in work/jobs/, and the analytics store — and turns them into simple,
 * honest learned rules:
 *   - average cost per posted video
 *   - QC fail rate (how often the vision check rejects a clip)
 *   - the most common place jobs stop (QC / copyright / other failure)
 *   - which A/B winners and view counts the channel is seeing
 *
 * The report is written to work/learned-rules.md and returned by
 * GET /api/learning/rules. The standing channel rules are HUMAN rules:
 * they are copied into every report verbatim and are NEVER overwritten
 * or "learned away" — the numbers only add advice below them.
 */
@Service
public class LearningAgent implements Agent {

    /** Standing channel rules, set by the owner. Never edited by learning. */
    public static final List<String> HUMAN_RULES = List.of(
            "Male deities NEVER wear a nose ring (mukku pudaka).",
            "Shiva's third eye = soft golden light only, never fire.",
            "Telugu dialogue is always written in Telugu script, never transliteration.",
            "Nothing is posted without QC PASS + copyright check + human approval.",
            "Video generation prompts must be 890-900 characters.",
            "Use generated music only; a film song is used only when the owner supplies the audio himself."
    );

    /** One learning report. */
    public record LearningReport(
            List<String> humanRules,
            List<String> learnedRules,
            Map<String, Object> metrics,
            String generatedAt) {}

    private final Path workDir;
    private final AnalyticsAgent analytics;
    private final ObjectMapper json = new ObjectMapper();

    public LearningAgent(@Value("${video-agent.work-dir}") String workDir,
                         AnalyticsAgent analytics) {
        this.workDir = Path.of(workDir);
        this.analytics = analytics;
    }

    @Override
    public String name() { return "LearningAgent"; }

    /** Runs the analysis, writes work/learned-rules.md, returns the report. */
    public LearningReport analyse() throws IOException {
        Map<String, Object> metrics = new LinkedHashMap<>();
        List<String> learned = new ArrayList<>();

        // ---- Cost side (work/cost-log.csv) ----
        double totalCostInr = 0;
        int costRows = 0;
        int totalFlowCredits = 0;
        Path costLog = workDir.resolve("cost-log.csv");
        if (Files.exists(costLog)) {
            for (String line : Files.readAllLines(costLog)) {
                if (line.startsWith("timestamp") || line.isBlank()) continue;
                String[] p = line.split(",");
                if (p.length < 5) continue;
                try {
                    totalCostInr += Double.parseDouble(p[3]);
                    totalFlowCredits += Integer.parseInt(p[4].strip());
                    costRows++;
                } catch (NumberFormatException ignored) { /* skip malformed row */ }
            }
        }
        metrics.put("costLogRows", costRows);
        metrics.put("totalCostInr", totalCostInr);
        metrics.put("totalFlowCredits", totalFlowCredits);

        // ---- Job side (work/jobs/*.json checkpoints) ----
        List<VideoJob> jobs = loadJobs();
        metrics.put("totalJobs", jobs.size());

        long qcPass = jobs.stream().filter(j -> startsWith(j.getQcReport(), "PASS")).count();
        long qcFail = jobs.stream().filter(j -> startsWith(j.getQcReport(), "FAIL")).count();
        double qcFailRate = (qcPass + qcFail) == 0 ? 0 : (double) qcFail / (qcPass + qcFail);
        metrics.put("qcPass", qcPass);
        metrics.put("qcFail", qcFail);
        metrics.put("qcFailRate", round3(qcFailRate));
        if (qcPass + qcFail > 0) {
            learned.add(String.format(
                    "QC fails %.0f%% of clips (%d of %d checked). %s",
                    qcFailRate * 100, qcFail, qcPass + qcFail,
                    qcFailRate > 0.3
                            ? "Prompts need stronger character/look wording before generation."
                            : "Prompt quality is healthy — keep the current wording pattern."));
        }

        Map<String, Long> stops = new LinkedHashMap<>();
        for (VideoJob j : jobs) {
            switch (j.getStatus()) {
                case QC_FAILED -> stops.merge("QC", 1L, Long::sum);
                case COPYRIGHT_BLOCKED -> stops.merge("COPYRIGHT", 1L, Long::sum);
                case FAILED -> stops.merge("FAILED (error/budget)", 1L, Long::sum);
                default -> { /* not a stop */ }
            }
        }
        long rejected = jobs.stream().filter(j -> j.getRejectionReason() != null).count();
        if (rejected > 0) stops.merge("HUMAN REJECTION", rejected, Long::sum);
        metrics.put("stopsByStage", stops);
        stops.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .ifPresent(e -> learned.add(
                        "Jobs stop most often at " + e.getKey() + " (" + e.getValue()
                        + " times). Fix that stage first — it is the factory's bottleneck."));

        // ---- Published side (analytics store) ----
        List<VideoAnalytics> published = analytics.list();
        metrics.put("publishedVideos", published.size());
        if (!published.isEmpty()) {
            double avgCost = totalCostInr / published.size();
            metrics.put("avgCostInrPerPostedVideo", round3(avgCost));
            learned.add(String.format(
                    "Average recorded cost per posted video: Rs %.2f across %d videos "
                    + "(free-tier pipeline — Flow credits are the real currency: %d used so far).",
                    avgCost, published.size(), totalFlowCredits));

            published.stream()
                    .filter(v -> v.getViews() > 0)
                    .max((a, b) -> Long.compare(a.getViews(), b.getViews()))
                    .ifPresent(best -> {
                        metrics.put("bestVideoTitle", best.getTitle());
                        metrics.put("bestVideoViews", best.getViews());
                        learned.add("Best performer so far: \"" + best.getTitle() + "\" with "
                                + best.getViews() + " views — make more in that pattern.");
                    });

            long withWinner = published.stream().filter(v -> v.getAbWinner() != null).count();
            metrics.put("videosWithAbWinner", withWinner);
            if (withWinner > 0) {
                learned.add(withWinner + " video(s) have a recorded A/B winner — "
                        + "reuse the winning title/thumbnail wording style on similar topics.");
            }
        } else {
            learned.add("No published videos recorded yet — add them via POST /api/analytics/videos "
                    + "so cost-per-video and best-performer rules can be learned.");
        }

        if (learned.isEmpty()) {
            learned.add("Not enough data yet — run a few jobs end to end and check back.");
        }

        LearningReport report = new LearningReport(
                HUMAN_RULES, learned, metrics,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        writeReportFile(report);
        return report;
    }

    private List<VideoJob> loadJobs() throws IOException {
        Path jobsDir = workDir.resolve("jobs");
        if (!Files.isDirectory(jobsDir)) return List.of();
        List<VideoJob> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(jobsDir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                try {
                    out.add(json.readValue(f.toFile(), VideoJob.class));
                } catch (IOException ignored) { /* skip a corrupt checkpoint */ }
            }
        }
        return out;
    }

    private void writeReportFile(LearningReport report) throws IOException {
        StringBuilder md = new StringBuilder();
        md.append("# Learned rules — generated ").append(report.generatedAt()).append("\n\n");
        md.append("## HUMAN rules (standing channel rules — never overwritten)\n\n");
        for (String r : report.humanRules()) md.append("- ").append(r).append("\n");
        md.append("\n## Learned rules (from the factory's own records)\n\n");
        for (String r : report.learnedRules()) md.append("- ").append(r).append("\n");
        md.append("\n## Metrics\n\n");
        report.metrics().forEach((k, v) -> md.append("- ").append(k).append(": ").append(v).append("\n"));
        Files.writeString(workDir.resolve("learned-rules.md"), md.toString());
    }

    private boolean startsWith(String text, String prefix) {
        return text != null && text.strip().toUpperCase().startsWith(prefix);
    }

    private double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    @Override
    public void run(VideoJob job) throws IOException {
        analyse();
    }
}
