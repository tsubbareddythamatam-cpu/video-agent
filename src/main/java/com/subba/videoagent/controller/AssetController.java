package com.subba.videoagent.controller;

import com.subba.videoagent.model.AssetInfo;
import com.subba.videoagent.service.AssetService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * ASSET API
 *   POST /api/assets            (multipart "file") -> saved AssetInfo (versioned, SHA-256)
 *   GET  /api/assets            -> the whole index
 *   GET  /api/assets/{name}     -> the file bytes (stored/versioned name)
 */
@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assets;

    public AssetController(AssetService assets) {
        this.assets = assets;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssetInfo upload(@RequestParam("file") MultipartFile file) throws IOException {
        return assets.save(file.getOriginalFilename(), file.getBytes());
    }

    @GetMapping
    public List<AssetInfo> list() {
        return assets.list();
    }

    @GetMapping("/{name}")
    public ResponseEntity<byte[]> download(@PathVariable String name) throws IOException {
        byte[] bytes = assets.read(name);
        String type = Files.probeContentType(Path.of(name));
        return ResponseEntity.ok()
                .contentType(type != null ? MediaType.parseMediaType(type) : MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }
}
