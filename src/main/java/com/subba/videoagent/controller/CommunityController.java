package com.subba.videoagent.controller;

import com.subba.videoagent.agent.CommunityAgent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * COMMUNITY API (Phase 3)
 *   POST /api/community/draft-reply { "comment": "..." } -> { "reply": "..." }
 * Draft only — nothing is ever posted to a platform from here.
 */
@RestController
@RequestMapping("/api/community")
public class CommunityController {

    private final CommunityAgent community;

    public CommunityController(CommunityAgent community) {
        this.community = community;
    }

    @PostMapping("/draft-reply")
    public Map<String, String> draftReply(@RequestBody Map<String, String> body) {
        return Map.of("reply", community.draftReply(body.get("comment")));
    }
}
