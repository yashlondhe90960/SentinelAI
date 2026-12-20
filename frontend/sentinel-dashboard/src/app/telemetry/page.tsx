"use client";

import { useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import type { LogRecord, MetricRecord, TraceRecord } from "@/lib/types";
import { ResponsiveContainer, LineChart, Line, XAxis, YAxis, Tooltip, CartesianGrid } from "recharts";

export default function TelemetryExplorerPage() {
  const [serviceName, setServiceName] = useState("");
  const [environment, setEnvironment] = useState("");
  const [logLevel, setLogLevel] = useState("");
  const [logs, setLogs] = useState<LogRecord[]>([]);
  const [metrics, setMetrics] = useState<MetricRecord[]>([]);
  const [traces, setTraces] = useState<TraceRecord[]>([]);

  function loadTelemetry() {
    const qs = new URLSearchParams();
    if (serviceName) qs.set("serviceName", serviceName);
    if (environment) qs.set("environment", environment);
    const logQs = new URLSearchParams(qs);
    if (logLevel) logQs.set("logLevel", logLevel);

    Promise.allSettled([
      apiFetch<{ content: LogRecord[] }>(`/api/v1/telemetry/logs?${logQs.toString()}&size=30`),
      apiFetch<{ content: MetricRecord[] }>(`/api/v1/telemetry/metrics?${qs.toString()}&size=60`),
      apiFetch<{ content: TraceRecord[] }>(`/api/v1/telemetry/traces?${qs.toString()}&size=30`),
    ]).then(([l, m, t]) => {
      if (l.status === "fulfilled") setLogs(l.value.content || []);
      if (m.status === "fulfilled") setMetrics(m.value.content || []);
      if (t.status === "fulfilled") setTraces(t.value.content || []);
    });
  }

  useEffect(() => {
    loadTelemetry();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const chartData = [...metrics].reverse().map((m) => ({
    time: new Date(m.eventTimestamp).toLocaleTimeString(),
    value: m.metricValue,
    metric: m.metricName,
  }));

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Telemetry</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Telemetry Explorer</h1>
      </div>

      <div className="flex flex-wrap gap-3 rounded-lg border border-zinc-800 bg-surface p-4">
        <input
          placeholder="Service (e.g. payment-service)"
          value={serviceName}
          onChange={(e) => setServiceName(e.target.value)}
          className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 text-xs text-zinc-100"
        />
        <input
          placeholder="Environment (e.g. prod)"
          value={environment}
          onChange={(e) => setEnvironment(e.target.value)}
          className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 text-xs text-zinc-100"
        />
        <select
          value={logLevel}
          onChange={(e) => setLogLevel(e.target.value)}
          className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 text-xs text-zinc-100"
        >
          <option value="">All Levels</option>
          <option value="INFO">INFO</option>
          <option value="WARN">WARN</option>
          <option value="ERROR">ERROR</option>
          <option value="FATAL">FATAL</option>
        </select>
        <button onClick={loadTelemetry} className="rounded-md bg-blue-600 px-4 py-1.5 text-xs font-medium text-white hover:bg-blue-500">
          Filter
        </button>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-4 text-sm font-medium text-zinc-200">Metrics Visualization ({metrics.length} points)</h2>
        <div className="h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={chartData}>
              <CartesianGrid stroke="#27272a" strokeDasharray="3 3" />
              <XAxis dataKey="time" stroke="#71717a" fontSize={11} />
              <YAxis stroke="#71717a" fontSize={11} />
              <Tooltip contentStyle={{ backgroundColor: "#111114", borderColor: "#27272a", fontSize: 12 }} />
              <Line type="monotone" dataKey="value" stroke="#3b82f6" strokeWidth={2} dot={false} />
            </LineChart>
          </ResponsiveContainer>
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Logs ({logs.length})</h2>
          <div className="max-h-80 space-y-1.5 overflow-y-auto font-mono text-xs">
            {logs.map((l) => (
              <div key={l.id} className="rounded border border-zinc-800/70 bg-obsidian p-2">
                <span className="mr-2 text-blue-400">{l.serviceName}</span>
                <span className={l.logLevel === "ERROR" || l.logLevel === "FATAL" ? "mr-2 text-red-400" : "mr-2 text-zinc-400"}>
                  [{l.logLevel}]
                </span>
                <span className="text-zinc-200">{l.message}</span>
              </div>
            ))}
            {logs.length === 0 && <p className="text-zinc-500">No logs matching filter.</p>}
          </div>
        </section>

        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Distributed Traces ({traces.length})</h2>
          <div className="max-h-80 space-y-1.5 overflow-y-auto font-mono text-xs">
            {traces.map((t) => (
              <div key={t.id} className="flex items-center justify-between rounded border border-zinc-800/70 bg-obsidian p-2">
                <div className="min-w-0">
                  <p className="truncate text-zinc-200">{t.serviceName} · {t.operationName}</p>
                  <p className="text-[10px] text-zinc-500">traceId={t.traceId}</p>
                </div>
                <div className="text-right">
                  <p className="text-zinc-300">{t.durationMs}ms</p>
                  <p className={t.status === "OK" ? "text-emerald-400" : "text-red-400"}>{t.status}</p>
                </div>
              </div>
            ))}
            {traces.length === 0 && <p className="text-zinc-500">No traces matching filter.</p>}
          </div>
        </section>
      </div>
    </div>
  );
}
