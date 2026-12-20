"use client";

import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import Link from "next/link";
import { apiFetch } from "@/lib/api";
import type { Anomaly, DependencyEdge, LogRecord } from "@/lib/types";

export default function ServiceDetailPage() {
  const params = useParams<{ serviceName: string }>();
  const serviceName = decodeURIComponent(params.serviceName);

  const [deps, setDeps] = useState<DependencyEdge[]>([]);
  const [anomalies, setAnomalies] = useState<Anomaly[]>([]);
  const [logs, setLogs] = useState<LogRecord[]>([]);

  useEffect(() => {
    Promise.allSettled([
      apiFetch<DependencyEdge[]>(`/api/v1/services/${encodeURIComponent(serviceName)}/dependencies`),
      apiFetch<Anomaly[]>(`/api/v1/anomalies?serviceName=${encodeURIComponent(serviceName)}`),
      apiFetch<{ content: LogRecord[] }>(`/api/v1/telemetry/logs?serviceName=${encodeURIComponent(serviceName)}&size=20`),
    ]).then(([d, a, l]) => {
      if (d.status === "fulfilled") setDeps(d.value);
      if (a.status === "fulfilled") setAnomalies(a.value);
      if (l.status === "fulfilled") setLogs(l.value.content || []);
    });
  }, [serviceName]);

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs text-blue-400">SERVICE DETAILS</p>
        <h1 className="mt-1 font-mono text-2xl font-semibold text-zinc-50">{serviceName}</h1>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Dependencies ({deps.length})</h2>
          <ul className="space-y-2 font-mono text-xs">
            {deps.map((e) => (
              <li key={e.id} className="rounded border border-zinc-800 bg-obsidian px-3 py-2 text-zinc-300">
                {e.sourceService} → {e.targetService} <span className="text-zinc-500">({e.dependencyType})</span>
              </li>
            ))}
            {deps.length === 0 && <li className="text-zinc-500">No recorded dependencies.</li>}
          </ul>
        </section>

        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Recent Anomalies ({anomalies.length})</h2>
          <div className="space-y-2">
            {anomalies.slice(0, 8).map((a) => (
              <Link key={a.id} href={`/anomalies/${a.id}`} className="flex items-center justify-between rounded border border-zinc-800 bg-obsidian px-3 py-2 text-xs hover:border-zinc-700">
                <span className="font-mono text-zinc-200">{a.anomalyType} · {a.metricName}</span>
                <span className="font-mono text-amber-300">{a.severity} ({a.lifecycleStatus})</span>
              </Link>
            ))}
            {anomalies.length === 0 && <p className="text-xs text-zinc-500">No anomalies detected.</p>}
          </div>
        </section>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Recent Logs</h2>
        <div className="space-y-1.5 font-mono text-xs">
          {logs.map((l) => (
            <div key={l.id} className="rounded border border-zinc-800/70 bg-obsidian px-3 py-2">
              <span className="mr-2 text-zinc-500">{l.eventTimestamp}</span>
              <span className={l.logLevel === "ERROR" || l.logLevel === "FATAL" ? "mr-2 text-red-400" : "mr-2 text-emerald-400"}>
                [{l.logLevel}]
              </span>
              <span className="text-zinc-200">{l.message}</span>
            </div>
          ))}
          {logs.length === 0 && <p className="text-zinc-500">No logs found.</p>}
        </div>
      </section>
    </div>
  );
}
