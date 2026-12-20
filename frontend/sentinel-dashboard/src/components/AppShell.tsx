"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import {
  Activity,
  AlertTriangle,
  Database,
  GitBranch,
  GitCompare,
  LayoutDashboard,
  LogOut,
  Settings,
  ShieldCheck,
  Terminal,
} from "lucide-react";
import { clearAuthSession, getStoredUser } from "@/lib/api";
import { useEffect, useState } from "react";

const NAV_ITEMS = [
  { href: "/", label: "Overview", icon: LayoutDashboard },
  { href: "/topology", label: "Service Topology", icon: GitBranch },
  { href: "/telemetry", label: "Telemetry Explorer", icon: Terminal },
  { href: "/anomalies", label: "Anomalies", icon: AlertTriangle },
  { href: "/evaluations", label: "AI Evaluations", icon: ShieldCheck },
  { href: "/evaluations/datasets", label: "Golden Datasets", icon: Database },
  { href: "/evaluations/compare", label: "Model Compare", icon: GitCompare },
  { href: "/settings", label: "Settings", icon: Settings },
];

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const [user, setUser] = useState<{ email: string; fullName: string; roles: string[] } | null>(null);

  useEffect(() => {
    setUser(getStoredUser());
  }, [pathname]);

  if (pathname === "/login") {
    return <>{children}</>;
  }

  return (
    <div className="flex min-h-screen bg-obsidian text-zinc-100">
      <aside className="hidden w-60 shrink-0 flex-col border-r border-zinc-800/80 bg-surface md:flex">
        <div className="flex items-center gap-2.5 border-b border-zinc-800/80 px-5 py-4">
          <div className="flex h-8 w-8 items-center justify-center rounded-md bg-blue-600/20 text-blue-400 ring-1 ring-blue-500/30">
            <Activity className="h-4 w-4" />
          </div>
          <div>
            <div className="text-sm font-semibold tracking-tight text-zinc-50">Sentinel AI</div>
            <div className="font-mono text-[10px] uppercase tracking-wider text-zinc-500">
              Observability &amp; Eval
            </div>
          </div>
        </div>

        <nav className="flex-1 space-y-1 p-3">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active =
              item.href === "/"
                ? pathname === "/"
                : pathname === item.href || (item.href !== "/evaluations" && pathname.startsWith(item.href));
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`flex items-center gap-2.5 rounded-md px-3 py-2 text-sm transition-colors ${
                  active
                    ? "bg-blue-500/15 font-medium text-blue-300 ring-1 ring-blue-500/30"
                    : "text-zinc-400 hover:bg-zinc-900 hover:text-zinc-100"
                }`}
              >
                <Icon className="h-4 w-4 shrink-0" />
                {item.label}
              </Link>
            );
          })}
        </nav>

        <div className="border-t border-zinc-800/80 p-3">
          {user ? (
            <div className="flex items-center justify-between rounded-md bg-zinc-900/70 px-3 py-2">
              <div className="min-w-0">
                <p className="truncate text-xs font-medium text-zinc-200">{user.fullName}</p>
                <p className="truncate font-mono text-[10px] text-zinc-500">{user.roles.join(", ")}</p>
              </div>
              <button
                onClick={() => {
                  clearAuthSession();
                  router.push("/login");
                }}
                title="Sign out"
                className="rounded p-1 text-zinc-400 hover:bg-zinc-800 hover:text-zinc-100"
              >
                <LogOut className="h-3.5 w-3.5" />
              </button>
            </div>
          ) : (
            <Link
              href="/login"
              className="block rounded-md border border-zinc-800 px-3 py-2 text-center text-xs font-medium text-zinc-300 hover:bg-zinc-900"
            >
              Sign in
            </Link>
          )}
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <main className="mx-auto w-full max-w-7xl flex-1 px-6 py-8">{children}</main>
      </div>
    </div>
  );
}
