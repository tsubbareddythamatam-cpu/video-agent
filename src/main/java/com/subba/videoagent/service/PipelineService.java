package com.subba.videoagent.service;

import com.subba.videoagent.agent.*;
import com.subba.videoagent.event.EventPublisher;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.FreeQuotaExhaustedException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.stream.Stream;

/**
 * Orchestrator — runs the agents in order and stops at the first failure.
 *
 * Order: Script -> Prompt -> Video -> QC -> CopyrightCheck -> Metadata
 *        -> A/B variants -> Approval gate (WAITING_APPROVAL)
 *        -> [human approve] -> Posting.
 *
 * Phase 2/3 wiring:
 *  - CHECKPOINTS: after every stage the job is written to
 *    work/jobs/<jobId>.json; on startup all checkpoints are reloaded, so a
 *    restart never loses a job (a paused Flow job can still be resumed).
 *  - EVENTS: lifecycle + cost events go through EventPublisher (log-only by
 *    default, Kafka when video-agent.kafka.enabled=true).
 *  - NOTIFICATIONS: NotificationAgent fires on WAITING_APPROVAL and POSTED.
 *  - Every completed agent run is recorded with CostControlAgent; a budget
 *    stop fails the job.
 */
@Service
public class PipelineService {

    private static final Logger log = LoggerFactory.getLogger(PipelineService.class);

    /** Flow credits charged for one generated clip in manual Flow mode. */
    private static final int FLOW_CREDITS_PER_CLIP = 10;

    private final ScriptAgent scriptAgent;
    private final PromptAgent promptAgent;
    private final VideoAgent videoAgent;
    private final QcAgent qcAgent;
    private final CopyrightCheckAgent copyrightCheckAgent;
    private final MetadataAgent metadataAgent;
    private final ABTestAgent abTestAgent;
    private final ApprovalAgent approvalAgent;
    private final CostControlAgent costControlAgent;
    private final PostingAgent postingAgent;
    private final NotificationAgent notificationAgent;
    private final LocalizationAgent localizationAgent;
    private final RepurposeAgent repurposeAgent;
    private final AnalyticsAgent analyticsAgent;
    private final ReferenceVideoAnalysisAgent referenceVideoAnalysisAgent;
    private final ReferenceImageAnalysisAgent referenceImageAnalysisAgent;
    private final DialogExtractionAgent dialogExtractionAgent;
    private final VFXAnalysisAgent vfxAnalysisAgent;
    private final StyleProfileAgent styleProfileAgent;
    private final StoryboardGenerationAgent storyboardGenerationAgent;
    private final PromptGenerationAgent promptGenerationAgent;
    private final EnhancedVideoGenerationAgent enhancedVideoGenerationAgent;
    private final VoiceGenerationAgent voiceGenerationAgent;
    private final MusicGenerationAgent musicGenerationAgent;
    private final SubtitleGenerationAgent subtitleGenerationAgent;
    private final VFXEnhancementAgent vfxEnhancementAgent;
    private final FinalVideoComposerAgent finalVideoComposerAgent;
    private final VideoValidationAgent videoValidationAgent;
    private final EventPublisher events;

    private final Path jobsDir;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, VideoJob> jobs = new ConcurrentHashMap<>();
    private final java.util.Set<String> resumingJobs = ConcurrentHashMap.newKeySet();

    /** Backward-compatible constructor for existing integrations and tests. */
    @Autowired
    public PipelineService(ScriptAgent scriptAgent, PromptAgent promptAgent, VideoAgent videoAgent,
                           QcAgent qcAgent, CopyrightCheckAgent copyrightCheckAgent,
                           MetadataAgent metadataAgent, ABTestAgent abTestAgent,
                           ApprovalAgent approvalAgent, CostControlAgent costControlAgent,
                           PostingAgent postingAgent, NotificationAgent notificationAgent,
                           LocalizationAgent localizationAgent, RepurposeAgent repurposeAgent,
                           AnalyticsAgent analyticsAgent, EventPublisher events,
                           @Value("${video-agent.work-dir}") String workDir) throws IOException {
        this(scriptAgent, promptAgent, videoAgent, qcAgent, copyrightCheckAgent,
                metadataAgent, abTestAgent, approvalAgent, costControlAgent,
                postingAgent, notificationAgent, localizationAgent, repurposeAgent,
                analyticsAgent,
                new ReferenceVideoAnalysisAgent(), new ReferenceImageAnalysisAgent(),
                new DialogExtractionAgent(), new VFXAnalysisAgent(), new StyleProfileAgent(),
                new StoryboardGenerationAgent(), new PromptGenerationAgent(),
                new EnhancedVideoGenerationAgent(), new VoiceGenerationAgent(),
                new MusicGenerationAgent(), new SubtitleGenerationAgent(),
                new VFXEnhancementAgent(), new FinalVideoComposerAgent(),
                new VideoValidationAgent(), events, workDir);
    }

