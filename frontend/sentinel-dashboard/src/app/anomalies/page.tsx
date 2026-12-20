"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { apiFetch } from "@/lib/api";
import type { Anomaly, CorrelationGroup } from "@/lib/types";

export default function AnomaliesPage() {
  const [anomalies, setAnomalies] = useState<Anomaly[]>([]);
  const [correlations, setCorrelations] = useState<CorrelationGroup[]>([]);

  useEffect(() => {
    Promise.allSettled([
      apiFetch<Anomaly[]>("/api/v1/anomalies"),
      apiFetch<CorrelationGroup[]>("/api/v1/anomalies/correlations"),
    ]).then(([a, c]) => {
      if (a.status === "fulfilled") setAnomalies(a.value);
      if (c.status === "fulfilled") setCorrelations(c.value);
    });
  }, []);

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Observability</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Anomaly &amp; Correlation Explorer</h1>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Detected Anomalies ({anomalies.length})</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-zinc-800 font-mono text-zinc-400">
              <tr>
                <th className="py-2 pr-4">Service</th>
                <th className="py-2 pr-4">Type</th>
                <th className="py-2 pr-4">Metric</th>
                <th className="py-2 pr-4">Observed</th>
                <th className="py-2 pr-4">Severity</th>
                <th className="py-2">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800/70">
              {anomalies.map((a) => (
                <tr key={a.id} className="hover:bg-zinc-900/50">
                  <td className="py-2.5 pr-4 font-mono">
                    <Link href={`/anomalies/${a.id}`} className="text-blue-400 hover:underline">{a.serviceName}</Link>
                  </td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-300">{a.anomalyType}</td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-400">{a.metricName}</td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-200">{a.observedValue.toFixed(2)}</td>
                  <td className="py-2.5 pr-4 font-mono text-amber-300">{a.severity}</td>
                  <td className="py-2.5 font-mono text-zinc-300">{a.lifecycleStatus}</td>
                </tr>
              ))}
              {anomalies.length === 0 && (
                <tr><td colSpan={6} className="py-6 text-center text-zinc-500">No anomalies detected yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Cross-Service Correlation Groups ({correlations.length})</h2>
        <div className="space-y-3">
          {correlations.map((g) => (
            <div key={g.id} className="rounded-md border border-zinc-800 bg-obsidian p-4">
              <div className="flex items-center justify-between">
                <span className="font-mono text-xs text-blue-300">Candidate Root: {g.candidateRootService}</span>
                <span className="font-mono text-xs text-emerald-400">Score: {(g.correlationScore * 100).toFixed(0)}%</span>
              </div>
              <p className="mt-1.5 text-xs text-zinc-300">{g.rationale}</p>
            </div>
          ))}
          {correlations.length === 0 && <p className="text-xs text-zinc-500">No correlation groups formed yet.</p>}
        </div>
      </section>
    </div>
  );
}
