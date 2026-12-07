import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import OverviewPage from "@/app/page";
import { fetchOverview } from "@/lib/api";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchOverview: vi.fn() };
});

const mockFetchOverview = vi.mocked(fetchOverview);

beforeEach(() => {
  vi.clearAllMocks();
});

describe("Overview page", () => {
  it("shows the loading skeleton first", () => {
    mockFetchOverview.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<OverviewPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders KPIs, recent jobs and status counts", async () => {
    mockFetchOverview.mockResolvedValue({
      totalJobs: 3,
      jobsByStatus: { WAITING_APPROVAL: 2, POSTED: 1 },
      todayCostInr: 0,
      todayFlowCredits: 20,
      recentJobs: [
        {
          id: "job-1",
          title: "Shiva Opens His Eyes",
          topic: "Shiva",
          status: "WAITING_APPROVAL",
          flowCreditsUsed: 10
        }
      ]
    });
    renderWithQuery(<OverviewPage />);

    expect(await screen.findByText("Executive Overview")).toBeInTheDocument();
    expect(screen.getByText("Total jobs")).toBeInTheDocument();
    expect(screen.getByText("3")).toBeInTheDocument();
    expect(screen.getByText("Waiting approval")).toBeInTheDocument();
    expect(screen.getAllByText("2").length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText("₹0")).toBeInTheDocument();
    expect(screen.getByText("20")).toBeInTheDocument();
    expect(screen.getByText("Shiva Opens His Eyes")).toBeInTheDocument();
    expect(screen.getAllByText("Waiting Approval").length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText("Posted")).toBeInTheDocument();
  });

  it("derives totals from status counts when totalJobs is absent", async () => {
    mockFetchOverview.mockResolvedValue({
      statusCounts: { POSTED: 4 },
      jobs: []
    });
    renderWithQuery(<OverviewPage />);
    expect(await screen.findByText("4")).toBeInTheDocument();
  });

  it("shows empty states when there are no jobs or counts", async () => {
    mockFetchOverview.mockResolvedValue({ totalJobs: 0, jobsByStatus: {}, recentJobs: [] });
    renderWithQuery(<OverviewPage />);
    expect(await screen.findByText("No jobs yet")).toBeInTheDocument();
    expect(screen.getByText("No status totals")).toBeInTheDocument();
  });

  it("shows an error state with a retry button when the fetch fails", async () => {
    mockFetchOverview.mockRejectedValue(new Error("backend exploded"));
    renderWithQuery(<OverviewPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("backend exploded")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Try again/ })).toBeInTheDocument();
  });
});
