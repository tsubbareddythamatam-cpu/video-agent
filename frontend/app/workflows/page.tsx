"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckCircle2, Circle, ExternalLink, Plus, RotateCcw, Search, Send } from "lucide-react";
import { useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState, type FormEvent } from "react";
import { JobsTable } from "@/components/JobsTable";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { PageSkeleton, Skeleton } from "@/components/ui/skeleton";
import {
  createJob,
  fetchJob,
  fetchOverview,
  getErrorMessage,
  postJob,
  resumeJob
} from "@/lib/api";
import {
  asArray,
  displayStatus,
  formatInr,
  getJobId,
  getJobTags,
  statusTone
} from "@/lib/data";
import type { VideoJob } from "@/lib/types";

const TIMELINE = [
  "NEW",
  "SCRIPTED",
  "PROMPTED",
  "VIDEO_READY",
  "QC_PASSED",
  "COPYRIGHT_PASSED",
  "METADATA_READY",
  "WAITING_APPROVAL",
  "APPROVED",
  "POSTED"
];

function TextBlock({ title, children }: { title: string; children?: string }) {
  if (!children) return null;
  return (
    <section>
      <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500">{title}</h3>
      <div className="mt-2 whitespace-pre-wrap break-words rounded-3xl bg-slate-50 p-4 text-sm leading-6 text-slate-700">
        {children}
      </div>
    </section>
  );
}

function Timeline({ status }: { status?: string }) {
  const normalized = (status ?? "NEW").toUpperCase();
  const currentIndex = TIMELINE.indexOf(normalized);
  const blocked = normalized.includes("BLOCK") || normalized.includes("FAIL") || normalized === "REJECTED";

  return (
    <div className="space-y-1">
      {TIMELINE.map((step, index) => {
        const complete = currentIndex >= 0 && index < currentIndex;
        const current = index === currentIndex;
        return (
          <div key={step} className="flex items-center gap-3 rounded-2xl px-2 py-2">
            {complete || (current && normalized === "POSTED") ? (
              <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-500" />
            ) : (
              <Circle className={current ? "h-5 w-5 shrink-0 text-blue-500" : "h-5 w-5 shrink-0 text-slate-300"} />
            )}
            <span
              className={
                current
                  ? "font-semibold text-slate-800"
                  : complete
                    ? "text-slate-600"
                    : "text-slate-400"
              }
            >
              {displayStatus(step)}
            </span>
            {current ? <Badge tone={blocked ? "red" : "blue"}>Current</Badge> : null}
          </div>
        );
      })}
      {blocked ? (
        <div className="ml-2 mt-2">
          <Badge tone="red">{displayStatus(status)}</Badge>
        </div>
      ) : null}
    </div>
  );
}

