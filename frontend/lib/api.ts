import axios from "axios";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";
import type {
  AnalyticsVideo,
  DashboardOverview,
  RejectJobRequest,
  VideoJob
} from "./types";

export function getApiBaseUrl(): string {
  const configured = useSettingsStore.getState().apiBaseUrl;
  return (configured || DEFAULT_API_URL).replace(/\/$/, "");
}

export const api = axios.create({
  headers: { "Content-Type": "application/json" },
  timeout: 30_000
});

api.interceptors.request.use((config) => {
  config.baseURL = getApiBaseUrl();
  return config;
});

export async function fetchOverview(): Promise<DashboardOverview> {
  const { data } = await api.get<DashboardOverview>("/api/dashboard/overview");
  return data;
}

export async function fetchApprovals(): Promise<unknown> {
  const { data } = await api.get("/api/dashboard/approvals");
  return data;
}

export async function fetchAgents(): Promise<unknown> {
  const { data } = await api.get("/api/dashboard/agents");
  return data;
}

export async function fetchJob(jobId: string): Promise<VideoJob> {
  const { data } = await api.get<VideoJob>(`/api/pipeline/${encodeURIComponent(jobId)}`);
  return data;
}

export async function createJob(topic: string, durationSeconds = 10,
  referenceVideo = "", referenceImage = ""): Promise<{ jobId: string }> {
  const { data } = await api.post<{ jobId: string }>("/api/pipeline/run", {
    topic,
    durationSeconds,
    referenceVideo,
    referenceImage
  });
  return data;
}

export async function approveJob(jobId: string): Promise<VideoJob> {
  const { data } = await api.post<VideoJob>(`/api/pipeline/${encodeURIComponent(jobId)}/approve`);
  return data;
}

export async function rejectJob(
  jobId: string,
  request: RejectJobRequest
): Promise<VideoJob> {
  const { data } = await api.post<VideoJob>(
    `/api/pipeline/${encodeURIComponent(jobId)}/reject`,
    request
  );
  return data;
}

export async function resumeJob(jobId: string): Promise<VideoJob> {
  const { data } = await api.post<VideoJob>(`/api/pipeline/${encodeURIComponent(jobId)}/resume`);
  return data;
}

export async function postJob(jobId: string): Promise<VideoJob> {
  const { data } = await api.post<VideoJob>(`/api/pipeline/${encodeURIComponent(jobId)}/post`);
  return data;
}

export async function fetchAnalyticsVideos(): Promise<unknown> {
  const { data } = await api.get("/api/analytics/videos");
  return data;
}

export async function updateAnalyticsStats(
  id: string,
  stats: Pick<AnalyticsVideo, "views" | "likes" | "comments">
): Promise<AnalyticsVideo> {
  const { data } = await api.put<AnalyticsVideo>(
    `/api/analytics/videos/${encodeURIComponent(id)}/stats`,
    stats
  );
  return data;
}

export async function fetchLearningRules(): Promise<unknown> {
  const { data } = await api.get("/api/learning/rules");
  return data;
}

export function getErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const responseData = error.response?.data as { message?: string; error?: string } | undefined;
    return (
      responseData?.message ??
      responseData?.error ??
      (error.response
        ? `Request failed (${error.response.status}). Please check that the backend is running.`
        : "Could not reach the backend. Check the API URL in Settings.")
    );
  }
  return error instanceof Error ? error.message : "Something went wrong.";
}
