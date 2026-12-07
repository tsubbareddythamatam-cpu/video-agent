package com.subba.videoagent.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.subba.videoagent.service.AssetService;
import com.subba.videoagent.support.TestExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AssetControllerTest {

    @TempDir
    Path workDir;

    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        AssetService service = new AssetService(workDir.toString());
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mvc = MockMvcBuilders
                .standaloneSetup(new AssetController(service))
                .setControllerAdvice(new TestExceptionAdvice())
                .setMessageConverters(
                        new ByteArrayHttpMessageConverter(),
                        new MappingJackson2HttpMessageConverter(mapper))
                .build();
    }

    @Test
    void uploadStoresTheFileAndReturnsItsInfo() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "clip.mp4", "video/mp4", "fake-video".getBytes(StandardCharsets.UTF_8));

        mvc.perform(multipart("/api/assets").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("clip.mp4"))
                .andExpect(jsonPath("$.originalName").value("clip.mp4"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.sizeBytes").value(10))
                .andExpect(jsonPath("$.sha256").isString());
    }

    @Test
    void uploadingTheSameNameTwiceVersionsTheSecond() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "clip.mp4", "video/mp4", new byte[]{1});
        mvc.perform(multipart("/api/assets").file(file)).andExpect(status().isOk());

        mvc.perform(multipart("/api/assets").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("clip-v2.mp4"))
                .andExpect(jsonPath("$.version").value(2));
    }

    @Test
    void listReturnsUploadedAssets() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "a.txt", "text/plain", "hi".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/assets").file(file)).andExpect(status().isOk());

        mvc.perform(get("/api/assets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("a.txt"));
    }

    @Test
    void downloadReturnsTheStoredBytes() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "note.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/assets").file(file)).andExpect(status().isOk());

        mvc.perform(get("/api/assets/note.txt"))
                .andExpect(status().isOk())
                .andExpect(content().bytes("hello".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void downloadWithUnknownExtensionStillReturnsBytes() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "data.zzq", "application/octet-stream", new byte[]{7, 8});
        mvc.perform(multipart("/api/assets").file(file)).andExpect(status().isOk());

        mvc.perform(get("/api/assets/data.zzq"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[]{7, 8}));
    }

    @Test
    void downloadUnknownAssetIs400() throws Exception {
        mvc.perform(get("/api/assets/missing.bin"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(
                        org.hamcrest.Matchers.containsString("Unknown asset")));
    }
}
