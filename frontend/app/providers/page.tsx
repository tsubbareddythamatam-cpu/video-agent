"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleDollarSign, Coins, Gauge, WalletCards } from "lucide-react";
import { JobsTable } from "@/components/JobsTable";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { PageSkeleton } from "@/components/ui/skeleton";
import { fetchOverview, getErrorMessage } from "@/lib/api";
import { asArray, firstNumber, formatInr, statusTone } from "@/lib/data";
import type { ProviderInfo, VideoJob } from "@/lib/types";
import { useSettingsStore } from "@/store/settings";

function SummaryCard({
  label,
  value,
  helper,
  icon: Icon
}: {
  label: string;
  value: string;
  helper: string;
  icon: typeof WalletCards;
}) {
  return (
    <Card>
      <CardContent className="pt-6">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-sm font-medium text-slate-500">{label}</p>
            <p className="mt-2 text-3xl font-semibold tracking-tight text-slate-900">{value}</p>
            <p className="mt-2 text-sm leading-5 text-slate-400">{helper}</p>
          </div>
          <div className="rounded-2xl bg-emerald-50 p-3 text-emerald-600">
            <Icon className="h-6 w-6" />
          </div>
        </div>
      </CardContent>
    </Card>
  );
}

export default function ProvidersPage() {
  const dailyBudgetInr = useSettingsStore((state) => state.dailyBudgetInr);
  const overviewQuery = useQuery({
    queryKey: ["dashboard", "overview"],
    queryFn: fetchOverview
  });

  if (overviewQuery.isPending) return <PageSkeleton />;
  if (overviewQuery.isError) {
    return (
      <>
        <PageHeader title="Providers & Costs" description="Provider status and the cost guard at a glance." />
        <ErrorState message={getErrorMessage(overviewQuery.error)} onRetry={() => overviewQuery.refetch()} />
      </>
    );
  }

  const overview = overviewQuery.data;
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
  const serverBudget = firstNumber(overview, ["dailyBudgetInr", "budgetInr", "budget"]);
  const displayedBudget = serverBudget ?? dailyBudgetInr;
  const jobs = asArray<VideoJob>(overview, ["recentJobs", "jobs", "latestJobs"]);
  const providers = asArray<ProviderInfo>(overview, ["providers"]);
  const totalJobCost = jobs.reduce((sum, job) => sum + (job.estimatedCostInr ?? 0), 0);
  const totalJobCredits = jobs.reduce((sum, job) => sum + (job.flowCreditsUsed ?? 0), 0);
  const freeQuota = overview.freeQuotaRemaining ?? {};

  return (
    <>
      <PageHeader
        title="Providers & Costs"
        description="The dashboard overview is the source for today's recorded cost, Flow credits, provider information, and per-job totals."
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5">
        <SummaryCard
          label="Today's cost"
          value={formatInr(todayCost)}
          helper="All agent runs recorded today"
          icon={CircleDollarSign}
        />
        <SummaryCard
          label="Flow credits"
          value={flowCredits === undefined ? "—" : String(flowCredits)}
          helper="10 credits per manual Flow clip"
          icon={Coins}
        />
        <SummaryCard
          label="Budget display"
          value={displayedBudget ? formatInr(displayedBudget) : "Free-only"}
          helper={serverBudget !== undefined ? "Returned by the backend overview" : "Client display value from Settings; the backend guard is authoritative"}
          icon={Gauge}
        />
        <SummaryCard
          label="Recent jobs total"
          value={formatInr(totalJobCost)}
          helper={`${totalJobCredits} Flow credits across the returned jobs`}
          icon={WalletCards}
        />
        <SummaryCard
          label="Quota-tracked providers"
          value={String(Object.keys(freeQuota).length)}
          helper="Provider-specific estimates; not live balances"
          icon={Gauge}
        />
      </div>

      {Object.keys(freeQuota).length ? (
        <>
          <div className="mt-5 grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
            {Object.entries(freeQuota).map(([provider, remaining]) => (
              <Card key={provider}>
                <CardContent className="pt-5">
                  <p className="text-sm font-medium capitalize text-slate-500">{provider}</p>
                  <p className="mt-1 text-2xl font-semibold text-slate-900">
                    {remaining === 2147483647 ? "Unlimited" : remaining}
                  </p>
                </CardContent>
              </Card>
            ))}
          </div>
          <p className="mt-3 text-sm text-slate-500">
            Local estimated units reset on the app&apos;s rolling 24-hour window. Provider quotas are separate and do not combine; actual balances and reset schedules are provider-controlled.
          </p>
        </>
      ) : null}

      {providers.length ? (
        <div className="mt-5 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {providers.map((provider, index) => {
            const name = provider.name ?? provider.provider ?? `Provider ${index + 1}`;
            const health = provider.health ?? provider.status ?? (provider.available === false ? "UNAVAILABLE" : "AVAILABLE");
            return (
              <Card key={`${name}-${index}`}>
                <CardHeader>
                  <div className="flex items-start justify-between gap-3">
                    <CardTitle>{name}</CardTitle>
                    <Badge tone={statusTone(health)}>{health}</Badge>
                  </div>
                  <CardDescription>{provider.model ?? "Model not reported"}</CardDescription>
                </CardHeader>
                <CardContent className="flex gap-6 text-sm">
                  <span className="text-slate-500">Calls: <strong className="text-slate-800">{provider.calls ?? "—"}</strong></span>
                  <span className="text-slate-500">Cost: <strong className="text-slate-800">{formatInr(provider.costInr)}</strong></span>
                </CardContent>
              </Card>
            );
          })}
        </div>
      ) : null}

      <Card className="mt-5">
        <CardHeader>
          <CardTitle>Per-job cost</CardTitle>
          <CardDescription>Estimated rupee cost and Flow credits stored on each returned job.</CardDescription>
        </CardHeader>
        <CardContent>
          {jobs.length ? (
            <JobsTable jobs={jobs} />
          ) : (
            <EmptyState title="No job costs yet" description="Costs will appear after the backend returns jobs in the overview." />
          )}
        </CardContent>
      </Card>
    </>
  );
}
