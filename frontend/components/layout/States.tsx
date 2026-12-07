import { AlertCircle, Inbox, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";

export function ErrorState({
  message,
  onRetry
}: {
  message: string;
  onRetry?: () => void;
}) {
  return (
    <Card className="border-rose-100 bg-rose-50/60 shadow-none">
      <CardContent className="flex flex-col items-start gap-4 pt-6 sm:flex-row sm:items-center">
        <div className="rounded-2xl bg-white p-3 text-rose-500 shadow-sm">
          <AlertCircle className="h-6 w-6" />
        </div>
        <div className="min-w-0 flex-1">
          <h2 className="font-semibold text-slate-800">Could not load this page</h2>
          <p className="mt-1 break-words text-sm leading-6 text-slate-500">{message}</p>
        </div>
        {onRetry ? (
          <Button variant="secondary" onClick={onRetry}>
            <RefreshCw className="h-4 w-4" /> Try again
          </Button>
        ) : null}
      </CardContent>
    </Card>
  );
}

export function EmptyState({
  title,
  description
}: {
  title: string;
  description: string;
}) {
  return (
    <Card className="border-dashed shadow-none">
      <CardContent className="flex flex-col items-center px-6 py-12 text-center">
        <div className="rounded-3xl bg-slate-50 p-4 text-slate-400">
          <Inbox className="h-8 w-8" />
        </div>
        <h2 className="mt-4 font-semibold text-slate-800">{title}</h2>
        <p className="mt-2 max-w-md text-sm leading-6 text-slate-500">{description}</p>
      </CardContent>
    </Card>
  );
}
