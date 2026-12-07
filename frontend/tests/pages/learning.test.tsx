import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import LearningPage from "@/app/learning/page";
import { fetchLearningRules } from "@/lib/api";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchLearningRules: vi.fn() };
});

const mockFetch = vi.mocked(fetchLearningRules);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("Learning page", () => {
  it("shows the loading skeleton first", () => {
    mockFetch.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<LearningPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders string rules and object rules with source badges", async () => {
    mockFetch.mockResolvedValue({
      rules: [
        "Keep prompts between 890 and 900 characters",
        {
          title: "No nose ring on male deities",
          description: "Men do not wear a mukku pudaka",
          source: "HUMAN",
          category: "Channel rules",
          evidence: "3 Dec Vishnu Short was deleted for this"
        },
        { rule: "Level the audio", text: "No silent scenes in kids videos", source: "LEARNED" }
      ]
    });
    renderWithQuery(<LearningPage />);

    expect(await screen.findByText("Keep prompts between 890 and 900 characters")).toBeInTheDocument();
    expect(screen.getByText("No nose ring on male deities")).toBeInTheDocument();
    expect(screen.getByText("Men do not wear a mukku pudaka")).toBeInTheDocument();
    expect(screen.getByText("HUMAN")).toBeInTheDocument();
    expect(screen.getByText("Channel rules")).toBeInTheDocument();
    expect(screen.getByText(/Evidence: 3 Dec Vishnu Short/)).toBeInTheDocument();
    expect(screen.getByText("No silent scenes in kids videos")).toBeInTheDocument();
    expect(screen.getByText("LEARNED")).toBeInTheDocument();
  });

  it("shows the empty state when there are no rules", async () => {
    mockFetch.mockResolvedValue({ rules: [] });
    renderWithQuery(<LearningPage />);
    expect(await screen.findByText("No learning rules yet")).toBeInTheDocument();
  });

  it("shows an error state when the fetch fails", async () => {
    mockFetch.mockRejectedValue(new Error("learning unavailable"));
    renderWithQuery(<LearningPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("learning unavailable")).toBeInTheDocument();
  });
});
