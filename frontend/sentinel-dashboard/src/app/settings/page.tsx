"use client";

import { useEffect, useState } from "react";
import { apiFetch } from "@/lib/api";

interface AnomalyRule {
  id: string;
  serviceName: string;
  metricName: string;
  ruleType: string;
  warningThreshold: number;
  criticalThreshold: number;
}

interface ModelPricing {
  id: string;
  modelName: string;
  inputPricePer1mTokens: number;
  outputPricePer1mTokens: number;
}

interface PromptVersion {
  id: string;
  promptKey: string;
  version: string;
  roleType: string;
  active: boolean;
}

export default function SettingsPage() {
  const [rules, setRules] = useState<AnomalyRule[]>([]);
  const [pricing, setPricing] = useState<ModelPricing[]>([]);
  const [prompts, setPrompts] = useState<PromptVersion[]>([]);

  useEffect(() => {
    Promise.allSettled([
      apiFetch<AnomalyRule[]>("/api/v1/anomalies/rules"),
      apiFetch<ModelPricing[]>("/api/v1/evaluations/pricing"),
      apiFetch<PromptVersion[]>("/api/v1/prompts"),
    ]).then(([r, p, pr]) => {
      if (r.status === "fulfilled") setRules(r.value);
      if (p.status === "fulfilled") setPricing(p.value);
      if (pr.status === "fulfilled") setPrompts(pr.value);
    });
  }, []);

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Configuration</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Platform Settings &amp; Metadata</h1>
      </div>

      <section className="rounded-lg border border-zinc-800 bg-surface p-5">
        <h2 className="mb-3 text-sm font-medium text-zinc-200">Deterministic Anomaly Rules ({rules.length})</h2>
        <div className="space-y-2 font-mono text-xs">
          {rules.map((r) => (
            <div key={r.id} className="flex items-center justify-between rounded border border-zinc-800 bg-obsidian px-3 py-2">
              <span className="text-zinc-200">{r.serviceName} · {r.metricName} ({r.ruleType})</span>
              <span className="text-zinc-400">warn={r.warningThreshold} / crit={r.criticalThreshold}</span>
            </div>
          ))}
        </div>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Configurable Model Pricing (USD / 1M tokens)</h2>
          <div className="space-y-2 font-mono text-xs">
            {pricing.map((p) => (
              <div key={p.id} className="flex items-center justify-between rounded border border-zinc-800 bg-obsidian px-3 py-2">
                <span className="text-blue-300">{p.modelName}</span>
                <span className="text-zinc-300">in=${p.inputPricePer1mTokens} / out=${p.outputPricePer1mTokens}</span>
              </div>
            ))}
          </div>
        </section>

        <section className="rounded-lg border border-zinc-800 bg-surface p-5">
          <h2 className="mb-3 text-sm font-medium text-zinc-200">Versioned Prompt Registry ({prompts.length})</h2>
          <div className="space-y-2 font-mono text-xs">
            {prompts.map((p) => (
              <div key={p.id} className="flex items-center justify-between rounded border border-zinc-800 bg-obsidian px-3 py-2">
                <span className="text-zinc-200">{p.promptKey} ({p.roleType})</span>
                <span className="text-emerald-400">{p.version}</span>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}
