import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AgentsPage from "@/app/agents/page";
import { fetchAgents } from "@/lib/api";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchAgents: vi.fn() };
});

const mockFetch = vi.mocked(fetchAgents);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("Agents page", () => {
  it("shows the loading skeleton first", () => {
    mockFetch.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<AgentsPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders agent cards with names, health, roles and class names", async () => {
    mockFetch.mockResolvedValue([
      {
        name: "ScriptAgent",
        health: "UP",
        description: "Writes the Telugu script",
        className: "com.subba.videoagent.agent.ScriptAgent"
      },
      { agentName: "VideoAgent", healthy: false },
      { className: "com.subba.videoagent.agent.QcAgent", enabled: false, role: "Frame checks" }
    ]);
    renderWithQuery(<AgentsPage />);

    expect(await screen.findByText("ScriptAgent")).toBeInTheDocument();
    expect(screen.getByText("UP")).toBeInTheDocument();
    expect(screen.getByText("Writes the Telugu script")).toBeInTheDocument();
    expect(screen.getByText("com.subba.videoagent.agent.ScriptAgent")).toBeInTheDocument();
    expect(screen.getByText("VideoAgent")).toBeInTheDocument();
    expect(screen.getByText("UNHEALTHY")).toBeInTheDocument();
    expect(screen.getByText("QcAgent")).toBeInTheDocument();
    expect(screen.getByText("DISABLED")).toBeInTheDocument();
    expect(screen.getByText("Frame checks")).toBeInTheDocument();
  });

  it("falls back to defaults for a bare agent entry", async () => {
    mockFetch.mockResolvedValue([{}]);
    renderWithQuery(<AgentsPage />);
    expect(await screen.findByText("Unnamed agent")).toBeInTheDocument();
    expect(screen.getByText("UNKNOWN")).toBeInTheDocument();
    expect(screen.getByText("Pipeline agent")).toBeInTheDocument();
  });

  it("shows the empty state for an empty list", async () => {
    mockFetch.mockResolvedValue([]);
    renderWithQuery(<AgentsPage />);
    expect(await screen.findByText("No agents returned")).toBeInTheDocument();
  });

  it("shows an error state when the fetch fails", async () => {
    mockFetch.mockRejectedValue(new Error("agents unavailable"));
    renderWithQuery(<AgentsPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("agents unavailable")).toBeInTheDocument();
  });
});