    public PipelineService(ScriptAgent scriptAgent, PromptAgent promptAgent, VideoAgent videoAgent,
                           QcAgent qcAgent, CopyrightCheckAgent copyrightCheckAgent,
                           MetadataAgent metadataAgent, ABTestAgent abTestAgent,
                           ApprovalAgent approvalAgent, CostControlAgent costControlAgent,
                           PostingAgent postingAgent, NotificationAgent notificationAgent,
                           LocalizationAgent localizationAgent, RepurposeAgent repurposeAgent,
                           AnalyticsAgent analyticsAgent,
                           ReferenceVideoAnalysisAgent referenceVideoAnalysisAgent,
                           ReferenceImageAnalysisAgent referenceImageAnalysisAgent,
                           DialogExtractionAgent dialogExtractionAgent,
                           VFXAnalysisAgent vfxAnalysisAgent,
                           StyleProfileAgent styleProfileAgent,
                           StoryboardGenerationAgent storyboardGenerationAgent,
                           PromptGenerationAgent promptGenerationAgent,
                           EnhancedVideoGenerationAgent enhancedVideoGenerationAgent,
                           VoiceGenerationAgent voiceGenerationAgent,
                           MusicGenerationAgent musicGenerationAgent,
                           SubtitleGenerationAgent subtitleGenerationAgent,
                           VFXEnhancementAgent vfxEnhancementAgent,
                           FinalVideoComposerAgent finalVideoComposerAgent,
                           VideoValidationAgent videoValidationAgent,
                           EventPublisher events,
                           @Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.scriptAgent = scriptAgent;
        this.promptAgent = promptAgent;
        this.videoAgent = videoAgent;
        this.qcAgent = qcAgent;
        this.copyrightCheckAgent = copyrightCheckAgent;
        this.metadataAgent = metadataAgent;
        this.abTestAgent = abTestAgent;
        this.approvalAgent = approvalAgent;
        this.costControlAgent = costControlAgent;
        this.postingAgent = postingAgent;
        this.notificationAgent = notificationAgent;
        this.localizationAgent = localizationAgent;
        this.repurposeAgent = repurposeAgent;
        this.analyticsAgent = analyticsAgent;
        this.referenceVideoAnalysisAgent = referenceVideoAnalysisAgent;
        this.referenceImageAnalysisAgent = referenceImageAnalysisAgent;
        this.dialogExtractionAgent = dialogExtractionAgent;
        this.vfxAnalysisAgent = vfxAnalysisAgent;
        this.styleProfileAgent = styleProfileAgent;
        this.storyboardGenerationAgent = storyboardGenerationAgent;
        this.promptGenerationAgent = promptGenerationAgent;
        this.enhancedVideoGenerationAgent = enhancedVideoGenerationAgent;
        this.voiceGenerationAgent = voiceGenerationAgent;
        this.musicGenerationAgent = musicGenerationAgent;
        this.subtitleGenerationAgent = subtitleGenerationAgent;
        this.vfxEnhancementAgent = vfxEnhancementAgent;
        this.finalVideoComposerAgent = finalVideoComposerAgent;
        this.videoValidationAgent = videoValidationAgent;
        this.events = events;
        this.jobsDir = Path.of(workDir).resolve("jobs");
        Files.createDirectories(jobsDir);
    }

