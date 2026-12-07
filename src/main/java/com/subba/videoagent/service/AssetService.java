package com.subba.videoagent.service;

import com.subba.videoagent.model.AssetInfo;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * ASSET STORE (Phase 2) — the factory's filing cabinet.
 * Files live in work/assets/ under versioned names (name.mp4, name-v2.mp4,
 * name-v3.mp4 ...): saving the same original name again NEVER overwrites,
 * it creates the next version. Every save records a SHA-256 checksum and
 * metadata in work/assets/asset-index.json, reloaded at startup.
 */
@Service
public class AssetService {

    private final Path assetsDir;
    private final Path indexFile;
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
    private final List<AssetInfo> index = new ArrayList<>();

    public AssetService(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.assetsDir = Path.of(workDir).resolve("assets");
        Files.createDirectories(assetsDir);
        this.indexFile = assetsDir.resolve("asset-index.json");
        loadIndex();
    }

    /** Saves bytes under a versioned name; returns the index entry. */
    public synchronized AssetInfo save(String originalName, byte[] content) {
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("File name is required");
        }
        String clean = Path.of(originalName).getFileName().toString(); // strip any directories
        int version = 1;
        String stored = clean;
        while (Files.exists(assetsDir.resolve(stored))) {
            version++;
            stored = withVersion(clean, version);
        }
        try {
            Files.write(assetsDir.resolve(stored), content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save asset " + stored, e);
        }
        AssetInfo info = new AssetInfo(stored, clean, sha256(content), content.length, version, Instant.now());
        index.add(info);
        saveIndex();
        return info;
    }

    /** All index entries, in save order. */
    public synchronized List<AssetInfo> list() {
        return List.copyOf(index);
    }

    /** Reads a stored asset by its stored (versioned) name. */
    public byte[] read(String storedName) {
        Path file = resolveStored(storedName);
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read asset " + storedName, e);
        }
    }

    /** Index entry for a stored name, or null. */
    public synchronized AssetInfo info(String storedName) {
        return index.stream().filter(a -> a.name().equals(storedName)).findFirst().orElse(null);
    }

    private Path resolveStored(String storedName) {
        String clean = Path.of(storedName).getFileName().toString();
        Path file = assetsDir.resolve(clean);
        if (!Files.exists(file)) throw new IllegalArgumentException("Unknown asset: " + storedName);
        return file;
    }

    private String withVersion(String name, int version) {
        int dot = name.lastIndexOf('.');
        if (dot <= 0) return name + "-v" + version;
        return name.substring(0, dot) + "-v" + version + name.substring(dot);
    }

    private String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private void loadIndex() {
        if (!Files.exists(indexFile)) return;
        try {
            index.addAll(json.readValue(indexFile.toFile(), new TypeReference<List<AssetInfo>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read asset index " + indexFile, e);
        }
    }

    private void saveIndex() {
        try {
            json.writerWithDefaultPrettyPrinter().writeValue(indexFile.toFile(), index);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write asset index " + indexFile, e);
        }
    }
}
