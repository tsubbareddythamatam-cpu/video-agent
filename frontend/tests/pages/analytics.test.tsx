import { fireEvent, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import AnalyticsPage from "@/app/analytics/page";
import { fetchAnalyticsVideos, updateAnalyticsStats } from "@/lib/api";
import type { AnalyticsVideo } from "@/lib/types";
import { renderWithQuery } from "../helpers";

vi.mock("@/lib/api", async (importActual) => {
  const actual = await importActual<typeof import("@/lib/api")>();
  return { ...actual, fetchAnalyticsVideos: vi.fn(), updateAnalyticsStats: vi.fn() };
});

const mockFetch = vi.mocked(fetchAnalyticsVideos);
const mockUpdate = vi.mocked(updateAnalyticsStats);

const video: AnalyticsVideo = {
  id: "a1",
  title: "Shiva Opens His Eyes",
  platform: "youtube",
  url: "https://youtube.com/shorts/abc",
  views: 100,
  likes: 5,
  comments: 2,
  publishedAt: "2026-12-07"
};

beforeEach(() => {
  vi.clearAllMocks();
  mockFetch.mockResolvedValue([video]);
  mockUpdate.mockResolvedValue(video);
});

describe("Analytics page", () => {
  it("shows the loading skeleton first", () => {
    mockFetch.mockReturnValue(new Promise(() => {}));
    renderWithQuery(<AnalyticsPage />);
    expect(screen.getByLabelText("Loading")).toBeInTheDocument();
  });

  it("renders a video row with platform, link and saved stats", async () => {
    renderWithQuery(<AnalyticsPage />);
    expect(await screen.findByText("Shiva Opens His Eyes")).toBeInTheDocument();
    expect(screen.getByText("youtube")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Open/ })).toHaveAttribute(
      "href",
      "https://youtube.com/shorts/abc"
    );
    expect(screen.getByText("Saved: 100")).toBeInTheDocument();
    expect(screen.getByLabelText("Views for Shiva Opens His Eyes")).toHaveValue(100);
    expect(screen.getByLabelText("Likes for Shiva Opens His Eyes")).toHaveValue(5);
    expect(screen.getByLabelText("Comments for Shiva Opens His Eyes")).toHaveValue(2);
    expect(screen.getByText("2026-12-07")).toBeInTheDocument();
  });

  it("editing stats and clicking Save calls updateAnalyticsStats with numbers", async () => {
    renderWithQuery(<AnalyticsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    const viewsInput = screen.getByLabelText("Views for Shiva Opens His Eyes");
    await userEvent.clear(viewsInput);
    await userEvent.type(viewsInput, "250");
    const likesInput = screen.getByLabelText("Likes for Shiva Opens His Eyes");
    await userEvent.clear(likesInput);
    await userEvent.type(likesInput, "42");
    await userEvent.click(screen.getByRole("button", { name: /Save/ }));
    await waitFor(() =>
      expect(mockUpdate).toHaveBeenCalledWith("a1", { views: 250, likes: 42, comments: 2 })
    );
    expect(await screen.findByRole("button", { name: /Saved/ })).toBeInTheDocument();
  });

  it("invalid numbers are clamped to zero on save", async () => {
    renderWithQuery(<AnalyticsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    const viewsInput = screen.getByLabelText("Views for Shiva Opens His Eyes");
    fireEvent.change(viewsInput, { target: { value: "-5" } });
    await userEvent.click(screen.getByRole("button", { name: /Save/ }));
    await waitFor(() =>
      expect(mockUpdate).toHaveBeenCalledWith("a1", { views: 0, likes: 5, comments: 2 })
    );
  });

  it("a save failure shows the error under the row", async () => {
    mockUpdate.mockRejectedValue(new Error("Unknown analytics id"));
    renderWithQuery(<AnalyticsPage />);
    await screen.findByText("Shiva Opens His Eyes");
    await userEvent.click(screen.getByRole("button", { name: /Save/ }));
    expect(await screen.findByText("Unknown analytics id")).toBeInTheDocument();
  });

  it("shows the empty state when nothing is tracked", async () => {
    mockFetch.mockResolvedValue([]);
    renderWithQuery(<AnalyticsPage />);
    expect(await screen.findByText("No published videos tracked")).toBeInTheDocument();
  });

  it("shows an error state when the fetch fails", async () => {
    mockFetch.mockRejectedValue(new Error("analytics unavailable"));
    renderWithQuery(<AnalyticsPage />);
    expect(await screen.findByText("Could not load this page")).toBeInTheDocument();
    expect(screen.getByText("analytics unavailable")).toBeInTheDocument();
  });
});
