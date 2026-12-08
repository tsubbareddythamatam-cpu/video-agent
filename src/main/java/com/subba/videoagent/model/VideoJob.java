package com.subba.videoagent.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** State that flows through every agent in the pipeline. */
public class VideoJob {

    public enum Status {
        NEW, SCRIPTED, PROMPTED, VIDEO_READY,
        QC_PASSED, QC_FAILED,
        COPYRIGHT_PASSED, COPYRIGHT_BLOCKED,
        METADATA_READY, WAITING_APPROVAL, APPROVED, REJECTED,
        POSTED, FAILED, PAUSED_QUOTA
    }

    private String id;              // pipeline job id (set by PipelineService)
    private final String topic;
    private Status status = Status.NEW;
    private int durationSeconds = 10;
    private String referenceVideo;
    private String referenceImage;
    private Integer watermarkX;
    private Integer watermarkY;
    private Integer watermarkWidth;
    private Integer watermarkHeight;

    private String brief;         // ResearchService output (fact-checked brief), optional ScriptAgent input
    private String script;        // ScriptAgent output (dialogue + scene beats)
    private String videoPrompt;   // PromptAgent output (890-900 char generation prompt)
    private Path videoFile;       // VideoAgent output (the generated clip)
    private String qcReport;      // QcAgent verdict details
    private String plannedAudio = "AI-generated background music; no film songs, no reused audio";
    private String copyrightRisk;   // CopyrightCheckAgent verdict: LOW / MEDIUM / HIGH
    private String copyrightReport; // CopyrightCheckAgent reasoning
    private String title;         // MetadataAgent output
    private String description;
    private String tags;          // comma separated
    private Path thumbnailFile;
    private List<String> titleVariants = new ArrayList<>();          // ABTestAgent output
    private List<String> thumbnailTextVariants = new ArrayList<>();  // ABTestAgent output
    private String abWinner;      // human-picked A/B winner (title or thumbnail text)
    private Map<String, String> localizedTitles = new LinkedHashMap<>();       // LocalizationAgent: lang -> title
    private Map<String, String> localizedDescriptions = new LinkedHashMap<>(); // LocalizationAgent: lang -> description
    private Map<String, String> localizedTags = new LinkedHashMap<>();         // LocalizationAgent: lang -> tags
    private String rejectionReason; // last human rejection at the approval gate
    private double estimatedCostInr;  // CostControlAgent totals for this job
    private int flowCreditsUsed;
    private String youtubeUrl;    // PostingAgent output
    private String instagramUrl;
    private Map<String, String> agentOutputs = new ConcurrentHashMap<>();
    private String error;
    private Status resumeStatus;
    private String quotaRetryAt;
    private Set<String> postProductionCompleted = ConcurrentHashMap.newKeySet();
    private boolean abVariantsComplete;

