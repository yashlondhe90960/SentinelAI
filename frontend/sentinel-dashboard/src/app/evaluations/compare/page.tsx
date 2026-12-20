"use client";

import { useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";
import type { EvaluationRun, RunComparison } from "@/lib/types";
import { ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid } from "recharts";

export default function CompareRunsPage() {
  const [runs, setRuns] = useState<EvaluationRun[]>([]);
  const [runA, setRunA] = useState("");
  const [runB, setRunB] = useState("");
  const [comparison, setComparison] = useState<RunComparison | null>(null);

  useEffect(() => {
    apiFetch<EvaluationRun[]>("/api/v1/evaluations/runs")
      .then((list) => {
        setRuns(list);
        if (list.length >= 2) {
          setRunA(list[1].id);
          setRunB(list[0].id);
        }
      })
      .catch(() => {});
  }, []);

  async function runCompare() {
    if (!runA || !runB) return;
    const data = await apiFetch<RunComparison>(`/api/v1/evaluations/compare?runA=${runA}&runB=${runB}`);
    setComparison(data);
  }

  const chartData = comparison
    ? Object.keys(comparison.deltasBMinusA)
        .filter((k) => !k.includes("Latency") && !k.includes("total"))
        .map((k) => ({
          metric: k,
          runA: Math.round((comparison.metricsA[k] ?? 0) * 100),
          runB: Math.round((comparison.metricsB[k] ?? 0) * 100),
        }))
    : [];

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Experimentation</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Model &amp; Prompt Comparison</h1>
      </div>

      <div className="flex flex-wrap items-end gap-3 rounded-lg border border-zinc-800 bg-surface p-4">
        <div>
          <label className="mb-1 block text-xs text-zinc-400">Baseline Run (A)</label>
          <select value={runA} onChange={(e) => setRunA(e.target.value)} className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 font-mono text-xs text-zinc-100">
            <option value="">Select Run A</option>
            {runs.map((r) => (
              <option key={r.id} value={r.id}>{r.id.slice(0, 8)} · {r.targetModel} ({r.diagnosisPromptVersion})</option>
            ))}
          </select>
        </div>
        <div>
          <label className="mb-1 block text-xs text-zinc-400">Candidate Run (B)</label>
          <select value={runB} onChange={(e) => setRunB(e.target.value)} className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 font-mono text-xs text-zinc-100">
            <option value="">Select Run B</option>
            {runs.map((r) => (
              <option key={r.id} value={r.id}>{r.id.slice(0, 8)} · {r.targetModel} ({r.diagnosisPromptVersion})</option>
            ))}
          </select>
        </div>
        <button onClick={runCompare} className="rounded-md bg-blue-600 px-4 py-1.5 text-xs font-medium text-white hover:bg-blue-500">
          Compare
        </button>
      </div>

      {comparison && (
        <>
          <section className="rounded-lg border border-zinc-800 bg-surface p-5">
            <h2 className="mb-4 text-sm font-medium text-zinc-200">Side-by-Side Comparison (%)</h2>
            <div className="h-64 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={chartData}>
                  <CartesianGrid stroke="#27272a" strokeDasharray="3 3" />
                  <XAxis dataKey="metric" stroke="#71717a" fontSize={11} />
                  <YAxis domain={[0, 100]} stroke="#71717a" fontSize={11} />
                  <Tooltip contentStyle={{ backgroundColor: "#111114", borderColor: "#27272a", fontSize: 12 }} />
                  <Bar dataKey="runA" name={`A: ${comparison.modelA}`} fill="#71717a" />
                  <Bar dataKey="runB" name={`B: ${comparison.modelB}`} fill="#3b82f6" />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </section>

          <section className="rounded-lg border border-zinc-800 bg-surface p-5">
            <h2 className="mb-3 text-sm font-medium text-zinc-200">Metric Deltas (B − A)</h2>
            <table className="w-full text-left font-mono text-xs">
              <thead className="border-b border-zinc-800 text-zinc-400">
                <tr>
                  <th className="py-2 pr-4">Metric</th>
                  <th className="py-2 pr-4">Run A</th>
                  <th className="py-2 pr-4">Run B</th>
                  <th className="py-2">Delta</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-800/70">
                {Object.entries(comparison.deltasBMinusA).map(([k, delta]) => (
                  <tr key={k}>
                    <td className="py-2 pr-4 text-zinc-200">{k}</td>
                    <td className="py-2 pr-4 text-zinc-400">{comparison.metricsA[k]}</td>
                    <td className="py-2 pr-4 text-zinc-200">{comparison.metricsB[k]}</td>
                    <td className={`py-2 ${delta >= 0 ? "text-emerald-400" : "text-red-400"}`}>
                      {delta >= 0 ? `+${delta}` : delta}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        </>
      )}
    </div>
  );
}
