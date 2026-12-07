"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleDollarSign, Clapperboard, Coins, Hourglass } from "lucide-react";
import { JobsTable } from "@/components/JobsTable";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { PageSkeleton } from "@/components/ui/skeleton";
import { fetchOverview, getErrorMessage } from "@/lib/api";
import { asArray, displayStatus, firstNumber, formatInr, statusTone } from "@/lib/data";
import type { VideoJob } from "@/lib/types";

function KpiCard({
  label,
  value,
  helper,
  icon: Icon
}: {
  label: string;
  value: string;
  helper: string;
  icon: typeof Clapperboard;
}) {
  return (
    <Card>
      <CardContent className="pt-6">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-sm font-medium text-slate-500">{label}</p>
            <p className="mt-2 text-3xl font-semibold tracking-tight text-slate-900">{value}</p>
            <p className="mt-2 text-sm text-slate-400">{helper}</p>
          </div>
          <div className="rounded-2xl bg-blue-50 p-3 text-blue-600">
            <Icon className="h-6 w-6" />
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

export default function OverviewPage() {
  const overviewQuery = useQuery({
    queryKey: ["dashboard", "overview"],
    queryFn: fetchOverview
  });

  if (overviewQuery.isPending) return <PageSkeleton />;
  if (overviewQuery.isError) {
    return (
      <>
        <PageHeader
          title="Executive Overview"
          description="A quick view of production, approvals, cost, and Flow credits."
        />
        <ErrorState
          message={getErrorMessage(overviewQuery.error)}
          onRetry={() => overviewQuery.refetch()}
        />
      </>
    );
  }

  const overview = overviewQuery.data;
  const counts =
    overview.jobsByStatus ?? overview.statusCounts ?? overview.counts ?? {};
  const countEntries = Object.entries(counts).filter(([, value]) => typeof value === "number");
  const totalFromCounts = countEntries.reduce((sum, [, value]) => sum + Number(value), 0);
  const recentJobs = asArray<VideoJob>(overview, ["recentJobs", "jobs", "latestJobs"]);
  const totalJobs = overview.totalJobs ?? (totalFromCounts || recentJobs.length);
  const waitingApproval =
    countEntries.find(([status]) => status.toUpperCase() === "WAITING_APPROVAL")?.[1] ?? 0;
  const todayCost = firstNumber(overview, [
    "todayCostInr",
    "todaysCostInr",
    "todayCost",
    "costTodayInr",
    "dailyCostInr"
  ]);
  const flowCredits = firstNumber(overview, [
    "flowCreditsUsedToday",
    "todayFlowCredits",
    "flowCreditsUsed",
    "flowCredits"
  ]);

  return (
    <>
      <PageHeader
        title="Executive Overview"
        description="Production status, today's spend, Flow credits, and the latest video jobs at a glance."
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <KpiCard
          label="Total jobs"
          value={String(totalJobs)}
          helper="All pipeline jobs known to the backend"
          icon={Clapperboard}
        />
        <KpiCard
          label="Waiting approval"
          value={String(waitingApproval)}
          helper="Finished jobs that need your decision"
          icon={Hourglass}
        />
        <KpiCard
          label="Today's cost"
          value={formatInr(todayCost)}
          helper="Recorded by the Cost Control agent"
          icon={CircleDollarSign}
        />
        <KpiCard
          label="Flow credits used"
          value={flowCredits === undefined ? "—" : String(flowCredits)}
          helper="Tracked separately from rupee cost"
          icon={Coins}
        />
      </div>

      <div className="mt-5 grid gap-5 xl:grid-cols-[minmax(0,1.5fr)_minmax(280px,0.7fr)]">
        <Card>
          <CardHeader>
            <CardTitle>Recent jobs</CardTitle>
            <CardDescription>The newest jobs returned by the dashboard API.</CardDescription>
          </CardHeader>
          <CardContent>
            {recentJobs.length ? (
              <JobsTable jobs={recentJobs.slice(0, 10)} />
            ) : (
              <EmptyState
                title="No jobs yet"
                description="Start a job from Workflows and it will appear here after the backend returns it in the overview."
              />
            )}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Jobs by status</CardTitle>
            <CardDescription>Current pipeline distribution.</CardDescription>
          </CardHeader>
          <CardContent>
            {countEntries.length ? (
              <div className="space-y-3">
                {countEntries.map(([status, count]) => (
                  <div
                    key={status}
                    className="flex items-center justify-between gap-3 rounded-2xl bg-slate-50 px-4 py-3"
                  >
                    <Badge tone={statusTone(status)}>{displayStatus(status)}</Badge>
                    <span className="text-lg font-semibold text-slate-800">{count}</span>
                  </div>
                ))}
              </div>
            ) : (
              <EmptyState
                title="No status totals"
                description="The backend has not returned job status counts yet."
              />
            )}
          </CardContent>
        </Card>
      </div>
    </>
  );
}