    @JsonCreator
    public VideoJob(@JsonProperty("topic") String topic) { this.topic = topic; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTopic() { return topic; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }

    public int getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(int durationSeconds) {
        if (durationSeconds < 10 || durationSeconds > 7200) {
            throw new IllegalArgumentException("Duration must be between 10 seconds and 7200 seconds.");
        }
        this.durationSeconds = durationSeconds;
    }

    public String getReferenceVideo() { return referenceVideo; }
    public void setReferenceVideo(String referenceVideo) { this.referenceVideo = referenceVideo; }
    public String getReferenceImage() { return referenceImage; }
    public void setReferenceImage(String referenceImage) { this.referenceImage = referenceImage; }
    public Integer getWatermarkX() { return watermarkX; }
    public void setWatermarkX(Integer watermarkX) { this.watermarkX = watermarkX; }
    public Integer getWatermarkY() { return watermarkY; }
    public void setWatermarkY(Integer watermarkY) { this.watermarkY = watermarkY; }
    public Integer getWatermarkWidth() { return watermarkWidth; }
    public void setWatermarkWidth(Integer watermarkWidth) { this.watermarkWidth = watermarkWidth; }
    public Integer getWatermarkHeight() { return watermarkHeight; }
    public void setWatermarkHeight(Integer watermarkHeight) { this.watermarkHeight = watermarkHeight; }

    public String getBrief() { return brief; }
    public void setBrief(String brief) { this.brief = brief; }

    public String getScript() { return script; }
    public void setScript(String script) { this.script = script; }

    public String getVideoPrompt() { return videoPrompt; }
    public void setVideoPrompt(String videoPrompt) { this.videoPrompt = videoPrompt; }

    public Path getVideoFile() { return videoFile; }
    public void setVideoFile(Path videoFile) { this.videoFile = videoFile; }

    public String getQcReport() { return qcReport; }
    public void setQcReport(String qcReport) { this.qcReport = qcReport; }

    public String getPlannedAudio() { return plannedAudio; }
    public void setPlannedAudio(String plannedAudio) { this.plannedAudio = plannedAudio; }

    public String getCopyrightRisk() { return copyrightRisk; }
    public void setCopyrightRisk(String copyrightRisk) { this.copyrightRisk = copyrightRisk; }

    public String getCopyrightReport() { return copyrightReport; }
    public void setCopyrightReport(String copyrightReport) { this.copyrightReport = copyrightReport; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public Path getThumbnailFile() { return thumbnailFile; }
    public void setThumbnailFile(Path thumbnailFile) { this.thumbnailFile = thumbnailFile; }

    public List<String> getTitleVariants() { return titleVariants; }
    public void setTitleVariants(List<String> titleVariants) { this.titleVariants = titleVariants; }

    public List<String> getThumbnailTextVariants() { return thumbnailTextVariants; }
    public void setThumbnailTextVariants(List<String> thumbnailTextVariants) { this.thumbnailTextVariants = thumbnailTextVariants; }

    public String getAbWinner() { return abWinner; }
    public void setAbWinner(String abWinner) { this.abWinner = abWinner; }

    public Map<String, String> getLocalizedTitles() { return localizedTitles; }
    public void setLocalizedTitles(Map<String, String> localizedTitles) { this.localizedTitles = localizedTitles; }

    public Map<String, String> getLocalizedDescriptions() { return localizedDescriptions; }
    public void setLocalizedDescriptions(Map<String, String> localizedDescriptions) { this.localizedDescriptions = localizedDescriptions; }

    public Map<String, String> getLocalizedTags() { return localizedTags; }
    public void setLocalizedTags(Map<String, String> localizedTags) { this.localizedTags = localizedTags; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public double getEstimatedCostInr() { return estimatedCostInr; }
    public void setEstimatedCostInr(double estimatedCostInr) { this.estimatedCostInr = estimatedCostInr; }

    public int getFlowCreditsUsed() { return flowCreditsUsed; }
    public void setFlowCreditsUsed(int flowCreditsUsed) { this.flowCreditsUsed = flowCreditsUsed; }

    public String getYoutubeUrl() { return youtubeUrl; }
    public void setYoutubeUrl(String youtubeUrl) { this.youtubeUrl = youtubeUrl; }

    public String getInstagramUrl() { return instagramUrl; }
    public void setInstagramUrl(String instagramUrl) { this.instagramUrl = instagramUrl; }

    public Map<String, String> getAgentOutputs() { return agentOutputs; }
    public void setAgentOutputs(Map<String, String> agentOutputs) {
        this.agentOutputs = agentOutputs == null ? new ConcurrentHashMap<>() : new ConcurrentHashMap<>(agentOutputs);
    }

    public String getError() { return error; }
    public void setError(String error) { this.error = error; }

    public Status getResumeStatus() { return resumeStatus; }
    public void setResumeStatus(Status resumeStatus) { this.resumeStatus = resumeStatus; }

    public String getQuotaRetryAt() { return quotaRetryAt; }
    public void setQuotaRetryAt(String quotaRetryAt) { this.quotaRetryAt = quotaRetryAt; }

    public Set<String> getPostProductionCompleted() { return postProductionCompleted; }
    public void setPostProductionCompleted(Set<String> postProductionCompleted) {
        this.postProductionCompleted = postProductionCompleted == null
                ? ConcurrentHashMap.newKeySet()
                : ConcurrentHashMap.newKeySet(postProductionCompleted.size());
        if (postProductionCompleted != null) this.postProductionCompleted.addAll(postProductionCompleted);
    }

    public boolean isAbVariantsComplete() { return abVariantsComplete; }
    public void setAbVariantsComplete(boolean abVariantsComplete) {
        this.abVariantsComplete = abVariantsComplete;
    }
}
