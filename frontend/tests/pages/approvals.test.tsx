import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ApprovalsPage from "@/app/approvals/page";
import { approveJob, fetchApprovals, rejectJob } from "@/lib/api";
import type { VideoJob } from "@/lib/types";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchApprovals: vi.fn(), approveJob: vi.fn(), rejectJob: vi.fn() };
});

const mockFetch = vi.mocked(fetchApprovals);
const mockApprove = vi.mocked(approveJob);
const mockReject = vi.mocked(rejectJob);

const waitingJob: VideoJob = {
  id: "job-1",
  title: "Shiva Opens His Eyes",
  topic: "Shiva face reveal",
  status: "WAITING_APPROVAL",
  qcReport: "PASS — sharp frames, clear audio",
  copyrightRisk: "LOW",
  copyrightReport: "Original script",
  estimatedCostInr: 0,
  flowCreditsUsed: 10,
  description: "A devotional Short",
  tags: "shiva, mahadev"
};

beforeEach(() => {
  vi.clearAllMocks();
  mockFetch.mockResolvedValue([waitingJob]);
  mockApprove.mockResolvedValue(waitingJob);
  mockReject.mockResolvedValue(waitingJob);
});

describe("Approvals page", () => {
  it("shows the loading skeleton first", () => {
    mockFetch.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<ApprovalsPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders a waiting job with QC, copyright, cost and tags", async () => {
    renderWithQuery(<ApprovalsPage />);
    expect(await screen.findByText("Shiva Opens His Eyes")).toBeInTheDocument();
    expect(screen.getByText("Topic: Shiva face reveal")).toBeInTheDocument();
    expect(screen.getByText("PASS")).toBeInTheDocument();
    expect(screen.getByText("LOW")).toBeInTheDocument();
    expect(screen.getByText("10 Flow credits")).toBeInTheDocument();
    expect(screen.getByText("shiva")).toBeInTheDocument();
    expect(screen.getByText("mahadev")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Review full job/ })).toHaveAttribute(
      "href",
      "/workflows?jobId=job-1"
    );
  });

  it("approve button calls approveJob with the job id", async () => {
    renderWithQuery(<ApprovalsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    await userEvent.click(screen.getByRole("button", { name: /Approve/ }));
    await waitFor(() => expect(mockApprove).toHaveBeenCalledWith("job-1"));
  });

  it("reject without a reason shows the form error and does not call the API", async () => {
    renderWithQuery(<ApprovalsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    await userEvent.click(screen.getByRole("button", { name: /Reject/ }));
    expect(
      screen.getByText("Please enter a reason so the agent knows what to improve.")
    ).toBeInTheDocument();
    expect(mockReject).not.toHaveBeenCalled();
  });

  it("reject with a reason and stage calls rejectJob", async () => {
    renderWithQuery(<ApprovalsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    await userEvent.type(
      screen.getByPlaceholderText(/Reason for rejection/),
      "dialogue line is weak"
    );
    await userEvent.selectOptions(document.querySelector("select")!, "VIDEO");
    await userEvent.click(screen.getByRole("button", { name: /Reject/ }));
    await waitFor(() =>
      expect(mockReject).toHaveBeenCalledWith("job-1", {
        reason: "dialogue line is weak",
        stage: "VIDEO"
      })
    );
  });

  it("shows a mutation error when approve fails", async () => {
    mockApprove.mockRejectedValue(new Error("Job is not waiting for approval"));
    renderWithQuery(<ApprovalsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    await userEvent.click(screen.getByRole("button", { name: /Approve/ }));
    expect(await screen.findByText("Job is not waiting for approval")).toBeInTheDocument();
  });

  it("shows the empty state when nothing is waiting", async () => {
    mockFetch.mockResolvedValue([]);
    renderWithQuery(<ApprovalsPage />);
    expect(await screen.findByText("No videos waiting")).toBeInTheDocument();
  });

  it("shows an error state when the fetch fails", async () => {
    mockFetch.mockRejectedValue(new Error("queue unavailable"));
    renderWithQuery(<ApprovalsPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("queue unavailable")).toBeInTheDocument();
  });
});
