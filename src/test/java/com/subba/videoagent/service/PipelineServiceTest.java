package com.subba.videoagent.service;

import com.subba.videoagent.agent.*;
import com.subba.videoagent.event.EventPublisher;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.FreeQuotaExhaustedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Full lifecycle tests with every agent mocked. The stubs mirror the real
 * agents' status transitions so the service's own orchestration — gating,
 * rejection, checkpointing, cost stops — is what is actually verified.
 */
class PipelineServiceTest {

    @TempDir
    Path workDir;

    private final ScriptAgent script = mock(ScriptAgent.class);
    private final PromptAgent prompt = mock(PromptAgent.class);
    private final VideoAgent video = mock(VideoAgent.class);
    private final QcAgent qc = mock(QcAgent.class);
    private final CopyrightCheckAgent copyright = mock(CopyrightCheckAgent.class);
    private final MetadataAgent metadata = mock(MetadataAgent.class);
    private final ABTestAgent abTest = mock(ABTestAgent.class);
    private final ApprovalAgent approval = mock(ApprovalAgent.class);
    private final CostControlAgent costControl = mock(CostControlAgent.class);
    private final PostingAgent posting = mock(PostingAgent.class);
    private final NotificationAgent notification = mock(NotificationAgent.class);
    private final LocalizationAgent localization = mock(LocalizationAgent.class);
    private final RepurposeAgent repurpose = mock(RepurposeAgent.class);
    private final AnalyticsAgent analytics = mock(AnalyticsAgent.class);
    private final EventPublisher events = mock(EventPublisher.class);

    private PipelineService service;

    @BeforeEach
    void setUp() throws Exception {
        service = newPipeline();
        stubHappyPath();
    }

    private PipelineService newPipeline() throws Exception {
        return new PipelineService(script, prompt, video, qc, copyright, metadata, abTest,
                approval, costControl, posting, notification, localization, repurpose,
                analytics, events, workDir.toString());
    }

