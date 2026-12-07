package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationAgentTest {

    @TempDir
    Path workDir;

    private static VideoJob job() {
        VideoJob job = new VideoJob("Shiva topic");
        job.setId("job-1");
        job.setStatus(VideoJob.Status.WAITING_APPROVAL);
        job.setTitle("A Title");
        return job;
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(new NotificationAgent(workDir.toString(), "").name())
                .isEqualTo("NotificationAgent");
    }

    @Test
    void notifyAppendsARichLineToTheLog() throws Exception {
        NotificationAgent agent = new NotificationAgent(workDir.toString(), "");
        VideoJob job = job();
        job.setYoutubeUrl("https://youtube.com/shorts/abc");
        job.setInstagramUrl("https://www.instagram.com/reel/xyz/");

        agent.notify(job, "POSTED");

        String log = Files.readString(workDir.resolve("notifications.log"));
        assertThat(log)
                .contains("POSTED")
                .contains("job=job-1")
                .contains("topic=Shiva topic")
                .contains("status=WAITING_APPROVAL")
                .contains("title=A Title")
                .contains("youtube=https://youtube.com/shorts/abc")
                .contains("instagram=https://www.instagram.com/reel/xyz/");
    }

    @Test
    void notifyWithoutOptionalFieldsOmitsThem() throws Exception {
        NotificationAgent agent = new NotificationAgent(workDir.toString(), null);
        VideoJob job = new VideoJob("Bare");
        job.setId("job-2");
        job.setStatus(VideoJob.Status.NEW);

        agent.notify(job, "JOB_CREATED");

        String log = Files.readString(workDir.resolve("notifications.log"));
        assertThat(log).contains("JOB_CREATED").doesNotContain("title=").doesNotContain("youtube=");
    }

    @Test
    void multipleNotificationsAppend() throws Exception {
        NotificationAgent agent = new NotificationAgent(workDir.toString(), "");
        agent.notify(job(), "ONE");
        agent.notify(job(), "TWO");
        assertThat(Files.readAllLines(workDir.resolve("notifications.log"))).hasSize(2);
    }

    @Test
    void unreachableWebhookNeverBreaksNotify() throws Exception {
        NotificationAgent agent = new NotificationAgent(
                workDir.toString(), "http://127.0.0.1:1/hook");

        agent.notify(job(), "WAITING_APPROVAL");   // must not throw

        assertThat(workDir.resolve("notifications.log")).exists();
    }

    @Test
    void unwritableLogIsSwallowed() throws Exception {
        Files.createDirectory(workDir.resolve("notifications.log")); // blocks file writes
        NotificationAgent agent = new NotificationAgent(workDir.toString(), "");

        agent.notify(job(), "POSTED");   // must not throw
    }

    @Test
    void runNotifiesWithTheStatusEvent() throws Exception {
        NotificationAgent agent = new NotificationAgent(workDir.toString(), "");
        VideoJob job = job();

        agent.run(job);

        assertThat(Files.readString(workDir.resolve("notifications.log")))
                .contains("STATUS_WAITING_APPROVAL");
    }
}
