package com.subba.videoagent.controller;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.service.PipelineService;
import com.subba.videoagent.service.ResearchService;
import com.subba.videoagent.service.ResearchService.ResearchResult;
import com.subba.videoagent.support.TestExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PipelineControllerTest {

    private final PipelineService pipeline = mock(PipelineService.class);
    private final ResearchService research = mock(ResearchService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new PipelineController(pipeline, research))
                .setControllerAdvice(new TestExceptionAdvice())
                .build();
    }

    private static VideoJob job(String id, VideoJob.Status status) {
        VideoJob job = new VideoJob("Shiva topic");
        job.setId(id);
        job.setStatus(status);
        return job;
    }

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Test
    void researchRunsTheChain() throws Exception {
        when(research.research("devotional")).thenReturn(new ResearchResult(
                "devotional", "trends", "selection", "Chosen Topic",
                "raw", "checked brief", "PASS", true));

        mvc.perform(post("/api/pipeline/research").contentType(JSON)
                        .content("{\"niche\":\"devotional\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedTopic").value("Chosen Topic"))
                .andExpect(jsonPath("$.brief").value("checked brief"))
                .andExpect(jsonPath("$.compliancePassed").value(true));
    }

    @Test
    void researchWithBlankNicheIs400() throws Exception {
        when(research.research(any())).thenThrow(
                new IllegalArgumentException("Research needs a niche/topic area."));

        mvc.perform(post("/api/pipeline/research").contentType(JSON)
                        .content("{\"niche\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(
                        org.hamcrest.Matchers.containsString("needs a niche")));
    }

    @Test
    void runStartsAJobAndReturnsItsId() throws Exception {
        when(pipeline.start("Topic", "song", "brief")).thenReturn("job-42");

        mvc.perform(post("/api/pipeline/run").contentType(JSON)
                        .content("{\"topic\":\"Topic\",\"audio\":\"song\",\"brief\":\"brief\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value("job-42"));
    }

    @Test
    void runWithOnlyATopicPassesNullsForTheOptionals() throws Exception {
        when(pipeline.start("Topic", null, null)).thenReturn("job-1");

        mvc.perform(post("/api/pipeline/run").contentType(JSON)
                        .content("{\"topic\":\"Topic\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value("job-1"));
    }

    @Test
    void runAcceptsAChosenDuration() throws Exception {
        when(pipeline.startWithReferences(
                "Long topic", null, null, 1800, null, null, null, null, null, null))
                .thenReturn("job-long");

        mvc.perform(post("/api/pipeline/run").contentType(JSON)
                        .content("{\"topic\":\"Long topic\",\"durationSeconds\":\"1800\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").value("job-long"));
    }

    @Test
    void getReturnsTheJob() throws Exception {
        when(pipeline.get("job-1")).thenReturn(job("job-1", VideoJob.Status.WAITING_APPROVAL));

        mvc.perform(get("/api/pipeline/job-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("job-1"))
                .andExpect(jsonPath("$.topic").value("Shiva topic"))
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"));
    }

    @Test
    void getUnknownJobReturnsAnEmpty200() throws Exception {
        // current contract: PipelineService.get() returns null for unknown ids
        when(pipeline.get("nope")).thenReturn(null);

        mvc.perform(get("/api/pipeline/nope"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));
    }

    @Test
    void resumeContinuesAPausedJob() throws Exception {
        when(pipeline.resume("job-1")).thenReturn(job("job-1", VideoJob.Status.WAITING_APPROVAL));

        mvc.perform(post("/api/pipeline/job-1/resume"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"));
    }

    @Test
    void resumeUnknownJobIs400() throws Exception {
        when(pipeline.resume("nope")).thenThrow(new IllegalArgumentException("Unknown job id: nope"));

        mvc.perform(post("/api/pipeline/nope/resume"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approveMovesTheJobToApproved() throws Exception {
        when(pipeline.approve("job-1")).thenReturn(job("job-1", VideoJob.Status.APPROVED));

        mvc.perform(post("/api/pipeline/job-1/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void approveInTheWrongStateIs409() throws Exception {
        when(pipeline.approve("job-1")).thenThrow(new IllegalStateException(
                "Job is not waiting for approval. Status: POSTED"));

        mvc.perform(post("/api/pipeline/job-1/approve"))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectForwardsReasonAndStage() throws Exception {
        when(pipeline.reject("job-1", "bad title", "METADATA"))
                .thenReturn(job("job-1", VideoJob.Status.WAITING_APPROVAL));

        mvc.perform(post("/api/pipeline/job-1/reject").contentType(JSON)
                        .content("{\"reason\":\"bad title\",\"stage\":\"METADATA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"));
        verify(pipeline).reject("job-1", "bad title", "METADATA");
    }

    @Test
    void rejectWithUnknownStageIs400() throws Exception {
        when(pipeline.reject(anyString(), anyString(), anyString()))
                .thenThrow(new IllegalArgumentException("Unknown stage 'X'."));

        mvc.perform(post("/api/pipeline/job-1/reject").contentType(JSON)
                        .content("{\"reason\":\"r\",\"stage\":\"X\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postPublishesAnApprovedJob() throws Exception {
        VideoJob posted = job("job-1", VideoJob.Status.POSTED);
        posted.setYoutubeUrl("https://youtube.com/shorts/abc");
        when(pipeline.post("job-1")).thenReturn(posted);

        mvc.perform(post("/api/pipeline/job-1/post"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"))
                .andExpect(jsonPath("$.youtubeUrl").value("https://youtube.com/shorts/abc"));
    }

    @Test
    void postBeforeApprovalIs409() throws Exception {
        when(pipeline.post("job-1")).thenThrow(new IllegalStateException(
                "Refusing to post: job is not APPROVED."));

        mvc.perform(post("/api/pipeline/job-1/post"))
                .andExpect(status().isConflict());
    }

    @Test
    void abWinnerIsRecorded() throws Exception {
        VideoJob job = job("job-1", VideoJob.Status.WAITING_APPROVAL);
        job.setAbWinner("Title B");
        when(pipeline.recordAbWinner("job-1", "Title B")).thenReturn(job);

        mvc.perform(post("/api/pipeline/job-1/ab-winner").contentType(JSON)
                        .content("{\"variant\":\"Title B\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.abWinner").value("Title B"));
    }

    @Test
    void abWinnerWithoutVariantIs400() throws Exception {
        when(pipeline.recordAbWinner(anyString(), isNull()))
                .thenThrow(new IllegalArgumentException("variant is required"));

        mvc.perform(post("/api/pipeline/job-1/ab-winner").contentType(JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void localizeReturnsVariantsOnTheJob() throws Exception {
        VideoJob job = job("job-1", VideoJob.Status.WAITING_APPROVAL);
        job.getLocalizedTitles().put("Hindi", "शीर्षक");
        when(pipeline.localize("job-1")).thenReturn(job);

        mvc.perform(post("/api/pipeline/job-1/localize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.localizedTitles.Hindi").value("शीर्षक"));
    }

    @Test
    void localizeWithoutMetadataIs409() throws Exception {
        when(pipeline.localize("job-1")).thenThrow(new IllegalStateException("no metadata yet"));

        mvc.perform(post("/api/pipeline/job-1/localize"))
                .andExpect(status().isConflict());
    }

    @Test
    void repurposeReturnsThePackContent() throws Exception {
        when(pipeline.repurpose("job-1")).thenReturn("COMMUNITY POST: ...");

        mvc.perform(post("/api/pipeline/job-1/repurpose"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("COMMUNITY POST: ..."));
    }
}
