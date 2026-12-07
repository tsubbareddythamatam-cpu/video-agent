import type { VideoJob } from "./types";

const LIST_KEYS = [
  "items",
  "data",
  "results",
  "jobs",
  "recentJobs",
  "latestJobs",
  "approvals",
  "pendingJobs",
  "videos",
  "rules",
  "agents",
  "providers"
];

export function asArray<T>(value: unknown, preferredKeys: string[] = []): T[] {
  if (Array.isArray(value)) return value as T[];
  if (!value || typeof value !== "object") return [];

  const record = value as Record<string, unknown>;
  for (const key of [...preferredKeys, ...LIST_KEYS]) {
    if (Array.isArray(record[key])) return record[key] as T[];
  }
  return [];
}

export function getJobId(job: VideoJob): string {
  return String(job.jobId ?? job.id ?? "");
}

export function getJobTags(job: VideoJob): string[] {
  if (Array.isArray(job.tags)) return job.tags.map(String);
  if (typeof job.tags === "string") {
    return job.tags
      .split(",")
      .map((tag) => tag.trim())
      .filter(Boolean);
  }
  return [];
}

export function firstNumber(
  source: Record<string, unknown> | undefined,
  keys: string[]
): number | undefined {
  if (!source) return undefined;
  for (const key of keys) {
    const value = source[key];
    if (typeof value === "number" && Number.isFinite(value)) return value;
    if (typeof value === "string" && value.trim() !== "") {
      const parsed = Number(value);
      if (Number.isFinite(parsed)) return parsed;
    }
  }
  return undefined;
}

export function formatInr(value?: number): string {
  if (value === undefined || value === null || Number.isNaN(value)) return "—";
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: value % 1 === 0 ? 0 : 2
  }).format(value);
}

export function formatNumber(value?: number): string {
  if (value === undefined || value === null || Number.isNaN(value)) return "—";
  return new Intl.NumberFormat("en-IN").format(value);
}

export function statusTone(status?: string): "green" | "amber" | "red" | "blue" | "slate" {
  const value = (status ?? "").toUpperCase();
  if (["POSTED", "APPROVED", "PASS", "PASSED", "HEALTHY", "UP", "LOW"].includes(value)) return "green";
  if (value.includes("WAITING") || value.includes("PENDING") || value === "MEDIUM") return "amber";
  if (value.includes("FAIL") || value.includes("BLOCK") || value.includes("ERROR") || value === "HIGH" || value.includes("REJECT")) return "red";
  if (value.includes("READY") || value.includes("RUNNING") || value.includes("PASSED")) return "blue";
  return "slate";
}

export function displayStatus(status?: string): string {
  if (!status) return "Unknown";
  return status
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}
