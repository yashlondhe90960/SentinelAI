"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { apiFetch, safeJsonParse } from "@/lib/api";
import type { EvaluationRun } from "@/lib/types";
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid } from "recharts";

export default function EvaluationsDashboardPage() {
  const [runs, setRuns] = useState<EvaluationRun[]>([]);
  const [summary, setSummary] = useState<{ aggregates?: Record<string, number> }>({});

  useEffect(() => {
    Promise.allSettled([
      apiFetch<EvaluationRun[]>("/api/v1/evaluations/runs"),
      apiFetch<{ aggregates?: Record<string, number> }>("/api/v1/evaluations/summary"),
    ]).then(([r, s]) => {
      if (r.status === "fulfilled") setRuns(r.value);
      if (s.status === "fulfilled") setSummary(s.value);
    });
  }, []);

  const agg = summary.aggregates || {};
  const chartData = runs.slice(0, 8).reverse().map((r) => {
    const m = safeJsonParse<Record<string, number>>(r.aggregateMetricsJson, {});
    return {
      name: `${r.targetModel} (${r.diagnosisPromptVersion})`,
      grounding: Math.round((m.avgGroundingScore ?? 0) * 100),
      accuracy: Math.round((m.avgRootCauseAccuracy ?? 0) * 100),
      schema: Math.round((m.schemaValidityRate ?? 0) * 100),
    };
  });

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4 border-b border-zinc-800 pb-4">
        <div>
          <p className="font-mono text-xs uppercase tracking-widest text-blue-400">AI Quality &amp; Governance</p>
          <h1 className="mt-1 text-2xl font-semibold text-zinc-50">AI Evaluation Dashboard</h1>
        </div>
        <div className="flex gap-2">
          <Link href="/evaluations/datasets" className="rounded-md bg-blue-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-500">
            Manage Datasets &amp; Trigger Run
          </Link>
          <Link href="/evaluations/compare" className="rounded-md border border-zinc-800 bg-surface px-3 py-1.5 text-xs text-zinc-300 hover:bg-zinc-900">
            Compare Runs
          </Link>
        </div>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <MetricBox label="Root Cause Accuracy" value={pct(agg.avgRootCauseAccuracy)} accent="text-emerald-400" />
        <MetricBox label="Evidence Grounding" value={pct(agg.avgGroundingScore)} accent="text-blue-400" />
        <MetricBox label="Schema Validity" value={pct(agg.schemaValidityRate)} />
        <MetricBox label="Hallucination Rate" value={pct(agg.hallucinationRate)} accent="text-red-400" />
        <MetricBox label="LLM Judge Relevance" value={pct(agg.avgJudgeRelevance)} accent="text-amber-300" />
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-4 text-sm font-medium text-zinc-200">Evaluation Run Trends (%)</h2>
        <div className="h-64 w-full">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={chartData}>
              <CartesianGrid stroke="#27272a" strokeDasharray="3 3" />
              <XAxis dataKey="name" stroke="#71717a" fontSize={11} />
              <YAxis domain={[0, 100]} stroke="#71717a" fontSize={11} />
              <Tooltip contentStyle={{ backgroundColor: "#111114", borderColor: "#27272a", fontSize: 12 }} />
              <Bar dataKey="accuracy" name="Accuracy %" fill="#10b981" />
              <Bar dataKey="grounding" name="Grounding %" fill="#3b82f6" />
              <Bar dataKey="schema" name="Schema %" fill="#a1a1aa" />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </section>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Evaluation Run History ({runs.length})</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-zinc-800 font-mono text-zinc-400">
              <tr>
                <th className="py-2 pr-4">Run</th>
                <th className="py-2 pr-4">Mode</th>
                <th className="py-2 pr-4">Model</th>
                <th className="py-2 pr-4">Prompt</th>
                <th className="py-2 pr-4">Status</th>
                <th className="py-2">Regression</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800/70">
              {runs.map((r) => (
                <tr key={r.id} className="hover:bg-zinc-900/50">
                  <td className="py-2.5 pr-4 font-mono">
                    <Link href={`/evaluations/runs/${r.id}`} className="text-blue-400 hover:underline">
                      {r.id.slice(0, 8)}...
                    </Link>
                  </td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-300">{r.runMode}</td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-200">{r.targetModel}</td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-400">{r.diagnosisPromptVersion}</td>
                  <td className="py-2.5 pr-4 font-mono text-zinc-300">{r.status}</td>
                  <td className="py-2.5 font-mono">
                    {r.regressionDetected ? (
                      <span className="text-red-400">DETECTED</span>
                    ) : (
                      <span className="text-emerald-400">NONE</span>
                    )}
                  </td>
                </tr>
              ))}
              {runs.length === 0 && (
                <tr><td colSpan={6} className="py-6 text-center text-zinc-500">No evaluation runs recorded yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}

function pct(v?: number) {
  return v != null ? `${(v * 100).toFixed(1)}%` : "—";
}

function MetricBox({ label, value, accent = "text-zinc-100" }: { label: string; value: string; accent?: string }) {
  return (
    <div className="rounded-lg border border-zinc-800 bg-surface p-4">
      <p className="text-xs text-zinc-400">{label}</p>
      <p className={`mt-2 font-mono text-2xl font-semibold ${accent}`}>{value}</p>
    </div>
  );
}
