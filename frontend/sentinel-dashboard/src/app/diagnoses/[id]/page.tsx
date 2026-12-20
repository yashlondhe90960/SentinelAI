"use client";

import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { apiFetch } from "@/lib/api";
import type { DiagnosisDetail } from "@/lib/types";

export default function DiagnosisDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [diag, setDiag] = useState<DiagnosisDetail | null>(null);

  useEffect(() => {
    apiFetch<DiagnosisDetail>(`/api/v1/diagnoses/${id}`).then(setDiag).catch(() => {});
  }, [id]);

  if (!diag) {
    return <p className="text-sm text-zinc-400">Loading AI diagnosis...</p>;
  }

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <p className="font-mono text-xs text-blue-400">AI DIAGNOSIS · {diag.diagnosisId}</p>
            <h1 className="mt-1 text-2xl font-semibold text-zinc-50">{diag.primaryService}</h1>
          </div>
          <span className="rounded bg-amber-500/15 px-3 py-1 font-mono text-xs text-amber-300">
            {diag.severity} · {diag.status}
          </span>
        </div>
        <p className="mt-3 text-sm text-zinc-200">{diag.summary}</p>
      </div>

      <div className="rounded-md border border-blue-500/30 bg-blue-500/10 px-4 py-2.5 text-xs text-blue-200">
        {diag.confidenceDisclaimer}
      </div>

      <div className="grid gap-4 sm:grid-cols-4">
        <MetaCard label="Model" value={diag.modelName || "—"} />
        <MetaCard label="Prompt Version" value={diag.promptVersion || "—"} />
        <MetaCard label="Tokens (In / Out)" value={`${diag.inputTokens ?? "—"} / ${diag.outputTokens ?? "—"}`} />
        <MetaCard label="Latency" value={diag.latencyMs != null ? `${diag.latencyMs} ms` : "—"} />
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-4 text-sm font-medium text-zinc-200">Root Cause Hypotheses</h2>
        <div className="space-y-3">
          {diag.rootCauseHypotheses.map((h, i) => (
            <div key={i} className="rounded-md border border-zinc-800 bg-obsidian p-4">
              <div className="flex items-center justify-between">
                <p className="text-sm font-medium text-zinc-100">{h.cause}</p>
                <span className="font-mono text-xs text-blue-300">
                  Self-estimate: {(h.confidence * 100).toFixed(0)}%
                </span>
              </div>
              <ul className="mt-2 list-disc space-y-1 pl-5 font-mono text-xs text-zinc-400">
                {h.evidence.map((ev, j) => <li key={j}>{ev}</li>)}
              </ul>
            </div>
          ))}
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Recommended Investigations</h2>
          <ol className="list-decimal space-y-1.5 pl-5 text-xs text-zinc-300">
            {diag.recommendedInvestigations.map((r, i) => <li key={i}>{r}</li>)}
          </ol>
        </section>

        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Missing Evidence &amp; Limitations</h2>
          <div className="space-y-2 text-xs text-zinc-400">
            <div>
              <p className="font-mono text-[11px] text-amber-300">MISSING EVIDENCE:</p>
              <ul className="mt-1 list-disc pl-5">
                {diag.missingEvidence.length > 0 ? diag.missingEvidence.map((m, i) => <li key={i}>{m}</li>) : <li>None reported</li>}
              </ul>
            </div>
            <div>
              <p className="font-mono text-[11px] text-zinc-400">LIMITATIONS:</p>
              <ul className="mt-1 list-disc pl-5">
                {diag.limitations.length > 0 ? diag.limitations.map((l, i) => <li key={i}>{l}</li>) : <li>None reported</li>}
              </ul>
            </div>
          </div>
        </section>
      </div>
    </div>
  );
}

function MetaCard({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-zinc-800 bg-surface p-4">
      <p className="text-xs text-zinc-400">{label}</p>
      <p className="mt-1 font-mono text-sm text-zinc-100">{value}</p>
    </div>
  );
}