    /** Reloads every checkpointed job from work/jobs/ (restart recovery). */
    @PostConstruct
    public void loadCheckpoints() {
        try (Stream<Path> files = Files.list(jobsDir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                try {
                    VideoJob job = json.readValue(f.toFile(), VideoJob.class);
                    if (job.getId() != null) {
                        jobs.put(job.getId(), job);
                    }
                } catch (IOException e) {
                    log.warn("Skipping unreadable job checkpoint {}: {}", f, e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Could not list job checkpoints in {}: {}", jobsDir, e.getMessage());
        }
        if (!jobs.isEmpty()) {
            log.info("Reloaded {} job checkpoint(s) from {}", jobs.size(), jobsDir);
        }
    }

    /** Start a new pipeline run for a topic. Returns the job id. */
    public String start(String topic) {
        return start(topic, null, null);
    }

    /** Start a run; plannedAudio overrides the default audio source note. */
    public String start(String topic, String plannedAudio) {
        return start(topic, plannedAudio, null);
    }

    /** Start a run with an optional fact-checked research brief for ScriptAgent. */
    public String start(String topic, String plannedAudio, String brief) {
        return start(topic, plannedAudio, brief, 10);
    }

    /** Start with an explicit duration from 10 seconds to 7200 seconds (2 hours). */
    public String start(String topic, String plannedAudio, String brief, int durationSeconds) {
        VideoJob job = new VideoJob(topic);
        String id = UUID.randomUUID().toString();
        job.setId(id);
        job.setDurationSeconds(durationSeconds);
        if (plannedAudio != null && !plannedAudio.isBlank()) {
            job.setPlannedAudio(plannedAudio);
        }
        if (brief != null && !brief.isBlank()) {
            job.setBrief(brief);
        }
        jobs.put(id, job);
        persist(job);
        events.jobEvent("JOB_CREATED", job, Map.of());
        continuePipeline(job);
        return id;
    }

    public String startWithReferences(String topic, String plannedAudio, String brief,
                                      int durationSeconds, String referenceVideo,
                                      String referenceImage, Integer watermarkX,
                                      Integer watermarkY, Integer watermarkWidth,
                                      Integer watermarkHeight) {
        VideoJob job = new VideoJob(topic);
        String id = UUID.randomUUID().toString();
        job.setId(id);
        job.setDurationSeconds(durationSeconds);
        if (plannedAudio != null && !plannedAudio.isBlank()) job.setPlannedAudio(plannedAudio);
        if (brief != null && !brief.isBlank()) job.setBrief(brief);
        job.setReferenceVideo(referenceVideo);
        job.setReferenceImage(referenceImage);
        job.setWatermarkX(watermarkX);
        job.setWatermarkY(watermarkY);
        job.setWatermarkWidth(watermarkWidth);
        job.setWatermarkHeight(watermarkHeight);
        jobs.put(id, job);
        persist(job);
        events.jobEvent("JOB_CREATED", job, Map.of());
        continuePipeline(job);
        return id;
    }

    /** Resume a paused job (e.g. after the Flow clip was added to work/inbox/). */
    public VideoJob resume(String id) {
        VideoJob job = requireJob(id);
        if (!resumingJobs.add(id)) return job;
        try {
            if (job.getStatus() == VideoJob.Status.PAUSED_QUOTA) {
                if (job.getResumeStatus() == null) {
                    throw new IllegalStateException("Quota-paused job is missing its resume checkpoint.");
                }
                job.setStatus(job.getResumeStatus());
                job.setResumeStatus(null);
                job.setQuotaRetryAt(null);
                job.setError(null);
                persist(job);
            }
            continuePipeline(job);
        } finally {
            resumingJobs.remove(id);
        }
        return job;
    }

    @Scheduled(fixedDelayString = "${video-agent.free-quota.resume-check-ms:60000}")
    public void resumeJobsAfterQuotaRefresh() {
        LocalDateTime now = LocalDateTime.now();
        for (VideoJob job : jobs.values()) {
            if (job.getStatus() != VideoJob.Status.PAUSED_QUOTA || job.getQuotaRetryAt() == null) continue;
            try {
                if (!LocalDateTime.parse(job.getQuotaRetryAt()).isAfter(now)) resume(job.getId());
            } catch (RuntimeException e) {
                log.warn("Could not automatically resume quota-paused job {}: {}", job.getId(), e.getMessage());
            }
        }
    }

    public VideoJob get(String id) { return jobs.get(id); }

    /** Every known job (dashboard / learning). */
    public Collection<VideoJob> allJobs() { return jobs.values(); }

    /** Jobs currently in one status (dashboard approval queue). */
    public List<VideoJob> jobsByStatus(VideoJob.Status status) {
        return jobs.values().stream().filter(j -> j.getStatus() == status).toList();
    }

    /** Human approval at the gate. Only a WAITING_APPROVAL job can be approved. */
    public VideoJob approve(String id) {
        VideoJob job = requireJob(id);
        if (job.getStatus() != VideoJob.Status.WAITING_APPROVAL) {
            throw new IllegalStateException(
                    "Job is not waiting for approval. Status: " + job.getStatus());
        }
        job.setRejectionReason(null);
        job.setStatus(VideoJob.Status.APPROVED);
        persist(job);
        events.jobEvent("APPROVED", job, Map.of());
        log.info("Job APPROVED for '{}' — ready to post.", job.getTopic());
        return job;
    }

    /**
     * Human rejection at the gate. Sends the job back to the named stage and
     * re-runs the pipeline forward from there (it will park at the approval
     * gate again). stage: SCRIPT, PROMPT, VIDEO or METADATA.
     */
    public VideoJob reject(String id, String reason, String stage) {
        VideoJob job = requireJob(id);
        if (job.getStatus() != VideoJob.Status.WAITING_APPROVAL
                && job.getStatus() != VideoJob.Status.APPROVED) {
            throw new IllegalStateException(
                    "Only a job at the approval gate can be rejected. Status: " + job.getStatus());
        }
        if (stage == null || stage.isBlank()) {
            throw new IllegalArgumentException("Reject needs a stage: SCRIPT, PROMPT, VIDEO or METADATA.");
        }
        job.getPostProductionCompleted().clear();
        job.setAbVariantsComplete(false);
        job.setRejectionReason(reason);
        switch (stage.strip().toUpperCase()) {
            case "SCRIPT" -> {
                job.setScript(null);
                job.setVideoPrompt(null);
                job.setVideoFile(null);
                clearMetadata(job);
                job.setStatus(VideoJob.Status.NEW);
            }
            case "PROMPT" -> {
                job.setVideoPrompt(null);
                job.setVideoFile(null);
                clearMetadata(job);
                job.setStatus(VideoJob.Status.SCRIPTED);
            }
            case "VIDEO" -> {
                // Replace work/inbox/<topic>.mp4 first if the clip itself is wrong;
                // the Video stage re-reads whatever is in the inbox.
                job.setVideoFile(null);
                clearMetadata(job);
                job.setStatus(VideoJob.Status.PROMPTED);
            }
            case "METADATA" -> {
                clearMetadata(job);
                job.setStatus(VideoJob.Status.COPYRIGHT_PASSED);
            }
            default -> throw new IllegalArgumentException(
                    "Unknown stage '" + stage + "'. Use SCRIPT, PROMPT, VIDEO or METADATA.");
        }
        persist(job);
        events.jobEvent("REJECTED", job, Map.of(
                "reason", reason == null ? "" : reason,
                "backToStage", stage.strip().toUpperCase()));
        log.info("Job REJECTED for '{}' -> back to {} stage. Reason: {}", job.getTopic(), stage, reason);
        continuePipeline(job);
        return job;
    }

    /** Final step — only for an APPROVED job. */
    public VideoJob post(String id) {
        VideoJob job = requireJob(id);
        if (job.getStatus() != VideoJob.Status.APPROVED) {
            throw new IllegalStateException(
                    "Refusing to post: job is not APPROVED. Status: " + job.getStatus()
                    + ". Approve it first with POST /api/pipeline/" + id + "/approve");
        }
        try {
            postingAgent.run(job);
        } catch (RuntimeException e) {
            job.setError(e.getMessage());
            persist(job);
            throw e;
        }
        persist(job);
        events.jobEvent("POSTED", job, Map.of(
                "youtubeUrl", job.getYoutubeUrl() == null ? "" : job.getYoutubeUrl(),
                "instagramUrl", job.getInstagramUrl() == null ? "" : job.getInstagramUrl()));
        notificationAgent.notify(job, "POSTED");
        return job;
    }

    /** Records the human-picked A/B winner on the job and its analytics entry. */
    public VideoJob recordAbWinner(String id, String variant) {
        VideoJob job = requireJob(id);
        if (variant == null || variant.isBlank()) {
            throw new IllegalArgumentException("variant is required (the winning title or thumbnail text).");
        }
        job.setAbWinner(variant.strip());
        analyticsAgent.setAbWinnerForJob(id, job.getAbWinner());
        persist(job);
        log.info("A/B winner recorded for '{}': {}", job.getTopic(), job.getAbWinner());
        return job;
    }

    /** Hindi + English metadata variants for a job (LocalizationAgent). */
    public VideoJob localize(String id) {
        VideoJob job = requireJob(id);
        localizationAgent.localize(job);
        persist(job);
        return job;
    }

    /** Community-post + hooks pack for a job (RepurposeAgent). Returns the pack content. */
    public String repurpose(String id) {
        VideoJob job = requireJob(id);
        return repurposeAgent.repurpose(job);
    }

    private void continuePipeline(VideoJob job) {
        try {
            if (job.getStatus() == VideoJob.Status.NEW) {
                scriptAgent.run(job);
                recordCost(job, "ScriptAgent", 0, 0);
                log.info("Script done for '{}'", job.getTopic());
                stageDone(job, "SCRIPT");
            }
            if (job.getStatus() == VideoJob.Status.SCRIPTED) {
                promptAgent.run(job);
                recordCost(job, "PromptAgent", 0, 0);
                log.info("Prompt ({} chars) ready for '{}'", job.getVideoPrompt().length(), job.getTopic());
                stageDone(job, "PROMPT");
            }
            if (job.getStatus() == VideoJob.Status.PROMPTED) {
                videoAgent.run(job);   // may pause here in manual Flow mode
                recordCost(job, "VideoAgent", 0, FLOW_CREDITS_PER_CLIP);
                log.info("Video ready: {}", job.getVideoFile());
                stageDone(job, "VIDEO");
            }
            if (job.getStatus() == VideoJob.Status.VIDEO_READY) {
                qcAgent.run(job);
                recordCost(job, "QcAgent", 0, 0);
                log.info("QC {} for '{}'", job.getStatus(), job.getTopic());
                stageDone(job, "QC");
            }
            if (job.getStatus() == VideoJob.Status.QC_PASSED) {
                copyrightCheckAgent.run(job);
                recordCost(job, "CopyrightCheckAgent", 0, 0);
                log.info("Copyright {} ({}) for '{}'",
                        job.getStatus(), job.getCopyrightRisk(), job.getTopic());
                stageDone(job, "COPYRIGHT");
            }
            if (job.getStatus() == VideoJob.Status.COPYRIGHT_PASSED) {
                metadataAgent.run(job);
                recordCost(job, "MetadataAgent", 0, 0);
                log.info("Metadata ready: {}", job.getTitle());
                stageDone(job, "METADATA");
            }
            if (job.getStatus() == VideoJob.Status.METADATA_READY) {
                try {
                    if (!job.isAbVariantsComplete()) {
                        // Quota exhaustion pauses here so the variants can resume later.
                        abTestAgent.generateVariants(job);
                        recordCost(job, "ABTestAgent", 0, 0);
                        metadataAgent.renderThumbnailVariants(job);
                        job.setAbVariantsComplete(true);
                        persist(job);
                    }
                } catch (FreeQuotaExhaustedException e) {
                    throw e;
                } catch (RuntimeException e) {
                    log.warn("A/B variant generation failed for '{}': {}", job.getTopic(), e.getMessage());
                    job.setAbVariantsComplete(true);
                    persist(job);
                }
                runPostProductionStage(job);
                approvalAgent.run(job);   // parks the job at WAITING_APPROVAL
                persist(job);
                events.jobEvent("WAITING_APPROVAL", job, Map.of(
                        "title", job.getTitle() == null ? "" : job.getTitle()));
                notificationAgent.notify(job, "WAITING_APPROVAL");
            }
            // Posting happens only via POST /api/pipeline/{id}/post after approve.
        } catch (FreeQuotaExhaustedException e) {
            job.setResumeStatus(job.getStatus());
            job.setStatus(VideoJob.Status.PAUSED_QUOTA);
            job.setError(e.getMessage());
            job.setQuotaRetryAt(e.getRetryAt() == null ? null : e.getRetryAt().toString());
            persist(job);
            log.info("Pipeline paused for free quota on '{}'; retry at {}", job.getTopic(), job.getQuotaRetryAt());
            notificationAgent.notify(job, "FREE_QUOTA_EXHAUSTED");
        } catch (CostControlAgent.BudgetExceededException e) {
            job.setStatus(VideoJob.Status.FAILED);
            job.setError(e.getMessage());
            persist(job);
            log.warn("Pipeline stopped on budget for '{}': {}", job.getTopic(), e.getMessage());
        } catch (Exception e) {
            job.setError(e.getMessage());
            persist(job);
            log.warn("Pipeline paused/failed for '{}': {}", job.getTopic(), e.getMessage());
        }
    }

    private void runPostProductionStage(VideoJob job) {
        ExecutorService pool = Executors.newFixedThreadPool(
                Math.min(5, Runtime.getRuntime().availableProcessors()));
        try {
            List<Future<Agent>> analysis = new ArrayList<>();
            for (Agent agent : List.of(referenceVideoAnalysisAgent,
                    referenceImageAnalysisAgent, dialogExtractionAgent,
                    vfxAnalysisAgent, styleProfileAgent)) {
                if (!job.getPostProductionCompleted().contains(agent.name())) {
                    analysis.add(pool.submit(() ->
                            runPostProductionAgent(job, agent) ? agent : null));
                }
            }
            FreeQuotaExhaustedException quotaFailure = null;
            for (Future<Agent> future : analysis) {
                try {
                    Agent completed = future.get();
                    if (completed != null) markPostProductionComplete(job, completed);
                } catch (Exception e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof FreeQuotaExhaustedException quotaError) {
                        quotaFailure = quotaError;
                        continue;
                    }
                    log.warn("Post-production analysis task failed: {}", e.getMessage());
                }
            }
            if (quotaFailure != null) throw quotaFailure;
            for (Agent agent : List.of(storyboardGenerationAgent, promptGenerationAgent,
                    enhancedVideoGenerationAgent, voiceGenerationAgent,
                    musicGenerationAgent, subtitleGenerationAgent,
                    vfxEnhancementAgent, finalVideoComposerAgent,
                    videoValidationAgent)) {
                if (!job.getPostProductionCompleted().contains(agent.name())
                        && runPostProductionAgent(job, agent)) {
                    markPostProductionComplete(job, agent);
                }
            }
        } finally {
            pool.shutdownNow();
        }
        persist(job);
        stageDone(job, "POST_PRODUCTION");
    }

    private boolean runPostProductionAgent(VideoJob job, Agent agent) {
        try {
            agent.run(job);
            recordCost(job, agent.name(), 0, 0);
            log.info("{} completed for '{}'", agent.name(), job.getTopic());
            return true;
        } catch (RuntimeException e) {
            if (e instanceof FreeQuotaExhaustedException quotaError) throw quotaError;
            log.warn("{} failed for '{}': {}", agent.name(), job.getTopic(), e.getMessage());
            job.getAgentOutputs().put(agent.name(), "FAILED: " + e.getMessage());
        } catch (Exception e) {
            log.warn("{} failed for '{}': {}", agent.name(), job.getTopic(), e.getMessage());
            job.getAgentOutputs().put(agent.name(), "FAILED: " + e.getMessage());
        }
        return false;
    }

    private void markPostProductionComplete(VideoJob job, Agent agent) {
        job.getPostProductionCompleted().add(agent.name());
        persist(job);
    }

    /** Cost bookkeeping + the matching cost event, always together. */
    private void recordCost(VideoJob job, String agentName, double costInr, int flowCredits) {
        costControlAgent.recordRun(job, agentName, costInr, flowCredits);
        events.costEvent(job, agentName, costInr, flowCredits);
    }

    private void stageDone(VideoJob job, String stage) {
        persist(job);
        events.jobEvent("STAGE_COMPLETED", job, Map.of(
                "stage", stage,
                "status", job.getStatus().name()));
    }

    /** Writes the job checkpoint to work/jobs/<jobId>.json (best effort). */
    private void persist(VideoJob job) {
        if (job.getId() == null) return;
        try {
            json.writerWithDefaultPrettyPrinter()
                    .writeValue(jobsDir.resolve(job.getId() + ".json").toFile(), job);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not checkpoint job " + job.getId(), e);
        }
    }

    private void clearMetadata(VideoJob job) {
        job.setTitle(null);
        job.setDescription(null);
        job.setTags(null);
        job.setThumbnailFile(null);
        job.getTitleVariants().clear();
        job.getThumbnailTextVariants().clear();
        job.setAbWinner(null);
        job.getLocalizedTitles().clear();
        job.getLocalizedDescriptions().clear();
        job.getLocalizedTags().clear();
    }

    private VideoJob requireJob(String id) {
        VideoJob job = jobs.get(id);
        if (job == null) throw new IllegalArgumentException("Unknown job id: " + id);
        return job;
    }
}
