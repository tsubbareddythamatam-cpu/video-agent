export interface VideoJob {
  id?: string;
  jobId?: string;
  topic?: string;
  status?: string;
  script?: string;
  videoPrompt?: string;
  prompt?: string;
  videoFile?: string;
  thumbnailFile?: string;
  qcReport?: string;
  qcVerdict?: string;
  plannedAudio?: string;
  copyrightRisk?: string;
  copyrightReport?: string;
  title?: string;
  description?: string;
  tags?: string | string[];
  youtubeUrl?: string;
  instagramUrl?: string;
  error?: string;
  estimatedCostInr?: number;
  flowCreditsUsed?: number;
  createdAt?: string;
  updatedAt?: string;
  [key: string]: unknown;
}

export interface DashboardOverview {
  jobsByStatus?: Record<string, number>;
  statusCounts?: Record<string, number>;
  counts?: Record<string, number>;
  totalJobs?: number;
  todayCostInr?: number;
  todaysCostInr?: number;
  todayCost?: number;
  costTodayInr?: number;
  dailyCostInr?: number;
  flowCreditsUsed?: number;
  flowCreditsUsedToday?: number;
  todayFlowCredits?: number;
  flowCredits?: number;
  dailyBudgetInr?: number;
  freeQuotaRemaining?: Record<string, number>;
  recentJobs?: VideoJob[];
  jobs?: VideoJob[];
  latestJobs?: VideoJob[];
  providers?: ProviderInfo[];
  [key: string]: unknown;
}

export interface AgentInfo {
  name?: string;
  agentName?: string;
  className?: string;
  description?: string;
  role?: string;
  health?: string;
  status?: string;
  healthy?: boolean;
  enabled?: boolean;
  [key: string]: unknown;
}

export interface ProviderInfo {
  name?: string;
  provider?: string;
  status?: string;
  health?: string;
  available?: boolean;
  model?: string;
  costInr?: number;
  calls?: number;
  [key: string]: unknown;
}

export interface AnalyticsVideo {
  id: string;
  title?: string;
  platform?: string;
  url?: string;
  youtubeUrl?: string;
  instagramUrl?: string;
  views?: number;
  likes?: number;
  comments?: number;
  publishedAt?: string;
  [key: string]: unknown;
}

export type LearningRule =
  | string
  | {
      title?: string;
      rule?: string;
      text?: string;
      description?: string;
      evidence?: string;
      category?: string;
      source?: string;
      [key: string]: unknown;
    };

export interface RejectJobRequest {
  reason: string;
  stage: "SCRIPT" | "PROMPT" | "VIDEO" | "METADATA";
}
