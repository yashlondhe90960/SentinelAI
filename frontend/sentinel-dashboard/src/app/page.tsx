const SERVICES = [
  { name: "api-gateway", port: 8080, role: "Edge Routing, JWT, Rate Limiting" },
  { name: "auth-service", port: 8086, role: "Users, RBAC, JWT & Audit Log" },
  { name: "telemetry-service", port: 8081, role: "Logs, Metrics, Traces Ingestion" },
  { name: "observability-service", port: 8082, role: "Topology, Anomaly Engine, Correlation" },
  { name: "ai-diagnosis-service", port: 8083, role: "Spring AI + Gemini Root Cause Analysis" },
  { name: "evaluation-service", port: 8084, role: "Golden Datasets, Det. & LLM Evaluators" },
];

export default function HomePage() {
  return (
    <main className="mx-auto max-w-6xl px-6 py-12">
      <header className="mb-10 border-b border-zinc-800 pb-6">
        <div className="flex items-center justify-between">
          <div>
            <p className="font-mono text-xs uppercase tracking-widest text-blue-400">
              Sentinel AI Platform
            </p>
            <h1 className="mt-1 text-3xl font-semibold tracking-tight text-zinc-50">
              Observability, Diagnosis &amp; AI Evaluation
            </h1>
            <p className="mt-2 text-sm text-zinc-400">
              Understand failures. Discover root causes. Trust your AI.
            </p>
          </div>
          <span className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-3 py-1 font-mono text-xs text-emerald-400">
            PHASE 1 FOUNDATION
          </span>
        </div>
      </header>

      <section>
        <h2 className="mb-4 text-sm font-medium uppercase tracking-wider text-zinc-400">
          Platform Microservices
        </h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {SERVICES.map((svc) => (
            <div
              key={svc.name}
              className="rounded-lg border border-zinc-800 bg-surface p-5"
            >
              <div className="flex items-center justify-between">
                <span className="font-mono text-sm font-medium text-zinc-100">
                  {svc.name}
                </span>
                <span className="rounded bg-zinc-900 px-2 py-0.5 font-mono text-xs text-zinc-400">
                  :{svc.port}
                </span>
              </div>
              <p className="mt-2 text-xs text-zinc-400">{svc.role}</p>
            </div>
          ))}
        </div>
      </section>
    </main>
  );
}
