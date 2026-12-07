"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Eye, X } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardFooter, CardHeader, CardTitle } from "@/components/ui/card";
import { Textarea } from "@/components/ui/input";
import { PageSkeleton } from "@/components/ui/skeleton";
import { approveJob, fetchApprovals, getErrorMessage, rejectJob } from "@/lib/api";
import {
  asArray,
  displayStatus,
  formatInr,
  getJobId,
  getJobTags,
  statusTone
} from "@/lib/data";
import type { RejectJobRequest, VideoJob } from "@/lib/types";

const rejectStages: RejectJobRequest["stage"][] = [
  "SCRIPT",
  "PROMPT",
  "VIDEO",
  "METADATA"
];

function ApprovalCard({ job }: { job: VideoJob }) {
  const queryClient = useQueryClient();
  const jobId = getJobId(job);
  const [reason, setReason] = useState("");
  const [stage, setStage] = useState<RejectJobRequest["stage"]>("SCRIPT");
  const [formError, setFormError] = useState("");

  const invalidate = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ["dashboard", "approvals"] }),
      queryClient.invalidateQueries({ queryKey: ["dashboard", "overview"] }),
      queryClient.invalidateQueries({ queryKey: ["pipeline", jobId] })
    ]);
  };

  const approveMutation = useMutation({
    mutationFn: () => approveJob(jobId),
    onSuccess: invalidate
  });

  const rejectMutation = useMutation({
    mutationFn: () => rejectJob(jobId, { reason: reason.trim(), stage }),
    onSuccess: invalidate
  });

  const busy = approveMutation.isPending || rejectMutation.isPending;
  const qcText = job.qcVerdict ?? job.qcReport;
  const qcTone = qcText?.trim().toUpperCase().startsWith("PASS") ? "green" : "slate";
  const tags = getJobTags(job);
  const mutationError = approveMutation.error ?? rejectMutation.error;

  function handleReject() {
    if (!reason.trim()) {
      setFormError("Please enter a reason so the agent knows what to improve.");
      return;
    }
    setFormError("");
    rejectMutation.mutate();
  }

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="min-w-0">
            <CardTitle className="break-words text-lg leading-6">
              {job.title || job.topic || "Untitled video"}
            </CardTitle>
            {job.title && job.topic ? (
              <p className="mt-2 break-words text-sm text-slate-500">Topic: {job.topic}</p>
            ) : null}
          </div>
          <Badge tone="amber">{displayStatus(job.status ?? "WAITING_APPROVAL")}</Badge>
        </div>
      </CardHeader>

      <CardContent className="space-y-5">
        <div className="grid gap-3 sm:grid-cols-3">
          <div className="rounded-2xl bg-slate-50 p-4">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">QC verdict</p>
            <div className="mt-2">
              <Badge tone={qcTone}>{qcText ? (qcText.trim().toUpperCase().startsWith("PASS") ? "PASS" : "See report") : "Not available"}</Badge>
            </div>
            {job.qcReport ? (
              <p className="mt-2 line-clamp-3 text-xs leading-5 text-slate-500">{job.qcReport}</p>
            ) : null}
          </div>
          <div className="rounded-2xl bg-slate-50 p-4">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Copyright risk</p>
            <div className="mt-2">
              <Badge tone={statusTone(job.copyrightRisk)}>{job.copyrightRisk ?? "Not available"}</Badge>
            </div>
            {job.copyrightReport ? (
              <p className="mt-2 line-clamp-3 text-xs leading-5 text-slate-500">{job.copyrightReport}</p>
            ) : null}
          </div>
          <div className="rounded-2xl bg-slate-50 p-4">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Estimated cost</p>
            <p className="mt-2 text-lg font-semibold text-slate-800">{formatInr(job.estimatedCostInr)}</p>
            <p className="mt-1 text-xs text-slate-500">{job.flowCreditsUsed ?? 0} Flow credits</p>
          </div>
        </div>

        {job.description ? (
          <p className="whitespace-pre-wrap break-words text-sm leading-6 text-slate-600">
            {job.description}
          </p>
        ) : null}

        {tags.length ? (
          <div className="flex flex-wrap gap-2">
            {tags.map((tag) => (
              <Badge key={tag} tone="blue">
                {tag}
              </Badge>
            ))}
          </div>
        ) : null}

        <div className="rounded-3xl border border-slate-100 bg-white p-4">
          <label
            htmlFor={`reject-reason-${jobId}`}
            className="text-sm font-medium text-slate-700"
          >
            Reject back to a stage
          </label>
          <Textarea
            id={`reject-reason-${jobId}`}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
            placeholder="Reason for rejection — for example: dialogue line is weak"
            className="mt-3"
          />
          <div className="mt-3 flex flex-col gap-3 sm:flex-row">
            <label className="flex flex-1 flex-col gap-2 text-sm font-medium text-slate-700">
              Stage
              <select
                value={stage}
                onChange={(event) => setStage(event.target.value as RejectJobRequest["stage"])}
                className="h-11 rounded-xl border border-slate-200 bg-white px-3 text-sm shadow-sm outline-none focus:border-blue-300 focus:ring-4 focus:ring-blue-100"
              >
                {rejectStages.map((value) => (
                  <option key={value} value={value}>
                    {value}
                  </option>
                ))}
              </select>
            </label>
            <div className="flex items-end">
              <Button variant="danger" onClick={handleReject} disabled={!jobId || busy}>
                <X className="h-4 w-4" /> Reject
              </Button>
            </div>
          </div>
          {formError ? <p className="mt-3 text-sm text-rose-600">{formError}</p> : null}
        </div>

        {mutationError ? (
          <p className="rounded-2xl bg-rose-50 px-4 py-3 text-sm text-rose-700">
            {getErrorMessage(mutationError)}
          </p>
        ) : null}
      </CardContent>

      <CardFooter className="flex-col items-stretch sm:flex-row sm:items-center">
        {jobId ? (
          <Link
            href={`/workflows?jobId=${encodeURIComponent(jobId)}`}
            className="inline-flex h-10 items-center justify-center gap-2 rounded-xl border border-slate-200 bg-white px-4 text-sm font-medium text-slate-700 shadow-sm transition hover:bg-slate-50"
          >
            <Eye className="h-4 w-4" /> Review full job
          </Link>
        ) : null}
        <Button
          variant="success"
          className="sm:ml-auto"
          onClick={() => approveMutation.mutate()}
          disabled={!jobId || busy}
        >
          <Check className="h-4 w-4" />
          {approveMutation.isPending ? "Approving…" : "Approve"}
        </Button>
      </CardFooter>
    </Card>
  );
}

