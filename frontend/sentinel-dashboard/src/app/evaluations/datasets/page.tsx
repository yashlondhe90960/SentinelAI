"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { apiFetch } from "@/lib/api";
import type { EvaluationCase, EvaluationDataset, EvaluationRun } from "@/lib/types";

export default function DatasetsPage() {
  const router = useRouter();
  const [datasets, setDatasets] = useState<EvaluationDataset[]>([]);
  const [selectedDatasetId, setSelectedDatasetId] = useState<string>("");
  const [cases, setCases] = useState<EvaluationCase[]>([]);
  const [targetModel, setTargetModel] = useState("gemini-2.5-flash");
  const [promptVersion, setPromptVersion] = useState("v1.0.0");
  const [temperature, setTemperature] = useState(0.2);
  const [enableLlmJudge, setEnableLlmJudge] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);

  useEffect(() => {
    apiFetch<EvaluationDataset[]>("/api/v1/datasets")
      .then((list) => {
        setDatasets(list);
        if (list.length > 0) setSelectedDatasetId(list[0].id);
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    if (!selectedDatasetId) return;
    apiFetch<EvaluationCase[]>(`/api/v1/datasets/${selectedDatasetId}/cases`)
      .then(setCases)
      .catch(() => {});
  }, [selectedDatasetId]);

  async function triggerRun() {
    if (!selectedDatasetId) return;
    setStatusMsg("Triggering offline evaluation run...");
    try {
      const run = await apiFetch<EvaluationRun>("/api/v1/evaluations/runs", {
        method: "POST",
        body: JSON.stringify({
          datasetId: selectedDatasetId,
          targetModel,
          diagnosisPromptVersion: promptVersion,
          temperature,
          toolsEnabled: false,
          repetitions: 1,
          enableLlmJudge,
        }),
      });
      router.push(`/evaluations/runs/${run.id}`);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : "Failed to trigger run");
    }
  }

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Benchmarks</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Golden Evaluation Datasets</h1>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Trigger Offline Evaluation Run</h2>
        <div className="flex flex-wrap items-end gap-3">
          <div>
            <label className="mb-1 block text-xs text-zinc-400">Dataset</label>
            <select
              value={selectedDatasetId}
              onChange={(e) => setSelectedDatasetId(e.target.value)}
              className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 text-xs text-zinc-100"
            >
              {datasets.map((d) => (
                <option key={d.id} value={d.id}>{d.name} ({d.version})</option>
              ))}
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs text-zinc-400">Target Model</label>
            <select
              value={targetModel}
              onChange={(e) => setTargetModel(e.target.value)}
              className="rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 text-xs text-zinc-100"
            >
              <option value="gemini-2.5-flash">gemini-2.5-flash</option>
              <option value="gemini-2.5-pro">gemini-2.5-pro</option>
              <option value="gemini-2.0-flash">gemini-2.0-flash</option>
            </select>
          </div>
          <div>
            <label className="mb-1 block text-xs text-zinc-400">Prompt Version</label>
            <input
              value={promptVersion}
              onChange={(e) => setPromptVersion(e.target.value)}
              className="w-28 rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 font-mono text-xs text-zinc-100"
            />
          </div>
          <div>
            <label className="mb-1 block text-xs text-zinc-400">Temperature</label>
            <input
              type="number"
              step="0.1"
              min="0"
              max="1"
              value={temperature}
              onChange={(e) => setTemperature(Number(e.target.value))}
              className="w-20 rounded-md border border-zinc-800 bg-obsidian px-3 py-1.5 font-mono text-xs text-zinc-100"
            />
          </div>
          <label className="flex items-center gap-2 pb-1.5 text-xs text-zinc-300">
            <input type="checkbox" checked={enableLlmJudge} onChange={(e) => setEnableLlmJudge(e.target.checked)} />
            Enable LLM-as-a-Judge
          </label>
          <button
            onClick={triggerRun}
            className="rounded-md bg-blue-600 px-4 py-1.5 text-xs font-medium text-white hover:bg-blue-500"
          >
            Start Offline Run
          </button>
        </div>
        {statusMsg && <p className="mt-2 font-mono text-xs text-amber-300">{statusMsg}</p>}
      </section>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Dataset Scenarios ({cases.length})</h2>
        <div className="space-y-3">
          {cases.map((c) => (
            <div key={c.id} className="rounded-md border border-zinc-800 bg-obsidian p-4">
              <div className="flex items-center justify-between">
                <span className="font-mono text-xs font-semibold text-blue-400">{c.scenarioCode} · {c.title}</span>
                <span className="font-mono text-xs text-zinc-400">{c.primaryService}</span>
              </div>
              <p className="mt-1 text-xs text-zinc-300">{c.description}</p>
              <p className="mt-2 font-mono text-[11px] text-emerald-400">Ground Truth: {c.expectedRootCause}</p>
            </div>
          ))}
          {cases.length === 0 && <p className="text-xs text-zinc-500">Select a dataset to view golden scenarios.</p>}
        </div>
      </section>
    </div>
  );
}
