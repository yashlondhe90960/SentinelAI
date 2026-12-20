"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { ReactFlow, Background, Controls, type Node, type Edge } from "@xyflow/react";
import "@xyflow/react/dist/style.css";
import { apiFetch } from "@/lib/api";
import type { TopologyGraph } from "@/lib/types";

export default function TopologyPage() {
  const [graph, setGraph] = useState<TopologyGraph>({ nodes: [], edges: [] });

  useEffect(() => {
    apiFetch<TopologyGraph>("/api/v1/topology")
      .then(setGraph)
      .catch(() => {});
  }, []);

  const flowNodes: Node[] = graph.nodes.map((svc, idx) => {
    const borderColor =
      svc.healthStatus === "HEALTHY"
        ? "#10b981"
        : svc.healthStatus === "DEGRADED"
        ? "#f59e0b"
        : "#ef4444";
    return {
      id: svc.serviceName,
      position: { x: 80 + (idx % 3) * 280, y: 80 + Math.floor(idx / 3) * 160 },
      data: {
        label: (
          <div className="text-left">
            <div className="font-mono text-xs font-semibold text-zinc-100">{svc.serviceName}</div>
            <div className="mt-1 text-[10px] text-zinc-400">
              {svc.environment} · <span style={{ color: borderColor }}>{svc.healthStatus}</span>
            </div>
          </div>
        ),
      },
      style: {
        background: "#111114",
        border: `1px solid ${borderColor}`,
        borderRadius: 8,
        padding: 10,
        width: 210,
      },
    };
  });

  const flowEdges: Edge[] = graph.edges.map((e) => ({
    id: e.id,
    source: e.sourceService,
    target: e.targetService,
    label: e.dependencyType,
    animated: e.status !== "ACTIVE",
    style: { stroke: "#52525b" },
    labelStyle: { fill: "#a1a1aa", fontSize: 10 },
  }));

  return (
    <div className="space-y-6">
      <div className="border-b border-zinc-800 pb-4">
        <p className="font-mono text-xs uppercase tracking-widest text-blue-400">Architecture Map</p>
        <h1 className="mt-1 text-2xl font-semibold text-zinc-50">Service Dependency Topology</h1>
      </div>

      <div className="h-[480px] w-full overflow-hidden rounded-lg border border-zinc-800 bg-obsidian">
        <ReactFlow nodes={flowNodes} edges={flowEdges} fitView>
          <Background color="#27272a" gap={20} />
          <Controls />
        </ReactFlow>
      </div>

      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {graph.nodes.map((n) => (
          <Link
            key={n.id}
            href={`/services/${encodeURIComponent(n.serviceName)}`}
            className="flex items-center justify-between rounded-md border border-zinc-800 bg-surface p-4 hover:border-zinc-700"
          >
            <div>
              <p className="font-mono text-sm text-zinc-100">{n.serviceName}</p>
              <p className="text-xs text-zinc-500">{n.environment} · {n.serviceType}</p>
            </div>
            <span className="font-mono text-xs text-zinc-300">{n.healthStatus}</span>
          </Link>
        ))}
      </div>
    </div>
  );
}
