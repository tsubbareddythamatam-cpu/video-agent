package com.subba.videoagent.controller;

import com.subba.videoagent.agent.LearningAgent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * LEARNING API (Phase 3)
 *   GET /api/learning/rules -> fresh analysis of cost log + job checkpoints +
 *   analytics: HUMAN rules (never overwritten) + learned rules + metrics.
 *   The same report is written to work/learned-rules.md.
 */
@RestController
@RequestMapping("/api/learning")
public class LearningController {

    private final LearningAgent learning;

    public LearningController(LearningAgent learning) {
        this.learning = learning;
    }

    @GetMapping("/rules")
    public LearningAgent.LearningReport rules() throws IOException {
        return learning.analyse();
    }
}
