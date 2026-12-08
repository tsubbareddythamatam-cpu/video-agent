package com.subba.videoagent.provider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class FreeQuotaServiceTest {

    @TempDir
    Path workDir;

    @Test
    void consumeStopsAtConfiguredLimitAndLocalProvidersAreUnlimited() {
        FreeQuotaService quota = new FreeQuotaService(
                2, 2, 2, 2, 2, 2, 100, -1, workDir.toString());

        assertThat(quota.tryConsume("muse", 1)).isTrue();
        assertThat(quota.tryConsume("muse", 1)).isTrue();
        assertThat(quota.remaining("muse")).isZero();
        assertThat(quota.tryConsume("muse", 1)).isFalse();
        assertThat(quota.tryConsume("ollama", 100)).isTrue();
        assertThat(quota.remaining("ollama")).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void externalPropertiesFileChangesQuotaWithoutJavaChanges() throws Exception {
        FreeQuotaService quota = new FreeQuotaService(
                50, 30, 50, 50, 50, 100, 1000, -1, workDir.toString());
        Files.writeString(workDir.resolve("free-quota.properties"),
                "muse=1\ngemini=7\n");

        assertThat(quota.remaining("muse")).isEqualTo(1);
        assertThat(quota.tryConsume("muse", 1)).isTrue();
        assertThat(quota.remaining("muse")).isZero();
        assertThat(quota.remaining("gemini")).isEqualTo(7);
    }

    @Test
    void usageSurvivesServiceRestartAndHasRolling24HourReset() {
        FreeQuotaService first = new FreeQuotaService(
                2, 2, 2, 2, 2, 2, 100, -1, workDir.toString());
        LocalDateTime beforeUse = LocalDateTime.now();

        assertThat(first.tryConsume("muse", 2)).isTrue();
        LocalDateTime retryAt = first.nextReset(java.util.List.of("muse"));

        FreeQuotaService restarted = new FreeQuotaService(
                2, 2, 2, 2, 2, 2, 100, -1, workDir.toString());
        assertThat(restarted.remaining("muse")).isZero();
        assertThat(retryAt).isAfter(beforeUse.plusHours(23))
                .isBefore(beforeUse.plusHours(25));
    }

    @Test
    void zeroConfiguredQuotaStillGetsAnAutomaticRetryTime() {
        FreeQuotaService quota = new FreeQuotaService(
                0, 0, 0, 0, 0, 0, 0, -1, workDir.toString());
        LocalDateTime before = LocalDateTime.now();

        assertThat(quota.nextReset(java.util.List.of("gemini")))
                .isAfter(before.plusHours(23))
                .isBefore(before.plusHours(25));
    }
}
