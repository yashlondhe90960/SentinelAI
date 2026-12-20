"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { apiFetch } from "@/lib/api";
import type { Anomaly, DiagnosisSummary, EvaluationRun, ServiceNode } from "@/lib/types";

export default function OverviewDashboardPage() {
  const [services, setServices] = useState<ServiceNode[]>([]);
  const [anomalies, setAnomalies] = useState<Anomaly[]>([]);
  const [diagnoses, setDiagnoses] = useState<DiagnosisSummary[]>([]);
  const [runs, setRuns] = useState<EvaluationRun[]>([]);
  const [evalSummary, setEvalSummary] = useState<{ aggregates?: Record<string, number> }>({});
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    Promise.allSettled([
      apiFetch<ServiceNode[]>("/api/v1/services"),
      apiFetch<Anomaly[]>("/api/v1/anomalies"),
      apiFetch<DiagnosisSummary[]>("/api/v1/diagnoses"),
      apiFetch<EvaluationRun[]>("/api/v1/evaluations/runs"),
      apiFetch<{ aggregates?: Record<string, number> }>("/api/v1/evaluations/summary"),
    ]).then(([s, a, d, r, es]) => {
      if (s.status === "fulfilled") setServices(s.value);
      if (a.status === "fulfilled") setAnomalies(a.value);
      if (d.status === "fulfilled") setDiagnoses(d.value);
      if (r.status === "fulfilled") setRuns(r.value);
      if (es.status === "fulfilled") setEvalSummary(es.value);
      if (s.status === "rejected" && a.status === "rejected") {
        setError("Backend APIs unreachable or authentication required. Sign in or start backend services.");
      }
    });
  }, []);

  const healthyCount = services.filter((s) => s.healthStatus === "HEALTHY").length;
  const degradedCount = services.filter((s) => s.healthStatus !== "HEALTHY").length;
  const activeAnomalies = anomalies.filter((a) => a.lifecycleStatus !== "RESOLVED");
  const agg = evalSummary.aggregates || {};

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-zinc-800 pb-5">
        <div>
          <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Overview</p>
          <h1 className="mt-1 text-2xl font-semibold text-zinc-50">System &amp; AI Reliability</h1>
        </div>
        <div className="flex gap-2">
          <Link href="/topology" className="rounded-md border border-zinc-800 bg-surface px-3 py-1.5 text-xs text-zinc-300 hover:bg-zinc-900">
            View Topology
          </Link>
          <Link href="/evaluations/datasets" className="rounded-md bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500">
            Run Evaluation
          </Link>
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 px-4 py-3 text-xs text-amber-200">
          {error}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <KpiCard label="Registered Services" value={String(services.length)} />
        <KpiCard label="Healthy" value={String(healthyCount)} accent="text-emerald-400" />
        <KpiCard label="Degraded / Down" value={String(degradedCount)} accent={degradedCount > 0 ? "text-red-400" : "text-zinc-200"} />
        <KpiCard label="Active Anomalies" value={String(activeAnomalies.length)} accent={activeAnomalies.length > 0 ? "text-amber-400" : "text-zinc-200"} />
        <KpiCard
          label="Avg Grounding Score"
          value={agg.avgGroundingScore != null ? `${(agg.avgGroundingScore * 100).toFixed(1)}%` : "—"}
          accent="text-blue-400"
        />
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-sm font-medium text-zinc-200">Recent AI Diagnoses</h2>
            <Link href="/anomalies" className="text-xs text-blue-400 hover:underline">All anomalies</Link>
          </div>
          {diagnoses.length === 0 ? (
            <p className="text-xs text-zinc-500">No AI diagnoses recorded yet.</p>
          ) : (
            <div className="space-y-3">
              {diagnoses.slice(0, 5).map((d) => (
                <Link key={d.id} href={`/diagnoses/${d.id}`} className="block rounded-md border border-zinc-800/80 bg-obsidian p-3 hover:border-zinc-700">
                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs text-blue-300">{d.primaryService}</span>
                    <span className="rounded bg-zinc-900 px-2 py-0.5 font-mono text-[10px] text-amber-300">{d.severity}</span>
                  </div>
                  <p className="mt-1 line-clamp-2 text-xs text-zinc-300">{d.summary}</p>
                </Link>
              ))}
            </div>
          )}
        </section>

        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-sm font-medium text-zinc-200">Recent Evaluation Runs</h2>
            <Link href="/evaluations" className="text-xs text-blue-400 hover:underline">Eval dashboard</Link>
          </div>
          {runs.length === 0 ? (
            <p className="text-xs text-zinc-500">No evaluation runs yet.</p>
          ) : (
            <div className="space-y-3">
              {runs.slice(0, 5).map((r) => (
                <Link key={r.id} href={`/evaluations/runs/${r.id}`} className="flex items-center justify-between rounded-md border border-zinc-800/80 bg-obsidian p-3 hover:border-zinc-700">
                  <div>
                    <p className="font-mono text-xs text-zinc-200">{r.targetModel} · {r.diagnosisPromptVersion}</p>
                    <p className="text-[11px] text-zinc-500">{r.runMode} · {r.status}</p>
                  </div>
                  {r.regressionDetected ? (
                    <span className="rounded bg-red-500/15 px-2 py-0.5 font-mono text-[10px] text-red-300">REGRESSION</span>
                  ) : (
                    <span className="rounded bg-emerald-500/15 px-2 py-0.5 font-mono text-[10px] text-emerald-300">PASS</span>
                  )}
                </Link>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}

function KpiCard({ label, value, accent = "text-zinc-100" }: { label: string; value: string; accent?: string }) {
  return (
    <div className="rounded-lg border border-zinc-800 bg-surface p-4">
      <p className="text-xs text-zinc-400">{label}</p>
      <p className={`mt-2 font-mono text-2xl font-semibold ${accent}`}>{value}</p>
    </div>
  );
}
