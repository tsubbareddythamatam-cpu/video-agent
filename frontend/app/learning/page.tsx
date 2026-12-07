"use client";

import { useQuery } from "@tanstack/react-query";
import { BookOpenCheck, Lightbulb } from "lucide-react";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { PageSkeleton } from "@/components/ui/skeleton";
import { fetchLearningRules, getErrorMessage } from "@/lib/api";
import { asArray } from "@/lib/data";
import type { LearningRule } from "@/lib/types";

function ruleParts(rule: LearningRule): {
  title: string;
  body: string;
  category?: string;
  evidence?: string;
  source?: string;
} {
  if (typeof rule === "string") {
    return { title: "Learned rule", body: rule };
  }
  return {
    title: rule.title ?? rule.rule ?? "Learned rule",
    body: rule.description ?? rule.text ?? (rule.title ? rule.rule ?? "" : ""),
    category: rule.category,
    evidence: rule.evidence,
    source: rule.source
  };
}

export default function LearningPage() {
  const rulesQuery = useQuery({
    queryKey: ["learning", "rules"],
    queryFn: fetchLearningRules
  });

  if (rulesQuery.isPending) return <PageSkeleton />;
  if (rulesQuery.isError) {
    return (
      <>
        <PageHeader title="Learning" description="Rules learned from production history and channel experience." />
        <ErrorState message={getErrorMessage(rulesQuery.error)} onRetry={() => rulesQuery.refetch()} />
      </>
    );
  }

  const rules = asArray<LearningRule>(rulesQuery.data, ["rules"]);

  return (
    <>
      <PageHeader
        title="Learning"
        description="A simple card view of the rules returned by the Learning agent. Human channel rules and data-backed lessons stay visible together."
      />
      {rules.length ? (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {rules.map((rule, index) => {
            const parts = ruleParts(rule);
            const human = (parts.source ?? parts.category ?? "").toUpperCase() === "HUMAN";
            return (
              <Card key={`${parts.title}-${index}`} className="flex flex-col">
                <CardHeader>
                  <div className="flex items-start justify-between gap-3">
                    <div className="rounded-2xl bg-amber-50 p-3 text-amber-600">
                      {human ? <BookOpenCheck className="h-6 w-6" /> : <Lightbulb className="h-6 w-6" />}
                    </div>
                    <div className="flex flex-wrap justify-end gap-2">
                      {parts.category ? <Badge tone="blue">{parts.category}</Badge> : null}
                      {parts.source ? <Badge tone={human ? "amber" : "slate"}>{parts.source}</Badge> : null}
                    </div>
                  </div>
                  <CardTitle className="break-words pt-2 leading-6">{parts.title}</CardTitle>
                </CardHeader>
                <CardContent className="flex flex-1 flex-col">
                  {parts.body && parts.body !== parts.title ? (
                    <p className="whitespace-pre-wrap break-words text-sm leading-6 text-slate-600">{parts.body}</p>
                  ) : null}
                  {parts.evidence ? (
                    <p className="mt-4 rounded-2xl bg-slate-50 px-3 py-2 text-xs leading-5 text-slate-500">
                      Evidence: {parts.evidence}
                    </p>
                  ) : null}
                </CardContent>
              </Card>
            );
          })}
        </div>
      ) : (
        <EmptyState
          title="No learning rules yet"
          description="Rules will appear after the Learning agent has production, cost, QC, and analytics history to analyse."
        />
      )}
    </>
  );
}
