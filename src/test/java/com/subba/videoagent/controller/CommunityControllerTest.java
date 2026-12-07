package com.subba.videoagent.controller;

import com.subba.videoagent.agent.CommunityAgent;
import com.subba.videoagent.support.TestExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CommunityControllerTest {

    private final CommunityAgent community = mock(CommunityAgent.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new CommunityController(community))
                .setControllerAdvice(new TestExceptionAdvice())
                .build();
    }

    @Test
    void draftReplyReturnsTheDraft() throws Exception {
        when(community.draftReply("Super video!")).thenReturn("Dhanyavadalu 🙏");

        mvc.perform(post("/api/community/draft-reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"Super video!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("Dhanyavadalu 🙏"));
    }

    @Test
    void blankCommentIs400() throws Exception {
        when(community.draftReply(any()))
                .thenThrow(new IllegalArgumentException("Comment text is required."));

        mvc.perform(post("/api/community/draft-reply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
