"use client";

import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import Link from "next/link";
import { apiFetch } from "@/lib/api";
import type { Anomaly, DiagnosisSummary } from "@/lib/types";

const LIFECYCLE = ["DETECTED", "INVESTIGATING", "DIAGNOSED", "RESOLVED"] as const;

export default function AnomalyDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [anomaly, setAnomaly] = useState<Anomaly | null>(null);
  const [diagnoses, setDiagnoses] = useState<DiagnosisSummary[]>([]);

  useEffect(() => {
    apiFetch<Anomaly>(`/api/v1/anomalies/${id}`).then(setAnomaly).catch(() => {});
    apiFetch<DiagnosisSummary[]>(`/api/v1/diagnoses/by-anomaly/${id}`).then(setDiagnoses).catch(() => {});
  }, [id]);

  async function transition(status: string) {
    const updated = await apiFetch<Anomaly>(`/api/v1/anomalies/${id}/status`, {
      method: "PATCH",
      body: JSON.stringify({ status }),
    });
    setAnomaly(updated);
  }

  if (!anomaly) {
    return <p className="text-sm text-zinc-400">Loading anomaly details...</p>;
  }

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs text-blue-400">ANOMALY DETAIL · {anomaly.id}</p>
        <h1 className="mt-1 font-mono text-2xl font-semibold text-zinc-50">
          {anomaly.serviceName} — {anomaly.anomalyType}
        </h1>
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <div className="rounded-lg border border-zinc-800 bg-surface p-4">
          <p className="text-xs text-zinc-400">Metric</p>
          <p className="mt-1 font-mono text-sm text-zinc-100">{anomaly.metricName}</p>
        </div>
        <div className="rounded-lg border border-zinc-800 bg-surface p-4">
          <p className="text-xs text-zinc-400">Observed / Baseline</p>
          <p className="mt-1 font-mono text-sm text-zinc-100">
            {anomaly.observedValue.toFixed(2)} / {anomaly.baselineValue != null ? anomaly.baselineValue.toFixed(2) : "—"}
          </p>
        </div>
        <div className="rounded-lg border border-zinc-800 bg-surface p-4">
          <p className="text-xs text-zinc-400">Severity</p>
          <p className="mt-1 font-mono text-sm text-amber-300">{anomaly.severity}</p>
        </div>
        <div className="rounded-lg border border-zinc-800 bg-surface p-4">
          <p className="text-xs text-zinc-400">Lifecycle Status</p>
          <p className="mt-1 font-mono text-sm text-emerald-400">{anomaly.lifecycleStatus}</p>
        </div>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Transition Lifecycle</h2>
        <div className="flex flex-wrap gap-2">
          {LIFECYCLE.map((st) => (
            <button
              key={st}
              onClick={() => transition(st)}
              className={`rounded-md border px-3 py-1.5 font-mono text-xs ${
                anomaly.lifecycleStatus === st
                  ? "border-blue-500 bg-blue-600/20 text-blue-300"
                  : "border-zinc-800 bg-obsidian text-zinc-400 hover:text-zinc-100"
              }`}
            >
              {st}
            </button>
          ))}
        </div>
      </section>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Linked AI Diagnoses ({diagnoses.length})</h2>
        {diagnoses.map((d) => (
          <Link key={d.id} href={`/diagnoses/${d.id}`} className="block rounded-md border border-zinc-800 bg-obsidian p-4 hover:border-zinc-700">
            <p className="font-mono text-xs text-blue-400">{d.id}</p>
            <p className="mt-1 text-sm text-zinc-200">{d.summary}</p>
          </Link>
        ))}
        {diagnoses.length === 0 && <p className="text-xs text-zinc-500">No AI diagnosis generated for this anomaly yet.</p>}
      </section>
    </div>
  );
}
