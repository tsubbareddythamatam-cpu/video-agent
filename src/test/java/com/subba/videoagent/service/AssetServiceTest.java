package com.subba.videoagent.service;

import com.subba.videoagent.model.AssetInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AssetServiceTest {

    @TempDir
    Path workDir;

    private AssetService service() throws Exception {
        return new AssetService(workDir.toString());
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    @Test
    void saveStoresBytesChecksumAndMetadata() throws Exception {
        AssetService service = service();
        byte[] content = "hello video".getBytes(StandardCharsets.UTF_8);

        AssetInfo info = service.save("clip.mp4", content);

        assertThat(info.name()).isEqualTo("clip.mp4");
        assertThat(info.originalName()).isEqualTo("clip.mp4");
        assertThat(info.version()).isEqualTo(1);
        assertThat(info.sizeBytes()).isEqualTo(content.length);
        assertThat(info.sha256()).isEqualTo(sha256(content));
        assertThat(info.savedAt()).isNotNull();
        assertThat(workDir.resolve("assets").resolve("clip.mp4")).exists();
        assertThat(service.list()).containsExactly(info);
        assertThat(service.info("clip.mp4")).isEqualTo(info);
    }

    @Test
    void savingTheSameNameAgainCreatesTheNextVersion() throws Exception {
        AssetService service = service();

        AssetInfo v1 = service.save("clip.mp4", new byte[]{1});
        AssetInfo v2 = service.save("clip.mp4", new byte[]{2});
        AssetInfo v3 = service.save("clip.mp4", new byte[]{3});

        assertThat(v1.name()).isEqualTo("clip.mp4");
        assertThat(v2.name()).isEqualTo("clip-v2.mp4");
        assertThat(v2.version()).isEqualTo(2);
        assertThat(v3.name()).isEqualTo("clip-v3.mp4");
        assertThat(service.read("clip.mp4")).containsExactly((byte) 1);
        assertThat(service.read("clip-v2.mp4")).containsExactly((byte) 2);
        assertThat(service.list()).hasSize(3);
    }

    @Test
    void versioningWorksWithoutAnExtension() throws Exception {
        AssetService service = service();
        service.save("README", new byte[]{1});
        AssetInfo v2 = service.save("README", new byte[]{2});
        assertThat(v2.name()).isEqualTo("README-v2");
    }

    @Test
    void versioningWorksForDotFiles() throws Exception {
        AssetService service = service();
        service.save(".hidden", new byte[]{1});
        AssetInfo v2 = service.save(".hidden", new byte[]{2});
        assertThat(v2.name()).isEqualTo(".hidden-v2");
    }

    @Test
    void blankNamesAreRejected() throws Exception {
        AssetService service = service();
        assertThatThrownBy(() -> service.save("  ", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("File name is required");
        assertThatThrownBy(() -> service.save(null, new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void directoryPartsAreStrippedFromNames() throws Exception {
        AssetService service = service();
        AssetInfo info = service.save("../../etc/evil.txt", new byte[]{9});
        assertThat(info.name()).isEqualTo("evil.txt");
        assertThat(workDir.resolve("assets").resolve("evil.txt")).exists();
    }

    @Test
    void readUnknownAssetFails() throws Exception {
        AssetService service = service();
        assertThatThrownBy(() -> service.read("missing.mp4"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown asset");
        assertThat(service.info("missing.mp4")).isNull();
    }

    @Test
    void indexSurvivesReload() throws Exception {
        service().save("a.txt", "data".getBytes(StandardCharsets.UTF_8));

        AssetService reloaded = service();
        assertThat(reloaded.list()).hasSize(1);
        assertThat(reloaded.list().get(0).name()).isEqualTo("a.txt");
        assertThat(reloaded.read("a.txt"))
                .isEqualTo("data".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void corruptIndexFailsConstruction() throws Exception {
        Path assets = Files.createDirectories(workDir.resolve("assets"));
        Files.writeString(assets.resolve("asset-index.json"), "not json");
        assertThatThrownBy(() -> new AssetService(workDir.toString()))
                .isInstanceOf(UncheckedIOException.class);
    }
}
