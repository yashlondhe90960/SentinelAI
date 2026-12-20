"use client";

import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { apiFetch, safeJsonParse } from "@/lib/api";
import type { EvaluationResult, EvaluationRun } from "@/lib/types";

export default function EvaluationRunDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [run, setRun] = useState<EvaluationRun | null>(null);
  const [results, setResults] = useState<EvaluationResult[]>([]);

  useEffect(() => {
    apiFetch<EvaluationRun>(`/api/v1/evaluations/runs/${id}`).then(setRun).catch(() => {});
    apiFetch<EvaluationResult[]>(`/api/v1/evaluations/runs/${id}/results`).then(setResults).catch(() => {});
  }, [id]);

  if (!run) {
    return <p className="text-sm text-zinc-400">Loading evaluation experiment...</p>;
  }

  const agg = safeJsonParse<Record<string, number>>(run.aggregateMetricsJson, {});
  const regressions = safeJsonParse<string[]>(run.regressionReportJson, []);

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs text-blue-400">EVALUATION RUN · {run.id}</p>
        <h1 className="mt-1 font-mono text-2xl font-semibold text-zinc-50">
          {run.targetModel} · {run.diagnosisPromptVersion} ({run.status})
        </h1>
      </div>

      {run.regressionDetected && (
        <div className="rounded-md border border-red-500/40 bg-red-500/10 p-4 text-xs text-red-200">
          <p className="font-semibold">Regressions Detected:</p>
          <ul className="mt-1 list-disc pl-5">
            {regressions.map((r, i) => <li key={i}>{r}</li>)}
          </ul>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-4">
        {Object.entries(agg).map(([k, v]) => (
          <div key={k} className="rounded-lg border border-zinc-800 bg-surface p-4">
            <p className="font-mono text-[11px] text-zinc-400">{k}</p>
            <p className="mt-1 font-mono text-lg text-zinc-100">{typeof v === "number" ? v.toFixed(3) : String(v)}</p>
          </div>
        ))}
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Case-Level Results ({results.length})</h2>
        <div className="overflow-x-auto">
          <table className="w-full text-left font-mono text-xs">
            <thead className="border-b border-zinc-800 text-zinc-400">
              <tr>
                <th className="py-2 pr-3">Scenario</th>
                <th className="py-2 pr-3">Schema</th>
                <th className="py-2 pr-3">Accuracy</th>
                <th className="py-2 pr-3">Grounding</th>
                <th className="py-2 pr-3">Halluc.</th>
                <th className="py-2 pr-3">Judge Rel.</th>
                <th className="py-2">Latency</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-800/70">
              {results.map((r) => (
                <tr key={r.id}>
                  <td className="py-2.5 pr-3 text-blue-300">{r.scenarioCode || "ONLINE"}</td>
                  <td className={`py-2.5 pr-3 ${r.schemaValid ? "text-emerald-400" : "text-red-400"}`}>
                    {r.schemaValid ? "VALID" : "INVALID"}
                  </td>
                  <td className="py-2.5 pr-3 text-zinc-200">
                    {r.rootCauseAccuracy != null ? `${(r.rootCauseAccuracy * 100).toFixed(0)}%` : "N/A"}
                  </td>
                  <td className="py-2.5 pr-3 text-zinc-200">{(r.evidenceGroundingScore * 100).toFixed(0)}%</td>
                  <td className={`py-2.5 pr-3 ${r.hallucinationCount > 0 ? "text-red-400" : "text-emerald-400"}`}>
                    {r.hallucinationCount}
                  </td>
                  <td className="py-2.5 pr-3 text-amber-300">
                    {r.judgeRelevance != null ? `${(r.judgeRelevance * 100).toFixed(0)}%` : "—"}
                  </td>
                  <td className="py-2.5 text-zinc-400">{r.latencyMs}ms</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