    private void stubHappyPath() throws Exception {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setScript("script");
            j.setStatus(VideoJob.Status.SCRIPTED);
            return null;
        }).when(script).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setVideoPrompt("x".repeat(895));
            j.setStatus(VideoJob.Status.PROMPTED);
            return null;
        }).when(prompt).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setVideoFile(workDir.resolve("clip.mp4"));
            j.setStatus(VideoJob.Status.VIDEO_READY);
            return null;
        }).when(video).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.QC_PASSED);
            return null;
        }).when(qc).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.COPYRIGHT_PASSED);
            return null;
        }).when(copyright).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setTitle("Title #shorts");
            j.setStatus(VideoJob.Status.METADATA_READY);
            return null;
        }).when(metadata).run(any());
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.WAITING_APPROVAL);
            return null;
        }).when(approval).run(any());
    }

    private String startWaitingJob() {
        String id = service.start("Shiva topic");
        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        return id;
    }

    // ---------- happy path ----------

    @Test
    void startRunsEveryStageToTheApprovalGate() throws Exception {
        String id = service.start("Shiva topic");

        VideoJob job = service.get(id);
        assertThat(job.getTopic()).isEqualTo("Shiva topic");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        verify(script).run(job);
        verify(prompt).run(job);
        verify(video).run(job);
        verify(qc).run(job);
        verify(copyright).run(job);
        verify(metadata).run(job);
        verify(abTest).generateVariants(job);
        verify(approval).run(job);
        verify(notification).notify(job, "WAITING_APPROVAL");
        verify(events, atLeastOnce()).jobEvent(eq("JOB_CREATED"), eq(job), anyMap());
        verify(events, atLeastOnce()).jobEvent(eq("WAITING_APPROVAL"), eq(job), anyMap());
        verify(costControl, atLeastOnce()).recordRun(eq(job), anyString(), anyDouble(), anyInt());
    }

    @Test
    void startWritesACheckpointFile() {
        String id = service.start("Shiva topic");
        assertThat(workDir.resolve("jobs").resolve(id + ".json")).exists();
    }

    @Test
    void quotaExhaustionPersistsPauseAndManualResumeContinuesFromScriptStage() throws Exception {
        doThrow(new FreeQuotaExhaustedException(
                "all free providers exhausted", LocalDateTime.now().plusHours(24)))
                .doAnswer(invocation -> {
                    VideoJob job = invocation.getArgument(0);
                    job.setScript("script");
                    job.setStatus(VideoJob.Status.SCRIPTED);
                    return null;
                })
                .when(script).run(any());

        String id = service.start("Quota topic");
        VideoJob paused = service.get(id);
        assertThat(paused.getStatus()).isEqualTo(VideoJob.Status.PAUSED_QUOTA);
        assertThat(paused.getResumeStatus()).isEqualTo(VideoJob.Status.NEW);
        assertThat(paused.getQuotaRetryAt()).isNotBlank();
        assertThat(paused.getError()).contains("FREE_QUOTA_EXHAUSTED");
        verify(notification).notify(paused, "FREE_QUOTA_EXHAUSTED");

        PipelineService reloaded = newPipeline();
        reloaded.loadCheckpoints();
        VideoJob restored = reloaded.get(id);
        assertThat(restored.getStatus()).isEqualTo(VideoJob.Status.PAUSED_QUOTA);
        assertThat(restored.getResumeStatus()).isEqualTo(VideoJob.Status.NEW);

        VideoJob resumed = reloaded.resume(id);
        assertThat(resumed.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        assertThat(resumed.getError()).isNull();
        assertThat(resumed.getResumeStatus()).isNull();
        verify(script, times(2)).run(any());
    }

    @Test
    void startStoresPlannedAudioAndBriefWhenGiven() {
        String id = service.start("Topic", "original song audio", "fact-checked brief");
        VideoJob job = service.get(id);
        assertThat(job.getPlannedAudio()).isEqualTo("original song audio");
        assertThat(job.getBrief()).isEqualTo("fact-checked brief");
    }

    @Test
    void blankPlannedAudioAndBriefAreIgnored() {
        String id = service.start("Topic", "  ", "");
        assertThat(service.get(id).getPlannedAudio())
                .isEqualTo("AI-generated background music; no film songs, no reused audio");
        assertThat(service.get(id).getBrief()).isNull();
    }

    @Test
    void checkpointsReloadIntoAFreshService() throws Exception {
        String id = startWaitingJob();

        PipelineService reloaded = newPipeline();
        assertThat(reloaded.get(id)).isNull();   // nothing in memory yet
        reloaded.loadCheckpoints();

        VideoJob job = reloaded.get(id);
        assertThat(job).isNotNull();
        assertThat(job.getTopic()).isEqualTo("Shiva topic");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    @Test
    void loadCheckpointsSkipsBrokenFiles() throws Exception {
        String id = startWaitingJob();
        Files.writeString(workDir.resolve("jobs").resolve("broken.json"), "{oops");

        PipelineService reloaded = newPipeline();
        reloaded.loadCheckpoints();   // must not throw

        assertThat(reloaded.get(id)).isNotNull();
        assertThat(reloaded.allJobs()).hasSize(1);
    }

    // ---------- pauses and stops ----------

    @Test
    void missingClipPausesAtPromptedAndResumeCompletes() throws Exception {
        doThrow(new IllegalStateException("No clip in inbox yet"))
                .doAnswer(inv -> {
                    VideoJob j = inv.getArgument(0);
                    j.setVideoFile(workDir.resolve("clip.mp4"));
                    j.setStatus(VideoJob.Status.VIDEO_READY);
                    return null;
                }).when(video).run(any());

        String id = service.start("Shiva topic");
        VideoJob paused = service.get(id);
        assertThat(paused.getStatus()).isEqualTo(VideoJob.Status.PROMPTED);
        assertThat(paused.getError()).contains("No clip in inbox");
        verify(qc, never()).run(any());

        VideoJob resumed = service.resume(id);
        assertThat(resumed.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    @Test
    void qcFailureStopsBeforeCopyright() throws Exception {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.QC_FAILED);
            return null;
        }).when(qc).run(any());

        String id = service.start("Shiva topic");

        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.QC_FAILED);
        verify(copyright, never()).run(any());
        verify(metadata, never()).run(any());
    }

    @Test
    void copyrightHighRiskStopsBeforeMetadata() throws Exception {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setCopyrightRisk("HIGH");
            j.setStatus(VideoJob.Status.COPYRIGHT_BLOCKED);
            return null;
        }).when(copyright).run(any());

        String id = service.start("Shiva topic");

        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_BLOCKED);
        verify(metadata, never()).run(any());
        verify(approval, never()).run(any());
    }

    @Test
    void budgetExceededMarksTheJobFailed() {
        doThrow(new CostControlAgent.BudgetExceededException("Daily budget exceeded"))
                .when(costControl).recordRun(any(), anyString(), anyDouble(), anyInt());

        String id = service.start("Shiva topic");

        VideoJob job = service.get(id);
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.FAILED);
        assertThat(job.getError()).contains("Daily budget exceeded");
    }

    @Test
    void abTestFailureDoesNotBlockTheGate() {
        doThrow(new RuntimeException("provider hiccup")).when(abTest).generateVariants(any());

        String id = service.start("Shiva topic");

        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    // ---------- approval gate ----------

    @Test
    void postBeforeApprovalIsRefused() {
        String id = startWaitingJob();
        assertThatThrownBy(() -> service.post(id))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Refusing to post");
        verify(posting, never()).run(any());
    }

    @Test
    void approveThenPostPublishesAndNotifies() {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setYoutubeUrl("https://youtube.com/shorts/abc");
            j.setStatus(VideoJob.Status.POSTED);
            return null;
        }).when(posting).run(any());
        String id = startWaitingJob();

        VideoJob approved = service.approve(id);
        assertThat(approved.getStatus()).isEqualTo(VideoJob.Status.APPROVED);

        VideoJob posted = service.post(id);
        assertThat(posted.getStatus()).isEqualTo(VideoJob.Status.POSTED);
        assertThat(posted.getYoutubeUrl()).isEqualTo("https://youtube.com/shorts/abc");
        verify(notification).notify(posted, "POSTED");
        verify(events).jobEvent(eq("POSTED"), eq(posted), anyMap());
    }

    @Test
    void approveTwiceIsRejected() {
        String id = startWaitingJob();
        service.approve(id);
        assertThatThrownBy(() -> service.approve(id))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not waiting for approval");
    }

    @Test
    void postFailureKeepsTheErrorAndPropagates() {
        doThrow(new IllegalStateException("client_secrets.json missing"))
                .when(posting).run(any());
        String id = startWaitingJob();
        service.approve(id);

        assertThatThrownBy(() -> service.post(id))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("client_secrets");
        assertThat(service.get(id).getError()).contains("client_secrets");
        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.APPROVED);
    }

    // ---------- rejection ----------

    @Test
    void rejectToScriptRerunsTheWholePipeline() throws Exception {
        String id = startWaitingJob();
        clearInvocations(script, prompt, video, qc, copyright, metadata);

        VideoJob job = service.reject(id, "weak opening", "SCRIPT");

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        assertThat(job.getRejectionReason()).isEqualTo("weak opening");
        verify(script).run(job);
        verify(prompt).run(job);
        verify(video).run(job);
        verify(metadata).run(job);
        verify(events).jobEvent(eq("REJECTED"), eq(job), anyMap());
    }

    @Test
    void rejectToPromptSkipsScript() throws Exception {
        String id = startWaitingJob();
        clearInvocations(script, prompt, video);

        VideoJob job = service.reject(id, "prompt too long", "prompt");

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        verify(script, never()).run(any());
        verify(prompt).run(job);
        verify(video).run(job);
    }

    @Test
    void rejectToVideoSkipsScriptAndPrompt() throws Exception {
        String id = startWaitingJob();
        clearInvocations(script, prompt, video, qc);

        VideoJob job = service.reject(id, "wrong costume", "VIDEO");

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        verify(script, never()).run(any());
        verify(prompt, never()).run(any());
        verify(video).run(job);
        verify(qc).run(job);
    }

    @Test
    void rejectToMetadataOnlyRerunsMetadata() throws Exception {
        String id = startWaitingJob();
        clearInvocations(script, prompt, video, qc, copyright, metadata);

        VideoJob job = service.reject(id, "bad title", "METADATA");

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        assertThat(job.getTitle()).isEqualTo("Title #shorts");
        verify(metadata).run(job);
        verify(script, never()).run(any());
        verify(video, never()).run(any());
        verify(copyright, never()).run(any());
    }

    @Test
    void rejectAlsoWorksFromApproved() {
        String id = startWaitingJob();
        service.approve(id);

        VideoJob job = service.reject(id, "changed my mind", "METADATA");

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
    }

    @Test
    void rejectWithUnknownStageFails() {
        String id = startWaitingJob();
        assertThatThrownBy(() -> service.reject(id, "r", "THUMBNAIL"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown stage");
    }

    @Test
    void rejectWithBlankStageFails() {
        String id = startWaitingJob();
        assertThatThrownBy(() -> service.reject(id, "r", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("needs a stage");
        assertThatThrownBy(() -> service.reject(id, "r", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectAwayFromTheGateFails() throws Exception {
        doThrow(new IllegalStateException("no clip")).when(video).run(any());
        String id = service.start("Shiva topic");   // pauses at PROMPTED
        assertThatThrownBy(() -> service.reject(id, "r", "SCRIPT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("approval gate");
    }

    // ---------- unknown ids & misc ----------

    @Test
    void unknownIds() {
        assertThat(service.get("nope")).isNull();
        assertThatThrownBy(() -> service.resume("nope"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown job id");
        assertThatThrownBy(() -> service.approve("nope"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.reject("nope", "r", "SCRIPT"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.post("nope"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.recordAbWinner("nope", "v"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.localize("nope"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.repurpose("nope"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recordAbWinnerStoresAndMirrorsToAnalytics() {
        String id = startWaitingJob();

        VideoJob job = service.recordAbWinner(id, "  Winning Title  ");

        assertThat(job.getAbWinner()).isEqualTo("Winning Title");
        verify(analytics).setAbWinnerForJob(id, "Winning Title");
    }

    @Test
    void recordAbWinnerNeedsAVariant() {
        String id = startWaitingJob();
        assertThatThrownBy(() -> service.recordAbWinner(id, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("variant is required");
    }

    @Test
    void localizeDelegatesAndPersists() {
        String id = startWaitingJob();
        VideoJob job = service.localize(id);
        verify(localization).localize(job);
        assertThat(job).isSameAs(service.get(id));
    }

    @Test
    void repurposeReturnsThePack() {
        String id = startWaitingJob();
        when(repurpose.repurpose(any())).thenReturn("the pack");
        assertThat(service.repurpose(id)).isEqualTo("the pack");
    }

    @Test
    void jobsByStatusFilters() throws Exception {
        String waiting = startWaitingJob();
        doThrow(new IllegalStateException("no clip")).when(video).run(any());
        service.start("Paused topic");

        assertThat(service.jobsByStatus(VideoJob.Status.WAITING_APPROVAL))
                .extracting(VideoJob::getId).containsExactly(waiting);
        assertThat(service.jobsByStatus(VideoJob.Status.PROMPTED)).hasSize(1);
        assertThat(service.allJobs()).hasSize(2);
    }

    // ---------- overloads, defensive branches, event payload edges ----------

    @Test
    void twoArgumentStartStoresPlannedAudio() {
        String id = service.start("Topic", "original song");
        assertThat(service.get(id).getPlannedAudio()).isEqualTo("original song");
    }

    @Test
    void loadCheckpointsSkipsJobsWithoutAnId() throws Exception {
        String id = startWaitingJob();
        Files.writeString(workDir.resolve("jobs").resolve("noid.json"),
                "{\"topic\":\"NoId\",\"status\":\"NEW\"}");

        PipelineService reloaded = newPipeline();
        reloaded.loadCheckpoints();

        assertThat(reloaded.allJobs()).hasSize(1);
        assertThat(reloaded.get(id)).isNotNull();
    }

    @Test
    void loadCheckpointsToleratesAMissingJobsDirectory() throws Exception {
        PipelineService fresh = newPipeline();
        // delete the jobs dir the constructor created, then reload
        try (var walk = Files.walk(workDir.resolve("jobs"))) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(f -> { try { Files.delete(f); } catch (Exception ignored) { } });
        }
        fresh.loadCheckpoints();   // must not throw
        assertThat(fresh.allJobs()).isEmpty();
    }

    @Test
    void persistIgnoresJobsWithoutAnId() {
        // defensive branch: reachable only reflectively — every public entry
        // point assigns an id before persisting
        org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                service, "persist", new VideoJob("no id"));
    }

    @Test
    void rejectWithNullReasonStillEmitsTheEvent() {
        String id = startWaitingJob();
        VideoJob job = service.reject(id, null, "METADATA");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        assertThat(job.getRejectionReason()).isNull();
        verify(events).jobEvent(eq("REJECTED"), eq(job), anyMap());
    }

    @Test
    void gateEventToleratesAMissingTitle() throws Exception {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.METADATA_READY);   // no title set
            return null;
        }).when(metadata).run(any());

        String id = service.start("Shiva topic");
        assertThat(service.get(id).getStatus()).isEqualTo(VideoJob.Status.WAITING_APPROVAL);
        verify(events, atLeastOnce()).jobEvent(eq("WAITING_APPROVAL"), any(), anyMap());
    }

    @Test
    void postWithoutAnyUrlsStillEmitsThePostedEvent() {
        doAnswer(inv -> {
            VideoJob j = inv.getArgument(0);
            j.setStatus(VideoJob.Status.POSTED);   // no URLs set
            return null;
        }).when(posting).run(any());
        String id = startWaitingJob();
        service.approve(id);

        VideoJob posted = service.post(id);

        assertThat(posted.getStatus()).isEqualTo(VideoJob.Status.POSTED);
        verify(events).jobEvent(eq("POSTED"), eq(posted), anyMap());
    }
}
