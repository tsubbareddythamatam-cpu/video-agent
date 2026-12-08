package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PostProductionAgentsTest {

    @Test
    void analysisAndPlanningAgentsProduceOutputs() throws Exception {
        ProviderManagerService providers = mock(ProviderManagerService.class);
        when(providers.chat(anyString(), anyString())).thenReturn("provider result");
        VideoJob job = job();

        new ReferenceVideoAnalysisAgent(providers).run(job);
        new ReferenceImageAnalysisAgent(providers).run(job);
        new VFXAnalysisAgent(providers).run(job);
        new StyleProfileAgent(providers).run(job);
        new DialogExtractionAgent().run(job);
        new StoryboardGenerationAgent().run(job);
        new PromptGenerationAgent().run(job);

        assertTrue(job.getAgentOutputs().containsKey("ReferenceVideoAnalysisAgent"));
        assertTrue(job.getAgentOutputs().containsKey("ReferenceImageAnalysisAgent"));
        assertTrue(job.getAgentOutputs().containsKey("DialogExtractionAgent"));
        assertTrue(job.getAgentOutputs().containsKey("StoryboardGenerationAgent"));
        assertTrue(job.getAgentOutputs().containsKey("PromptGenerationAgent"));
    }

    @Test
    void noProviderFallbacksRemainUsable() throws Exception {
        VideoJob job = job();
        job.setVideoFile(Path.of("source.mp4"));
        new ReferenceVideoAnalysisAgent().run(job);
        new ReferenceImageAnalysisAgent().run(job);
        new VFXAnalysisAgent().run(job);
        new StyleProfileAgent().run(job);
        new EnhancedVideoGenerationAgent().run(job);
        new VoiceGenerationAgent().run(job);
        new MusicGenerationAgent().run(job);
        new SubtitleGenerationAgent().run(job);
        new VFXEnhancementAgent().run(job);
        new FinalVideoComposerAgent().run(job);
        new VideoValidationAgent().run(job);

        assertFalse(job.getAgentOutputs().isEmpty());
    }

    @Test
    void ffmpegMediaStageCreatesAssetsAndPassesValidation() throws Exception {
        Process ffmpeg = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
        Assumptions.assumeTrue(ffmpeg.waitFor() == 0, "ffmpeg is required for media-stage testing");
        Path dir = Files.createTempDirectory("post-production-test");
        VideoJob job = job();
        job.setId("test-job");

        Path source = dir.resolve("source.mp4");
        Process create = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "color=c=black:s=1080x1920:d=10",
                "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo",
                "-t", "10", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                "-c:a", "aac", source.toString()).start();
        Assumptions.assumeTrue(create.waitFor() == 0, "could not create test video");
        job.setVideoFile(source);

        new VoiceGenerationAgent(dir.toString()).run(job);
        new MusicGenerationAgent(dir.toString()).run(job);
        new SubtitleGenerationAgent(dir.toString()).run(job);
        new VFXEnhancementAgent(dir.toString()).run(job);
        new FinalVideoComposerAgent(dir.toString()).run(job);
        new VideoValidationAgent(dir.toString()).run(job);

        assertTrue(Files.exists(job.getVideoFile()));
        assertTrue(job.getAgentOutputs().get("VideoValidationAgent").startsWith("PASS"));
    }

    @Test
    void validationAndSupportDefensivePathsAreTested() throws Exception {
        VideoJob job = job();
        assertThrows(IllegalStateException.class,
                () -> new EnhancedVideoGenerationAgent().run(job));

        Path dir = Files.createTempDirectory("validation-test");
        assertThrows(IOException.class,
                () -> new VideoValidationAgent(dir.toString()).run(job));

        assertThrows(IOException.class,
                () -> PostProductionSupport.run(List.of("definitely-not-a-real-command")));
        PostProductionSupport.requireFfmpeg();
        assertThrows(IOException.class,
                () -> PostProductionSupport.copyIfMissing(Path.of("missing.mp4"),
                        Path.of("destination.mp4")));
        Path existing = Files.createTempFile("existing", ".mp4");
        PostProductionSupport.copyIfMissing(existing, Files.createTempFile("copy", ".mp4"));
        Path base = PostProductionSupport.baseDir(job(), dir.toString());
        assertTrue(Files.exists(base));
    }

    @Test
    void durationRangeIsEnforcedAndLongDurationIsStored() {
        VideoJob job = job();
        job.setDurationSeconds(1800);
        assertEquals(1800, job.getDurationSeconds());
        assertThrows(IllegalArgumentException.class, () -> job.setDurationSeconds(9));
        assertThrows(IllegalArgumentException.class, () -> job.setDurationSeconds(7201));
    }

    @Test
    void validationAndComposerBranchesAreCovered() throws Exception {
        Process ffmpeg = new ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start();
        Assumptions.assumeTrue(ffmpeg.waitFor() == 0, "ffmpeg is required");
        Path dir = Files.createTempDirectory("branch-test");
        VideoJob job = job();
        job.setId("branch-job");

        Path source = dir.resolve("source.mp4");
        Process create = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "color=c=blue:s=1080x1920:d=2",
                "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo",
                "-t", "2", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                "-c:a", "aac", source.toString()).start();
        Assumptions.assumeTrue(create.waitFor() == 0);
        job.setVideoFile(source);

        Path voice = dir.resolve("voice.wav");
        Path music = dir.resolve("music.wav");
        Process voiceCreate = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "anullsrc=r=44100:cl=stereo",
                "-t", "2", "-c:a", "pcm_s16le", voice.toString()).start();
        Assumptions.assumeTrue(voiceCreate.waitFor() == 0);
        Process musicCreate = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "sine=frequency=220:duration=2",
                "-c:a", "pcm_s16le", music.toString()).start();
        Assumptions.assumeTrue(musicCreate.waitFor() == 0);
        job.getAgentOutputs().put("VoiceGenerationAgent", voice.toString());
        new FinalVideoComposerAgent(dir.toString()).run(job);

        job.setVideoFile(source);
        job.getAgentOutputs().put("MusicGenerationAgent", music.toString());
        new FinalVideoComposerAgent(dir.toString()).run(job);

        job.setVideoFile(source);
        job.getAgentOutputs().put("VoiceGenerationAgent", voice.toString());
        job.getAgentOutputs().put("MusicGenerationAgent", music.toString());
        new FinalVideoComposerAgent(dir.toString()).run(job);
        new VideoValidationAgent(dir.toString()).run(job);

        job.setVideoFile(source);
        job.getAgentOutputs().remove("VoiceGenerationAgent");
        job.getAgentOutputs().remove("MusicGenerationAgent");
        job.getAgentOutputs().remove("SubtitleGenerationAgent");
        new FinalVideoComposerAgent(dir.toString()).run(job);

        Path wrong = dir.resolve("wrong.mp4");
        Process wrongCreate = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "color=c=blue:s=100x100:d=1",
                "-c:v", "libx264", "-pix_fmt", "yuv420p", wrong.toString()).start();
        Assumptions.assumeTrue(wrongCreate.waitFor() == 0);
        job.setVideoFile(wrong);
        assertThrows(IOException.class,
                () -> new VideoValidationAgent(dir.toString()).run(job));

        VideoJob noDialog = new VideoJob("blank");
        noDialog.setId("blank");
        noDialog.setVideoPrompt(null);
        new DialogExtractionAgent().run(noDialog);
        new PromptGenerationAgent().run(noDialog);
        new SubtitleGenerationAgent(dir.toString()).run(noDialog);
        assertTrue(noDialog.getAgentOutputs().containsKey("PromptGenerationAgent"));
    }

    private VideoJob job() {
        VideoJob job = new VideoJob("Shiva topic");
        job.setId("job-1");
        job.setScript("[0-3s] Shiva reveals");
        job.setVideoPrompt("test prompt");
        job.setVideoFile(null);
        return job;
    }
}
