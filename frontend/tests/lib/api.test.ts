import { AxiosError } from "axios";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  api,
  approveJob,
  createJob,
  fetchAgents,
  fetchAnalyticsVideos,
  fetchApprovals,
  fetchJob,
  fetchLearningRules,
  fetchOverview,
  getApiBaseUrl,
  getErrorMessage,
  postJob,
  rejectJob,
  resumeJob,
  updateAnalyticsStats
} from "@/lib/api";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";

describe("getApiBaseUrl", () => {
  beforeEach(() => {
    useSettingsStore.setState({ apiBaseUrl: DEFAULT_API_URL, dailyBudgetInr: 0 });
  });

  it("returns the configured URL", () => {
    expect(getApiBaseUrl()).toBe("http://localhost:8080");
  });

  it("uses the store value and strips one trailing slash", () => {
    useSettingsStore.setState({ apiBaseUrl: "http://lan-box:9000/" });
    expect(getApiBaseUrl()).toBe("http://lan-box:9000");
  });

  it("falls back to the default when the store value is empty", () => {
    useSettingsStore.setState({ apiBaseUrl: "" });
    expect(getApiBaseUrl()).toBe(DEFAULT_API_URL);
  });
});

describe("request interceptor", () => {
  it("stamps every request with the current base URL", () => {
    useSettingsStore.setState({ apiBaseUrl: "http://stamp:1234" });
    const handlers = (api.interceptors.request as unknown as {
      handlers: { fulfilled: (c: Record<string, unknown>) => Record<string, unknown> }[];
    }).handlers;
    expect(handlers.length).toBeGreaterThan(0);
    const config = handlers[0].fulfilled({});
    expect(config.baseURL).toBe("http://stamp:1234");
  });
});

describe("api fetch/mutation helpers", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("fetchOverview GETs the dashboard overview", async () => {
    const spy = vi.spyOn(api, "get").mockResolvedValue({ data: { totalJobs: 3 } });
    await expect(fetchOverview()).resolves.toEqual({ totalJobs: 3 });
    expect(spy).toHaveBeenCalledWith("/api/dashboard/overview");
  });

  it("fetchApprovals and fetchAgents hit the dashboard endpoints", async () => {
    const spy = vi.spyOn(api, "get").mockResolvedValue({ data: [] });
    await fetchApprovals();
    await fetchAgents();
    expect(spy).toHaveBeenCalledWith("/api/dashboard/approvals");
    expect(spy).toHaveBeenCalledWith("/api/dashboard/agents");
  });

  it("fetchJob encodes the job id", async () => {
    const spy = vi.spyOn(api, "get").mockResolvedValue({ data: { id: "a b" } });
    await fetchJob("a b");
    expect(spy).toHaveBeenCalledWith("/api/pipeline/a%20b");
  });

  it("createJob posts the topic to /run", async () => {
    const spy = vi.spyOn(api, "post").mockResolvedValue({ data: { jobId: "j1" } });
    await expect(createJob("Shiva topic")).resolves.toEqual({ jobId: "j1" });
    expect(spy).toHaveBeenCalledWith("/api/pipeline/run", { topic: "Shiva topic" });
  });

  it("approve, resume and post hit their job endpoints", async () => {
    const spy = vi.spyOn(api, "post").mockResolvedValue({ data: {} });
    await approveJob("j1");
    await resumeJob("j1");
    await postJob("j1");
    expect(spy).toHaveBeenCalledWith("/api/pipeline/j1/approve");
    expect(spy).toHaveBeenCalledWith("/api/pipeline/j1/resume");
    expect(spy).toHaveBeenCalledWith("/api/pipeline/j1/post");
  });

  it("rejectJob posts the reason and stage", async () => {
    const spy = vi.spyOn(api, "post").mockResolvedValue({ data: {} });
    await rejectJob("j1", { reason: "weak line", stage: "SCRIPT" });
    expect(spy).toHaveBeenCalledWith("/api/pipeline/j1/reject", {
      reason: "weak line",
      stage: "SCRIPT"
    });
  });

  it("analytics helpers use the analytics endpoints", async () => {
    const getSpy = vi.spyOn(api, "get").mockResolvedValue({ data: [] });
    const putSpy = vi.spyOn(api, "put").mockResolvedValue({ data: { id: "v1" } });
    await fetchAnalyticsVideos();
    expect(getSpy).toHaveBeenCalledWith("/api/analytics/videos");
    await updateAnalyticsStats("v1", { views: 10, likes: 2, comments: 1 });
    expect(putSpy).toHaveBeenCalledWith("/api/analytics/videos/v1/stats", {
      views: 10,
      likes: 2,
      comments: 1
    });
  });

  it("fetchLearningRules GETs the learning endpoint", async () => {
    const spy = vi.spyOn(api, "get").mockResolvedValue({ data: { rules: [] } });
    await fetchLearningRules();
    expect(spy).toHaveBeenCalledWith("/api/learning/rules");
  });
});

function axiosError(response?: { data?: unknown; status?: number }): AxiosError {
  return new AxiosError(
    "request failed",
    "ERR_TEST",
    {} as never,
    {},
    response
      ? ({
          data: response.data,
          status: response.status ?? 500,
          statusText: "Error",
          headers: {},
          config: {} as never
        } as never)
      : undefined
  );
}

describe("getErrorMessage", () => {
  it("prefers the backend's message field", () => {
    expect(getErrorMessage(axiosError({ data: { message: "Backend says no" } })))
      .toBe("Backend says no");
  });

  it("falls back to the error field", () => {
    expect(getErrorMessage(axiosError({ data: { error: "Unknown job id" } })))
      .toBe("Unknown job id");
  });

  it("falls back to the HTTP status when the body has neither", () => {
    expect(getErrorMessage(axiosError({ data: {}, status: 503 }))).toBe(
      "Request failed (503). Please check that the backend is running."
    );
  });

  it("explains network failures (no response at all)", () => {
    expect(getErrorMessage(axiosError())).toBe(
      "Could not reach the backend. Check the API URL in Settings."
    );
  });

  it("uses a plain Error's message", () => {
    expect(getErrorMessage(new Error("plain failure"))).toBe("plain failure");
  });

  it("has a generic fallback for anything else", () => {
    expect(getErrorMessage("a string")).toBe("Something went wrong.");
    expect(getErrorMessage(undefined)).toBe("Something went wrong.");
    expect(getErrorMessage(42)).toBe("Something went wrong.");
  });
});