export default function ApprovalsPage() {
  const approvalsQuery = useQuery({
    queryKey: ["dashboard", "approvals"],
    queryFn: fetchApprovals
  });

  if (approvalsQuery.isPending) return <PageSkeleton cards={2} />;
  if (approvalsQuery.isError) {
    return (
      <>
        <PageHeader
          title="Approval Queue"
          description="Review completed videos before anything is published."
        />
        <ErrorState
          message={getErrorMessage(approvalsQuery.error)}
          onRetry={() => approvalsQuery.refetch()}
        />
      </>
    );
  }

  const jobs = asArray<VideoJob>(approvalsQuery.data, ["approvals", "jobs", "pendingJobs"]);

  return (
    <>
      <PageHeader
        title="Approval Queue"
        description="Only jobs that passed QC and copyright review should reach this queue. Approve to unlock posting, or reject back to the stage that needs work."
      />
      {jobs.length ? (
        <div className="grid gap-5 xl:grid-cols-2">
          {jobs.map((job, index) => (
            <ApprovalCard key={getJobId(job) || index} job={job} />
          ))}
        </div>
      ) : (
        <EmptyState
          title="No videos waiting"
          description="When a job reaches WAITING_APPROVAL, it will appear here for your decision."
        />
      )}
    </>
  );
}
