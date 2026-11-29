"use client";

import { useCallback, useEffect, useState } from "react";

import type { DependencyStatus, SystemStatus } from "@/lib/system-status";

const LABELS: Array<[keyof SystemStatus["services"], string]> = [
  ["api", "Backend API"],
  ["applicationDatabase", "Application database"],
  ["aiService", "AI service"],
  ["knowledgeDatabase", "Knowledge database"],
];

export function StatusDashboard() {
  const [status, setStatus] = useState<SystemStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [lastSuccessfulCheck, setLastSuccessfulCheck] = useState<string | null>(null);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await fetch("/api/system/status", { cache: "no-store" });
      const body = (await response.json()) as SystemStatus;
      setStatus(body);
      if (response.ok && body.status === "UP") {
        setLastSuccessfulCheck(body.checkedAt);
      } else {
        setError("One or more required dependencies are unavailable.");
      }
    } catch {
      setStatus(null);
      setError("System status could not be retrieved.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    requestStatus()
      .then(({ response, body }) => {
        if (cancelled) return;
        setStatus(body);
        if (response.ok && body.status === "UP") {
          setLastSuccessfulCheck(body.checkedAt);
        } else {
          setError("One or more required dependencies are unavailable.");
        }
      })
      .catch(() => {
        if (!cancelled) setError("System status could not be retrieved.");
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <main className="mx-auto flex min-h-screen w-full max-w-4xl flex-col gap-8 px-6 py-16">
      <header className="flex flex-col gap-3">
        <p className="text-sm font-semibold uppercase tracking-[0.2em] text-blue-600">
          Development diagnostics
        </p>
        <h1 className="text-4xl font-semibold tracking-tight">FutureBridge system status</h1>
        <p className="text-zinc-600">
          Live checks from the frontend through the API, AI service, and both databases.
        </p>
      </header>

      {error ? (
        <div role="alert" className="rounded-xl border border-red-300 bg-red-50 p-4 text-red-800">
          {error}
        </div>
      ) : null}

      <section className="grid gap-4 sm:grid-cols-2">
        <StatusCard label="Frontend" value="UP" />
        {LABELS.map(([key, label]) => (
          <StatusCard key={key} label={label} value={status?.services[key] ?? "UNKNOWN"} />
        ))}
      </section>

      <footer className="flex flex-col gap-3 border-t border-zinc-200 pt-6 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-sm text-zinc-600">
          Last successful check: {lastSuccessfulCheck ? new Date(lastSuccessfulCheck).toLocaleString() : "None"}
        </p>
        <button
          type="button"
          onClick={() => void refresh()}
          disabled={loading}
          className="rounded-lg bg-zinc-900 px-5 py-3 font-medium text-white disabled:cursor-wait disabled:opacity-60"
        >
          {loading ? "Checking…" : "Refresh status"}
        </button>
      </footer>
    </main>
  );
}

function StatusCard({ label, value }: { label: string; value: DependencyStatus }) {
  const color = value === "UP" ? "text-emerald-700" : value === "DOWN" ? "text-red-700" : "text-amber-700";
  return (
    <article className="rounded-xl border border-zinc-200 bg-white p-5 shadow-sm">
      <p className="text-sm text-zinc-500">{label}</p>
      <p className={`mt-2 text-2xl font-semibold ${color}`}>{value}</p>
    </article>
  );
}

async function requestStatus(): Promise<{ response: Response; body: SystemStatus }> {
  const response = await fetch("/api/system/status", { cache: "no-store" });
  return { response, body: (await response.json()) as SystemStatus };
}
