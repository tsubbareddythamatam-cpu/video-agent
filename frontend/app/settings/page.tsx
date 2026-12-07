"use client";

import { RotateCcw, Save } from "lucide-react";
import { useEffect, useState, type FormEvent } from "react";
import { PageHeader } from "@/components/layout/PageHeader";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { DEFAULT_API_URL, useSettingsStore } from "@/store/settings";

export default function SettingsPage() {
  const storedApiBaseUrl = useSettingsStore((state) => state.apiBaseUrl);
  const storedBudget = useSettingsStore((state) => state.dailyBudgetInr);
  const setApiBaseUrl = useSettingsStore((state) => state.setApiBaseUrl);
  const setDailyBudgetInr = useSettingsStore((state) => state.setDailyBudgetInr);
  const resetSettings = useSettingsStore((state) => state.resetSettings);

  const [apiBaseUrl, setLocalApiBaseUrl] = useState(storedApiBaseUrl);
  const [dailyBudgetInr, setLocalDailyBudgetInr] = useState(String(storedBudget));
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    setLocalApiBaseUrl(storedApiBaseUrl);
    setLocalDailyBudgetInr(String(storedBudget));
  }, [storedApiBaseUrl, storedBudget]);

  function handleSave(event: FormEvent) {
    event.preventDefault();
    const trimmedUrl = apiBaseUrl.trim().replace(/\/$/, "");
    const budget = Number(dailyBudgetInr);

    try {
      const parsed = new URL(trimmedUrl);
      if (!['http:', 'https:'].includes(parsed.protocol)) throw new Error();
    } catch {
      setError("Please enter a valid API URL, including http:// or https://.");
      setSaved(false);
      return;
    }
    if (!Number.isFinite(budget) || budget < 0) {
      setError("Budget must be zero or a positive number.");
      setSaved(false);
      return;
    }

    setApiBaseUrl(trimmedUrl);
    setDailyBudgetInr(budget);
    setError("");
    setSaved(true);
  }

  function handleReset() {
    resetSettings();
    setLocalApiBaseUrl(DEFAULT_API_URL);
    setLocalDailyBudgetInr("0");
    setError("");
    setSaved(false);
  }

  return (
    <>
      <PageHeader
        title="Settings"
        description="Client-side dashboard configuration. These values are saved only in this browser."
      />

      <div className="grid gap-5 xl:grid-cols-[minmax(0,1.2fr)_minmax(300px,0.8fr)]">
        <Card>
          <CardHeader>
            <CardTitle>API connection</CardTitle>
            <CardDescription>
              Used by every dashboard request. The build-time default is NEXT_PUBLIC_API_URL or http://localhost:8080.
            </CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSave} className="space-y-5" noValidate>
              <label className="block">
                <span className="mb-2 block text-sm font-medium text-slate-700">API base URL</span>
                <Input
                  value={apiBaseUrl}
                  onChange={(event) => {
                    setLocalApiBaseUrl(event.target.value);
                    setSaved(false);
                  }}
                  placeholder="http://localhost:8080"
                  inputMode="url"
                />
              </label>

              <label className="block">
                <span className="mb-2 block text-sm font-medium text-slate-700">
                  Daily budget display (₹)
                </span>
                <Input
                  type="number"
                  min={0}
                  step="0.01"
                  value={dailyBudgetInr}
                  onChange={(event) => {
                    setLocalDailyBudgetInr(event.target.value);
                    setSaved(false);
                  }}
                  placeholder="0"
                />
                <span className="mt-2 block text-xs leading-5 text-slate-400">
                  This is a dashboard display value. The backend's VIDEO_AGENT_DAILY_BUDGET_INR setting remains the real budget guard.
                </span>
              </label>

              {error ? <p className="rounded-2xl bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</p> : null}
              {saved ? <p className="rounded-2xl bg-emerald-50 px-4 py-3 text-sm text-emerald-700">Settings saved in this browser.</p> : null}

              <div className="flex flex-col gap-3 sm:flex-row">
                <Button type="submit">
                  <Save className="h-4 w-4" /> Save settings
                </Button>
                <Button type="button" variant="secondary" onClick={handleReset}>
                  <RotateCcw className="h-4 w-4" /> Reset defaults
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Current values</CardTitle>
            <CardDescription>What the dashboard is using now.</CardDescription>
          </CardHeader>
          <CardContent className="space-y-3 text-sm">
            <div className="rounded-2xl bg-slate-50 p-4">
              <p className="text-slate-500">API base URL</p>
              <p className="mt-1 break-all font-medium text-slate-800">{storedApiBaseUrl}</p>
            </div>
            <div className="rounded-2xl bg-slate-50 p-4">
              <p className="text-slate-500">Budget display</p>
              <p className="mt-1 font-medium text-slate-800">
                {storedBudget > 0 ? `₹${storedBudget.toLocaleString("en-IN")}` : "₹0 — free-only display"}
              </p>
            </div>
            <p className="leading-6 text-slate-500">
              If the backend runs on another computer, replace localhost with that computer's LAN address and make sure its CORS settings allow this dashboard origin.
            </p>
          </CardContent>
        </Card>
      </div>
    </>
  );
}