function JobDetail({ jobId }: { jobId: string }) {
  const queryClient = useQueryClient();
  const jobQuery = useQuery({
    queryKey: ["pipeline", jobId],
    queryFn: () => fetchJob(jobId),
    enabled: Boolean(jobId)
  });

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["pipeline", jobId] }),
      queryClient.invalidateQueries({ queryKey: ["dashboard", "overview"] }),
      queryClient.invalidateQueries({ queryKey: ["dashboard", "approvals"] })
    ]);
  };

  const resumeMutation = useMutation({
    mutationFn: () => resumeJob(jobId),
    onSuccess: invalidate
  });
  const postMutation = useMutation({
    mutationFn: () => postJob(jobId),
    onSuccess: invalidate
  });

  if (!jobId) {
    return (
      <EmptyState
        title="Select a job"
        description="Choose a recent job or paste a job ID to see its script, prompt, metadata, and publishing links."
      />
    );
  }
  if (jobQuery.isPending) {
    return (
      <div className="space-y-4" aria-label="Loading job details">
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }
  if (jobQuery.isError) {
    return (
      <ErrorState
        message={getErrorMessage(jobQuery.error)}
        onRetry={() => jobQuery.refetch()}
      />
    );
  }

  const job = jobQuery.data;
  const tags = getJobTags(job);
  const mutationError = resumeMutation.error ?? postMutation.error;
  const prompt = job.videoPrompt ?? job.prompt;

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-4 border-b border-slate-100 pb-5 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <h2 className="break-words text-xl font-semibold leading-7 text-slate-900">
            {job.title || job.topic || "Untitled job"}
          </h2>
          <p className="mt-1 break-all text-xs text-slate-400">Job ID: {jobId}</p>
          {job.topic && job.title ? <p className="mt-2 text-sm text-slate-500">Topic: {job.topic}</p> : null}
        </div>
        <Badge tone={statusTone(job.status)}>{displayStatus(job.status)}</Badge>
      </div>

      <div className="grid gap-5 lg:grid-cols-[280px_minmax(0,1fr)]">
        <div>
          <h3 className="mb-2 text-sm font-semibold uppercase tracking-wide text-slate-500">
            Status timeline
          </h3>
          <Timeline status={job.status} />
          <div className="mt-4 rounded-3xl bg-slate-50 p-4 text-sm">
            <p className="text-slate-500">Estimated cost</p>
            <p className="mt-1 text-lg font-semibold text-slate-800">{formatInr(job.estimatedCostInr)}</p>
            <p className="mt-2 text-slate-500">Flow credits</p>
            <p className="font-semibold text-slate-800">{job.flowCreditsUsed ?? "—"}</p>
          </div>
        </div>

        <div className="min-w-0 space-y-5">
          {job.error ? (
            <div className="rounded-3xl bg-rose-50 p-4 text-sm leading-6 text-rose-700">{job.error}</div>
          ) : null}
          <TextBlock title="Script">{job.script}</TextBlock>
          <TextBlock title="Video prompt">{prompt}</TextBlock>
          <TextBlock title="QC report">{job.qcReport}</TextBlock>
          <TextBlock title="Copyright report">
            {job.copyrightRisk ? `Risk: ${job.copyrightRisk}\n\n${job.copyrightReport ?? ""}` : job.copyrightReport}
          </TextBlock>

          <section>
            <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Metadata</h3>
            <div className="mt-2 space-y-3 rounded-3xl bg-slate-50 p-4">
              <p className="break-words text-sm"><span className="font-medium text-slate-500">Title: </span>{job.title ?? "—"}</p>
              <p className="whitespace-pre-wrap break-words text-sm leading-6"><span className="font-medium text-slate-500">Description: </span>{job.description ?? "—"}</p>
              <div className="flex flex-wrap gap-2">
                {tags.length ? tags.map((tag) => <Badge key={tag} tone="blue">{tag}</Badge>) : <span className="text-sm text-slate-400">No tags yet</span>}
              </div>
            </div>
          </section>

          <section>
            <h3 className="text-sm font-semibold uppercase tracking-wide text-slate-500">Files & links</h3>
            <div className="mt-2 space-y-2 rounded-3xl bg-slate-50 p-4 text-sm">
              <p className="break-all"><span className="font-medium text-slate-500">Video: </span>{job.videoFile ?? "—"}</p>
              <p className="break-all"><span className="font-medium text-slate-500">Thumbnail: </span>{job.thumbnailFile ?? "—"}</p>
              {job.youtubeUrl ? (
                <a className="flex items-center gap-1 font-medium text-blue-600" href={job.youtubeUrl} target="_blank" rel="noreferrer">
                  YouTube <ExternalLink className="h-4 w-4" />
                </a>
              ) : null}
              {job.instagramUrl ? (
                <a className="flex items-center gap-1 font-medium text-blue-600" href={job.instagramUrl} target="_blank" rel="noreferrer">
                  Instagram <ExternalLink className="h-4 w-4" />
                </a>
              ) : null}
              {!job.youtubeUrl && !job.instagramUrl ? <p className="text-slate-400">No publishing links yet</p> : null}
            </div>
          </section>
        </div>
      </div>

      {mutationError ? (
        <p className="rounded-2xl bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {getErrorMessage(mutationError)}
        </p>
      ) : null}

      <div className="flex flex-col gap-3 border-t border-slate-100 pt-5 sm:flex-row">
        <Button variant="secondary" onClick={() => resumeMutation.mutate()} disabled={resumeMutation.isPending}>
          <RotateCcw className="h-4 w-4" />
          {resumeMutation.isPending ? "Resuming…" : "Resume pipeline"}
        </Button>
        <Button
          onClick={() => postMutation.mutate()}
          disabled={job.status !== "APPROVED" || postMutation.isPending}
          title={job.status !== "APPROVED" ? "Only an APPROVED job can be posted" : undefined}
        >
          <Send className="h-4 w-4" />
          {postMutation.isPending ? "Posting…" : "Post approved job"}
        </Button>
      </div>
    </div>
  );
}

