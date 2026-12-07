import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { JobsTable } from "@/components/JobsTable";
import type { VideoJob } from "@/lib/types";

describe("JobsTable", () => {
  it("renders jobs with title, topic, status, cost, credits and a View link", () => {
    const jobs: VideoJob[] = [
      {
        id: "job-1",
        title: "Shiva Opens His Eyes",
        topic: "Shiva face reveal",
        status: "WAITING_APPROVAL",
        estimatedCostInr: 12.5,
        flowCreditsUsed: 10
      }
    ];
    render(<JobsTable jobs={jobs} />);
    expect(screen.getByText("Shiva Opens His Eyes")).toBeInTheDocument();
    expect(screen.getByText("Shiva face reveal")).toBeInTheDocument();
    expect(screen.getByText("Waiting Approval")).toBeInTheDocument();
    expect(screen.getByText("₹12.50")).toBeInTheDocument();
    expect(screen.getByText("10")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "View" })).toHaveAttribute(
      "href",
      "/workflows?jobId=job-1"
    );
  });

  it("prefers jobId over id for the link and encodes it", () => {
    render(<JobsTable jobs={[{ jobId: "a b", id: "ignored", topic: "T" }]} />);
    expect(screen.getByRole("link", { name: "View" })).toHaveAttribute(
      "href",
      "/workflows?jobId=a%20b"
    );
  });

  it("falls back to the topic, then Untitled, and shows a dash without an id", () => {
    render(
      <JobsTable
        jobs={[
          { topic: "Topic only", status: "NEW" },
          { status: "POSTED", flowCreditsUsed: 0 },
          { id: "job-3", title: "Title only", status: "APPROVED" }
        ]}
      />
    );
    expect(screen.getByText("Topic only")).toBeInTheDocument();
    expect(screen.getByText("Untitled job")).toBeInTheDocument();
    expect(screen.getByText("Title only")).toBeInTheDocument();
    expect(screen.getByText("New")).toBeInTheDocument();
    expect(screen.getByText("Posted")).toBeInTheDocument();
    // only the job with an id gets a link; the other two show dashes
    const links = screen.getAllByRole("link");
    expect(links).toHaveLength(1);
    expect(links[0]).toHaveAttribute("href", "/workflows?jobId=job-3");
    expect(screen.getAllByText("—").length).toBeGreaterThanOrEqual(2);
  });

  it("renders just the headers for an empty list", () => {
    render(<JobsTable jobs={[]} />);
    expect(screen.getByRole("columnheader", { name: "Video" })).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Status" })).toBeInTheDocument();
    expect(screen.queryByRole("cell")).not.toBeInTheDocument();
  });
});
