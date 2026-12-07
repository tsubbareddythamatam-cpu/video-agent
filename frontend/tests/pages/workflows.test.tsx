import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useSearchParams } from "next/navigation";
import { beforeEach, describe, expect, it, vi } from "vitest";
import WorkflowsPage from "@/app/workflows/page";
import { createJob, fetchJob, fetchOverview, postJob, resumeJob } from "@/lib/api";
import type { VideoJob } from "@/lib/types";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return {
    ...actual,
    fetchOverview: vi.fn(),
    fetchJob: vi.fn(),
    createJob: vi.fn(),
    resumeJob: vi.fn(),
    postJob: vi.fn()
  };
});

const mockOverview = vi.mocked(fetchOverview);
const mockFetchJob = vi.mocked(fetchJob);
const mockCreate = vi.mocked(createJob);
const mockResume = vi.mocked(resumeJob);
const mockPost = vi.mocked(postJob);
const searchParamsMock = vi.mocked(useSearchParams);

const detailJob: VideoJob = {
  id: "job-7",
  title: "Cosmic Shiva",
  topic: "Shiva meditation",
  status: "WAITING_APPROVAL",
  script: "The script text",
  videoPrompt: "The prompt text",
  qcReport: "PASS",
  copyrightRisk: "LOW",
  copyrightReport: "All original",
  description: "A description",
  tags: ["shiva"],
  estimatedCostInr: 0,
  flowCreditsUsed: 10,
  videoFile: "work/inbox/shiva.mp4"
};

beforeEach(() => {
  vi.clearAllMocks();
  searchParamsMock.mockReturnValue(new URLSearchParams() as never);
  mockOverview.mockResolvedValue({ totalJobs: 1, recentJobs: [detailJob] });
  mockFetchJob.mockResolvedValue(detailJob);
  mockCreate.mockResolvedValue({ jobId: "job-7" });
  mockResume.mockResolvedValue(detailJob);
  mockPost.mockResolvedValue({ ...detailJob, status: "POSTED" });
});

describe("Workflows page", () => {
  it("renders the forms, recent jobs and the select-a-job empty detail", async () => {
    renderWithQuery(<WorkflowsPage />);
    expect(screen.getByText("Workflows")).toBeInTheDocument();
    expect(screen.getByLabelText("New job topic")).toBeInTheDocument();
    expect(screen.getByLabelText("Job ID")).toBeInTheDocument();
    expect(await screen.findByText("Cosmic Shiva")).toBeInTheDocument();
    expect(screen.getByText("Select a job")).toBeInTheDocument();
  });

  it("starting a job calls createJob and loads the new job's detail", async () => {
    renderWithQuery(<WorkflowsPage />);
    await userEvent.type(screen.getByLabelText("New job topic"), "Shiva meditation");
    await userEvent.click(screen.getByRole("button", { name: /Start job/ }));
    await waitFor(() => expect(mockCreate).toHaveBeenCalledWith("Shiva meditation"));
    await waitFor(() => expect(mockFetchJob).toHaveBeenCalledWith("job-7"));
    expect(await screen.findByText("Job ID: job-7")).toBeInTheDocument();
    expect(screen.getByText("The script text")).toBeInTheDocument();
    expect(screen.getByText("The prompt text")).toBeInTheDocument();
  });

  it("the start button stays disabled for a blank topic", async () => {
    renderWithQuery(<WorkflowsPage />);
    expect(screen.getByRole("button", { name: /Start job/ })).toBeDisabled();
    await userEvent.type(screen.getByLabelText("New job topic"), "   ");
    expect(screen.getByRole("button", { name: /Start job/ })).toBeDisabled();
    expect(mockCreate).not.toHaveBeenCalled();
  });

  it("a create failure shows the error under the form", async () => {
    mockCreate.mockRejectedValue(new Error("No AI provider could serve this call"));
    renderWithQuery(<WorkflowsPage />);
    await userEvent.type(screen.getByLabelText("New job topic"), "Shiva");
    await userEvent.click(screen.getByRole("button", { name: /Start job/ }));
    expect(await screen.findByText("No AI provider could serve this call")).toBeInTheDocument();
  });

  it("opening by job ID loads that job", async () => {
    renderWithQuery(<WorkflowsPage />);
    await userEvent.type(screen.getByLabelText("Job ID"), "job-7");
    await userEvent.click(screen.getByRole("button", { name: /Open/ }));
    await waitFor(() => expect(mockFetchJob).toHaveBeenCalledWith("job-7"));
    expect(await screen.findByText("Job ID: job-7")).toBeInTheDocument();
  });

  it("a jobId in the URL opens the detail directly, with timeline and metadata", async () => {
    searchParamsMock.mockReturnValue(new URLSearchParams("jobId=job-7") as never);
    renderWithQuery(<WorkflowsPage />);
    expect(await screen.findByText("Job ID: job-7")).toBeInTheDocument();
    expect(mockFetchJob).toHaveBeenCalledWith("job-7");
    expect(screen.getByText("Status timeline")).toBeInTheDocument();
    expect(screen.getByText("Current")).toBeInTheDocument();
    expect(screen.getByText(/Risk: LOW/)).toBeInTheDocument();
    expect(screen.getByText("work/inbox/shiva.mp4")).toBeInTheDocument();
    // not APPROVED -> posting stays locked
    expect(screen.getByRole("button", { name: /Post approved job/ })).toBeDisabled();
  });

  it("resume button calls resumeJob", async () => {
    searchParamsMock.mockReturnValue(new URLSearchParams("jobId=job-7") as never);
    renderWithQuery(<WorkflowsPage />);
    await screen.findByText("Job ID: job-7");
    await userEvent.click(screen.getByRole("button", { name: /Resume pipeline/ }));
    await waitFor(() => expect(mockResume).toHaveBeenCalledWith("job-7"));
  });

  it("an APPROVED job can be posted", async () => {
    mockFetchJob.mockResolvedValue({ ...detailJob, status: "APPROVED" });
    searchParamsMock.mockReturnValue(new URLSearchParams("jobId=job-7") as never);
    renderWithQuery(<WorkflowsPage />);
    await screen.findByText("Job ID: job-7");
    const postButton = screen.getByRole("button", { name: /Post approved job/ });
    expect(postButton).toBeEnabled();
    await userEvent.click(postButton);
    await waitFor(() => expect(mockPost).toHaveBeenCalledWith("job-7"));
  });

  it("a blocked job shows its status badge in the timeline", async () => {
    mockFetchJob.mockResolvedValue({ ...detailJob, status: "QC_FAILED", error: "Blurry frames" });
    searchParamsMock.mockReturnValue(new URLSearchParams("jobId=job-7") as never);
    renderWithQuery(<WorkflowsPage />);
    await screen.findByText("Job ID: job-7");
    expect(screen.getByText("Blurry frames")).toBeInTheDocument();
    expect(screen.getAllByText("Qc Failed").length).toBeGreaterThanOrEqual(1);
  });

  it("detail fetch failure shows an error state", async () => {
    mockFetchJob.mockRejectedValue(new Error("Unknown job id: job-7"));
    searchParamsMock.mockReturnValue(new URLSearchParams("jobId=job-7") as never);
    renderWithQuery(<WorkflowsPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("Unknown job id: job-7")).toBeInTheDocument();
  });

  it("recent jobs area shows its own error state when the overview fails", async () => {
    mockOverview.mockRejectedValue(new Error("overview down"));
    renderWithQuery(<WorkflowsPage />);
    expect(await screen.findByText("overview down")).toBeInTheDocument();
  });
});
