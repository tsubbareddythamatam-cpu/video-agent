package com.subba.videoagent.model;

import java.time.Instant;

/**
 * One file in the local asset store (work/assets), as listed in
 * work/assets/asset-index.json. name is the stored (versioned) file name;
 * sha256 is the content checksum recorded at save time.
 */
public record AssetInfo(
        String name,
        String originalName,
        String sha256,
        long sizeBytes,
        int version,
        Instant savedAt) {}
