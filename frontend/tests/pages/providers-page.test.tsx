import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ProvidersPage from "@/app/providers/page";
import { fetchOverview } from "@/lib/api";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchOverview: vi.fn() };
});

const mockFetch = vi.mocked(fetchOverview);

beforeEach(() => {
  vi.clearAllMocks();
  localStorage.clear();
  useSettingsStore.setState({ apiBaseUrl: DEFAULT_API_URL, dailyBudgetInr: 0 });
});

describe("Providers & Costs page", () => {
  it("shows the loading skeleton first", () => {
    mockFetch.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<ProvidersPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders cost summaries, provider cards and per-job costs", async () => {
    mockFetch.mockResolvedValue({
      todayCostInr: 25,
      todayFlowCredits: 30,
      dailyBudgetInr: 100,
      providers: [
        { name: "gemini", health: "AVAILABLE", model: "gemini-2.5-flash", calls: 7, costInr: 0 }
      ],
      recentJobs: [
        { id: "job-1", title: "Clip One", status: "POSTED", estimatedCostInr: 25, flowCreditsUsed: 10 }
      ]
    });
    renderWithQuery(<ProvidersPage />);

    expect(await screen.findByText("Providers & Costs")).toBeInTheDocument();
    expect(screen.getAllByText("₹25").length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText("30")).toBeInTheDocument();
    expect(screen.getByText("₹100")).toBeInTheDocument();
    expect(screen.getByText("Returned by the backend overview")).toBeInTheDocument();
    expect(screen.getByText("gemini")).toBeInTheDocument();
    expect(screen.getByText("gemini-2.5-flash")).toBeInTheDocument();
    expect(screen.getByText("AVAILABLE")).toBeInTheDocument();
    expect(screen.getByText("Clip One")).toBeInTheDocument();
    expect(screen.getByText("10 Flow credits across the returned jobs")).toBeInTheDocument();
  });

  it("falls back to the settings budget display and Free-only when unset", async () => {
    mockFetch.mockResolvedValue({ recentJobs: [] });
    renderWithQuery(<ProvidersPage />);
    expect(await screen.findByText("Free-only")).toBeInTheDocument();
    expect(
      screen.getByText(/Client display value from Settings/)
    ).toBeInTheDocument();
    expect(screen.getByText("No job costs yet")).toBeInTheDocument();
  });

  it("uses the settings budget when the server reports none", async () => {
    useSettingsStore.setState({ dailyBudgetInr: 500 });
    mockFetch.mockResolvedValue({ providers: [], jobs: [] });
    renderWithQuery(<ProvidersPage />);
    expect(await screen.findByText("₹500")).toBeInTheDocument();
  });

  it("shows an error state when the fetch fails", async () => {
    mockFetch.mockRejectedValue(new Error("costs unavailable"));
    renderWithQuery(<ProvidersPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("costs unavailable")).toBeInTheDocument();
  });
});