function WorkflowsContent() {
  const searchParams = useSearchParams();
  const queryJobId = searchParams.get("jobId") ?? "";
  const queryClient = useQueryClient();
  const [selectedJobId, setSelectedJobId] = useState(queryJobId);
  const [manualJobId, setManualJobId] = useState(queryJobId);
  const [topic, setTopic] = useState("");
  const [durationSeconds, setDurationSeconds] = useState("10");
  const [referenceVideo, setReferenceVideo] = useState("");
  const [referenceImage, setReferenceImage] = useState("");

  useEffect(() => {
    if (queryJobId) {
      setSelectedJobId(queryJobId);
      setManualJobId(queryJobId);
    }
  }, [queryJobId]);

  const overviewQuery = useQuery({
    queryKey: ["dashboard", "overview"],
    queryFn: fetchOverview
  });

  const createMutation = useMutation({
    mutationFn: () => createJob(topic.trim(), Number(durationSeconds)),
    onSuccess: async (result) => {
      setTopic("");
      setSelectedJobId(result.jobId);
      setManualJobId(result.jobId);
      await queryClient.invalidateQueries({ queryKey: ["dashboard", "overview"] });
    }
  });

  function handleCreate(event: FormEvent) {
    event.preventDefault();
    if (topic.trim()) createMutation.mutate();
  }

  function handleManualOpen(event: FormEvent) {
    event.preventDefault();
    setSelectedJobId(manualJobId.trim());
  }

  const recentJobs = overviewQuery.data
    ? asArray<VideoJob>(overviewQuery.data, ["recentJobs", "jobs", "latestJobs"])
    : [];

  return (
    <>
      <PageHeader
        title="Workflows"
        description="Start a new pipeline job, follow its status, and inspect every agent's output before publishing."
      />

      <div className="grid gap-5 xl:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>New job</CardTitle>
            <CardDescription>Enter a topic. The backend creates the script and video prompt first.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleCreate} className="flex flex-col gap-3 sm:flex-row">
              <Input
                value={topic}
                onChange={(event) => setTopic(event.target.value)}
                placeholder="Example: Shiva opens his eyes"
                aria-label="New job topic"
              />
              <Input
                type="number"
                min={10}
                max={7200}
                value={durationSeconds}
                onChange={(event) => setDurationSeconds(event.target.value)}
                aria-label="Video duration in seconds"
                className="sm:w-44"
              />
              <Button type="submit" disabled={!topic.trim() || createMutation.isPending}>
                <Plus className="h-4 w-4" />
                {createMutation.isPending ? "Starting…" : "Start job"}
              </Button>
            </form>
            {createMutation.isError ? (
              <p className="mt-3 text-sm text-rose-600">{getErrorMessage(createMutation.error)}</p>
            ) : null}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Open by job ID</CardTitle>
            <CardDescription>Use this when a job is not in the recent list.</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleManualOpen} className="flex flex-col gap-3 sm:flex-row">
              <Input
                value={manualJobId}
                onChange={(event) => setManualJobId(event.target.value)}
                placeholder="Paste a job ID"
                aria-label="Job ID"
              />
              <Button type="submit" variant="secondary" disabled={!manualJobId.trim()}>
                <Search className="h-4 w-4" /> Open
              </Button>
            </form>
          </CardContent>
        </Card>
      </div>

      <Card className="mt-5">
        <CardHeader>
          <CardTitle>Recent jobs</CardTitle>
          <CardDescription>Returned by the executive overview endpoint.</CardDescription>
        </CardHeader>
        <CardContent>
          {overviewQuery.isPending ? (
            <div className="space-y-3"><Skeleton className="h-12 w-full" /><Skeleton className="h-12 w-full" /></div>
          ) : overviewQuery.isError ? (
            <ErrorState message={getErrorMessage(overviewQuery.error)} onRetry={() => overviewQuery.refetch()} />
          ) : recentJobs.length ? (
            <JobsTable jobs={recentJobs} />
          ) : (
            <EmptyState title="No recent jobs" description="Start a new job above, or open one by its job ID." />
          )}
        </CardContent>
      </Card>

      <Card className="mt-5">
        <CardContent className="pt-6">
          <JobDetail jobId={selectedJobId} />
        </CardContent>
      </Card>
    </>
  );
}

export default function WorkflowsPage() {
  return (
    <Suspense fallback={<PageSkeleton />}>
      <WorkflowsContent />
    </Suspense>
  );
}
