"use client";

import { useQuery } from "@tanstack/react-query";
import { Bot } from "lucide-react";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { PageSkeleton } from "@/components/ui/skeleton";
import { fetchAgents, getErrorMessage } from "@/lib/api";
import { asArray, statusTone } from "@/lib/data";
import type { AgentInfo } from "@/lib/types";

function agentName(agent: AgentInfo): string {
  if (agent.name) return agent.name;
  if (agent.agentName) return agent.agentName;
  if (agent.className) return agent.className.split(".").pop() ?? agent.className;
  return "Unnamed agent";
}

function agentHealth(agent: AgentInfo): string {
  if (typeof agent.healthy === "boolean") return agent.healthy ? "HEALTHY" : "UNHEALTHY";
  if (typeof agent.enabled === "boolean" && !agent.enabled) return "DISABLED";
  return agent.health ?? agent.status ?? "UNKNOWN";
}

export default function AgentsPage() {
  const agentsQuery = useQuery({
    queryKey: ["dashboard", "agents"],
    queryFn: fetchAgents
  });

  if (agentsQuery.isPending) return <PageSkeleton />;
  if (agentsQuery.isError) {
    return (
      <>
        <PageHeader title="Agent Dashboard" description="Health and roles for every pipeline agent." />
        <ErrorState message={getErrorMessage(agentsQuery.error)} onRetry={() => agentsQuery.refetch()} />
      </>
    );
  }

  const agents = asArray<AgentInfo>(agentsQuery.data, ["agents"]);

  return (
    <>
      <PageHeader
        title="Agent Dashboard"
        description="Each card is an agent registered with the backend, with the latest health value returned by the dashboard API."
      />
      {agents.length ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {agents.map((agent, index) => {
            const health = agentHealth(agent);
            return (
              <Card key={`${agentName(agent)}-${index}`}>
                <CardHeader>
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex min-w-0 items-center gap-3">
                      <div className="rounded-2xl bg-violet-50 p-3 text-violet-600">
                        <Bot className="h-6 w-6" />
                      </div>
                      <CardTitle className="break-words leading-6">{agentName(agent)}</CardTitle>
                    </div>
                    <Badge tone={statusTone(health)}>{health}</Badge>
                  </div>
                </CardHeader>
                <CardContent>
                  <p className="text-sm leading-6 text-slate-500">
                    {agent.description ?? agent.role ?? "Pipeline agent"}
                  </p>
                  {agent.className ? (
                    <p className="mt-4 break-all rounded-2xl bg-slate-50 px-3 py-2 font-mono text-xs text-slate-500">
                      {agent.className}
                    </p>
                  ) : null}
                </CardContent>
              </Card>
            );
          })}
        </div>
      ) : (
        <EmptyState
          title="No agents returned"
          description="The backend is running, but its agent dashboard endpoint returned an empty list."
        />
      )}
    </>
  );
}
