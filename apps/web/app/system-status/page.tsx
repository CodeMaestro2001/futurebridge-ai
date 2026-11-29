import { notFound } from "next/navigation";
import { connection } from "next/server";
import { Suspense } from "react";

import { StatusDashboard } from "./status-dashboard";

export default function SystemStatusPage() {
  return (
    <Suspense fallback={<StatusPageLoading />}>
      <DevelopmentSystemStatus />
    </Suspense>
  );
}

async function DevelopmentSystemStatus() {
  await connection();
  if ((process.env.APP_ENV ?? "development") !== "development") {
    notFound();
  }
  return <StatusDashboard />;
}

function StatusPageLoading() {
  return (
    <main className="mx-auto min-h-screen w-full max-w-4xl px-6 py-16">
      <p className="text-zinc-600">Loading development system status…</p>
    </main>
  );
}
