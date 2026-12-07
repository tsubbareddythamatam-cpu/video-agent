package com.subba.videoagent.service;

import com.subba.videoagent.agent.Agent;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * AGENT FRAMEWORK — registry of every agent in the factory.
 * Spring injects all Agent beans; the registry exposes them (sorted by
 * name) with a health reading for the dashboard and for debugging.
 */
@Service
public class AgentRegistry {

    /** One row of the registry listing. */
    public record AgentInfo(String name, String type, String health) {}

    private final List<Agent> agents;

    public AgentRegistry(List<Agent> agents) {
        this.agents = agents.stream()
                .sorted(Comparator.comparing(Agent::name))
                .toList();
    }

    /** Every registered agent with its implementation class and health. */
    public List<AgentInfo> list() {
        return agents.stream()
                .map(a -> new AgentInfo(a.name(), a.getClass().getSimpleName(), safeHealth(a)))
                .toList();
    }

    /** Health of one agent by name, or "UNKNOWN" if not registered. */
    public String health(String name) {
        return agents.stream()
                .filter(a -> a.name().equals(name))
                .findFirst()
                .map(this::safeHealth)
                .orElse("UNKNOWN");
    }

    public int count() { return agents.size(); }

    private String safeHealth(Agent agent) {
        try {
            return agent.health();
        } catch (RuntimeException e) {
            return "DOWN: " + e.getMessage();
        }
    }
}
