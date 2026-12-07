import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from "@/components/ui/table";
import { displayStatus, formatInr, getJobId, statusTone } from "@/lib/data";
import type { VideoJob } from "@/lib/types";

export function JobsTable({ jobs }: { jobs: VideoJob[] }) {
  return (
    <Table>
      <TableHeader>
        <TableRow>
          <TableHead>Video</TableHead>
          <TableHead>Status</TableHead>
          <TableHead className="hidden md:table-cell">Cost</TableHead>
          <TableHead className="hidden sm:table-cell">Flow credits</TableHead>
          <TableHead className="text-right">Open</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {jobs.map((job, index) => {
          const id = getJobId(job);
          return (
            <TableRow key={id || `${job.topic ?? "job"}-${index}`}>
              <TableCell>
                <div className="max-w-[240px]">
                  <p className="truncate font-medium text-slate-800">
                    {job.title || job.topic || "Untitled job"}
                  </p>
                  {job.title && job.topic ? (
                    <p className="mt-0.5 truncate text-xs text-slate-400">{job.topic}</p>
                  ) : null}
                </div>
              </TableCell>
              <TableCell>
                <Badge tone={statusTone(job.status)}>{displayStatus(job.status)}</Badge>
              </TableCell>
              <TableCell className="hidden md:table-cell">{formatInr(job.estimatedCostInr)}</TableCell>
              <TableCell className="hidden sm:table-cell">{job.flowCreditsUsed ?? "—"}</TableCell>
              <TableCell className="text-right">
                {id ? (
                  <Link
                    href={`/workflows?jobId=${encodeURIComponent(id)}`}
                    className="font-medium text-blue-600 hover:text-blue-700"
                  >
                    View
                  </Link>
                ) : (
                  <span className="text-slate-400">—</span>
                )}
              </TableCell>
            </TableRow>
          );
        })}
      </TableBody>
    </Table>
  );
}
