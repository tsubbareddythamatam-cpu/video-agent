"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ExternalLink, Save } from "lucide-react";
import { useEffect, useState } from "react";
import { PageHeader } from "@/components/layout/PageHeader";
import { EmptyState, ErrorState } from "@/components/layout/States";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from "@/components/ui/table";
import { PageSkeleton } from "@/components/ui/skeleton";
import {
  fetchAnalyticsVideos,
  getErrorMessage,
  updateAnalyticsStats
} from "@/lib/api";
import { asArray, formatNumber } from "@/lib/data";
import type { AnalyticsVideo } from "@/lib/types";

function toNumber(value: string): number {
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : 0;
}

function AnalyticsRow({ video }: { video: AnalyticsVideo }) {
  const queryClient = useQueryClient();
  const [views, setViews] = useState(String(video.views ?? 0));
  const [likes, setLikes] = useState(String(video.likes ?? 0));
  const [comments, setComments] = useState(String(video.comments ?? 0));

  useEffect(() => {
    setViews(String(video.views ?? 0));
    setLikes(String(video.likes ?? 0));
    setComments(String(video.comments ?? 0));
  }, [video.views, video.likes, video.comments]);

  const saveMutation = useMutation({
    mutationFn: () =>
      updateAnalyticsStats(video.id, {
        views: toNumber(views),
        likes: toNumber(likes),
        comments: toNumber(comments)
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["analytics", "videos"] });
    }
  });

  const url = video.url ?? video.youtubeUrl ?? video.instagramUrl;

  return (
    <TableRow>
      <TableCell>
        <div className="max-w-[260px]">
          <p className="truncate font-medium text-slate-800">{video.title || "Untitled video"}</p>
          <div className="mt-1.5 flex flex-wrap items-center gap-2">
            {video.platform ? <Badge tone="violet">{video.platform}</Badge> : null}
            {url ? (
              <a
                href={url}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 text-xs font-medium text-blue-600"
              >
                Open <ExternalLink className="h-3.5 w-3.5" />
              </a>
            ) : null}
          </div>
          {video.publishedAt ? <p className="mt-1 text-xs text-slate-400">{video.publishedAt}</p> : null}
        </div>
      </TableCell>
      <TableCell>
        <Input
          type="number"
          min={0}
          value={views}
          onChange={(event) => setViews(event.target.value)}
          aria-label={`Views for ${video.title ?? video.id}`}
          className="w-28"
        />
        <p className="mt-1 text-xs text-slate-400">Saved: {formatNumber(video.views)}</p>
      </TableCell>
      <TableCell>
        <Input
          type="number"
          min={0}
          value={likes}
          onChange={(event) => setLikes(event.target.value)}
          aria-label={`Likes for ${video.title ?? video.id}`}
          className="w-24"
        />
      </TableCell>
      <TableCell>
        <Input
          type="number"
          min={0}
          value={comments}
          onChange={(event) => setComments(event.target.value)}
          aria-label={`Comments for ${video.title ?? video.id}`}
          className="w-24"
        />
      </TableCell>
      <TableCell className="text-right">
        <Button
          size="sm"
          variant="secondary"
          onClick={() => saveMutation.mutate()}
          disabled={saveMutation.isPending}
        >
          <Save className="h-4 w-4" />
          {saveMutation.isPending ? "Saving…" : saveMutation.isSuccess ? "Saved" : "Save"}
        </Button>
        {saveMutation.isError ? (
          <p className="mt-2 max-w-44 text-left text-xs leading-5 text-rose-600">
            {getErrorMessage(saveMutation.error)}
          </p>
        ) : null}
      </TableCell>
    </TableRow>
  );
}

export default function AnalyticsPage() {
  const videosQuery = useQuery({
    queryKey: ["analytics", "videos"],
    queryFn: fetchAnalyticsVideos
  });

  if (videosQuery.isPending) return <PageSkeleton cards={3} />;
  if (videosQuery.isError) {
    return (
      <>
        <PageHeader title="Analytics" description="Track published video performance and update its stats." />
        <ErrorState message={getErrorMessage(videosQuery.error)} onRetry={() => videosQuery.refetch()} />
      </>
    );
  }

  const videos = asArray<AnalyticsVideo>(videosQuery.data, ["videos"]);

  return (
    <>
      <PageHeader
        title="Analytics"
        description="Published videos returned by the backend. Edit views, likes, and comments, then save each row."
      />
      {videos.length ? (
        <div className="rounded-3xl border border-slate-200/80 bg-white shadow-card">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Video</TableHead>
                <TableHead>Views</TableHead>
                <TableHead>Likes</TableHead>
                <TableHead>Comments</TableHead>
                <TableHead className="text-right">Action</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {videos.map((video) => (
                <AnalyticsRow key={video.id} video={video} />
              ))}
            </TableBody>
          </Table>
        </div>
      ) : (
        <EmptyState
          title="No published videos tracked"
          description="After a video is recorded by the analytics endpoint, it will appear here for stat updates."
        />
      )}
    </>
  );
}
