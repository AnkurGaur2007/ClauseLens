"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { Bar, BarChart, CartesianGrid, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { ArrowRight, FileText, Gauge, Plus, RefreshCw, TriangleAlert } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { ComplexityChip } from "@/components/complexity";
import { StatusBadge } from "@/components/status-badge";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiClientError } from "@/lib/api/client";
import { getDashboard } from "@/lib/api/analysis";
import type { DashboardStatistics } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

const COLORS: Record<string, string> = {
  LOW: "#0b5f46",
  MODERATE: "#7d4d00",
  HIGH: "#b5301a",
};

const BANDS = [
  { label: "Low", range: "under 35", category: "LOW" as const },
  { label: "Moderate", range: "35 – 65", category: "MODERATE" as const },
  { label: "High", range: "over 65", category: "HIGH" as const },
];

export default function DashboardPage() {
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const [stats, setStats] = useState<DashboardStatistics | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!authLoading && !user) {
      router.replace("/login?next=/dashboard");
      return;
    }
    if (!user) {
      return;
    }
    const controller = new AbortController();
    getDashboard(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setStats(data);
          setError(null);
          setLoading(false);
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof ApiClientError ? cause.message : "Could not load statistics.");
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [user, authLoading, router, reloadKey]);

  if (authLoading || loading) {
    return <DashboardSkeleton />;
  }

  if (error || !stats) {
    return (
      <div className="wrap py-12">
        <Alert variant="danger">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p>{error ?? "Statistics are unavailable."}</p>
            <Button variant="outline" size="sm" onClick={() => setReloadKey((key) => key + 1)}>
              <RefreshCw className="size-4" aria-hidden="true" /> Try again
            </Button>
          </div>
        </Alert>
      </div>
    );
  }

  const empty = stats.documentCount === 0;
  const chart = Object.entries(stats.categoryDistribution).map(([name, count]) => ({ name, count }));

  return (
    <div className="wrap py-10 sm:py-12">
      <header className="flex flex-wrap items-end justify-between gap-5 border-b-2 border-foreground pb-6">
        <div>
          <p className="eyebrow text-muted">01 / Workspace</p>
          <h1 className="display mt-3 text-4xl sm:text-5xl">Your workspace.</h1>
          <p className="mt-2 max-w-xl text-sm leading-relaxed text-muted">
            Everything you have run through the lens, and how the clauses landed.
          </p>
        </div>
        <Button onClick={() => router.push("/upload")}>
          <Plus className="size-4" aria-hidden="true" /> New document
        </Button>
      </header>

      <section className="mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-4" aria-label="Statistics">
        <Stat index="A" label="Documents" value={stats.documentCount.toLocaleString("en-GB")} icon={FileText} />
        <Stat index="B" label="Clauses read" value={stats.clauseCount.toLocaleString("en-GB")} icon={FileText} />
        <Stat
          index="C"
          label="Average complexity"
          value={stats.averageComplexityScore === null ? "—" : String(Math.round(stats.averageComplexityScore))}
          icon={Gauge}
          suffix={stats.averageComplexityScore === null ? "" : "/100"}
        />
        <Stat index="D" label="High-complexity clauses" value={stats.highComplexityCount.toLocaleString("en-GB")} icon={TriangleAlert} />
      </section>

      {empty ? (
        <section className="mt-6 rounded-[10px] border-2 border-dashed border-foreground/50 bg-card/60 p-8 sm:p-12">
          <p className="eyebrow text-muted">Nothing on the bench</p>
          <h2 className="display mt-3 text-3xl sm:text-4xl">The first score is the interesting one.</h2>
          <p className="mt-3 max-w-lg text-sm leading-relaxed text-muted">
            Upload a sample tenancy agreement or paste a clause. Numbers appear as soon as the
            pipeline settles.
          </p>
          <Button className="mt-6" onClick={() => router.push("/upload")}>
            Upload your first document <ArrowRight className="size-4" aria-hidden="true" />
          </Button>
        </section>
      ) : (
        <div className="mt-6 grid gap-5 lg:grid-cols-5">
          <section className="rounded-[10px] border-2 border-foreground bg-card lg:col-span-3">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b-2 border-foreground px-5 py-4">
              <div>
                <p className="eyebrow text-muted">Distribution</p>
                <h2 className="mt-1 font-serif text-2xl">Where the clauses land.</h2>
              </div>
              <div className="flex flex-wrap gap-1.5">
                {BANDS.map((band) => (
                  <ComplexityChip key={band.category} category={band.category} compact />
                ))}
              </div>
            </div>
            <div className="px-4 pb-4 pt-6">
              <div className="h-60" role="img" aria-label="Bar chart of clause complexity categories">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={chart} margin={{ top: 8, right: 8, bottom: 0, left: -20 }}>
                    <CartesianGrid strokeDasharray="2 4" vertical={false} stroke="#b4c2d0" />
                    <XAxis
                      dataKey="name"
                      tickLine={false}
                      axisLine={{ stroke: "#0b1220" }}
                      tick={{ fontFamily: "var(--font-plex)", fontSize: 10, fill: "#4e6076" }}
                    />
                    <YAxis
                      allowDecimals={false}
                      tickLine={false}
                      axisLine={false}
                      tick={{ fontFamily: "var(--font-plex)", fontSize: 10, fill: "#4e6076" }}
                    />
                    <Tooltip
                      cursor={{ fill: "rgba(31,59,255,0.06)" }}
                      contentStyle={{
                        border: "2px solid #0b1220",
                        borderRadius: 4,
                        fontFamily: "var(--font-plex)",
                        fontSize: 11,
                        boxShadow: "3px 3px 0 0 #0b1220",
                      }}
                    />
                    <Bar dataKey="count" radius={[2, 2, 0, 0]} name="Clauses" stroke="#0b1220" strokeWidth={1.5}>
                      {chart.map((entry) => <Cell key={entry.name} fill={COLORS[entry.name] ?? "#0e5b52"} />)}
                    </Bar>
                  </BarChart>
                </ResponsiveContainer>
              </div>
              <dl className="mt-4 grid grid-cols-3 gap-2 border-t-2 border-foreground/15 pt-3">
                {BANDS.map((band) => (
                  <div key={band.category}>
                    <dt className="font-mono text-[9px] uppercase tracking-[0.12em] text-muted">{band.label}</dt>
                    <dd className="font-mono text-[11px]">{band.range}</dd>
                  </div>
                ))}
              </dl>
            </div>
          </section>

          <section className="rounded-[10px] border-2 border-foreground bg-card lg:col-span-2">
            <div className="border-b-2 border-foreground px-5 py-4">
              <p className="eyebrow text-muted">Recent</p>
              <h2 className="mt-1 font-serif text-2xl">Last through the lens.</h2>
            </div>
            <div className="p-2">
              {stats.recentDocuments.length === 0 ? (
                <p className="px-3 py-4 text-sm text-muted">Nothing analysed yet.</p>
              ) : (
                <ul>
                  {stats.recentDocuments.map((document, index) => (
                    <li key={document.id} className="border-b border-foreground/10 last:border-0">
                      <Link
                        href={`/documents/${document.id}`}
                        className="group flex flex-col gap-2 rounded-[4px] px-3 py-3 transition-colors hover:bg-acid/25"
                      >
                        <span className="flex items-start justify-between gap-3">
                          <span className="flex min-w-0 items-baseline gap-2">
                            <span className="font-mono text-[9px] text-muted">{String(index + 1).padStart(2, "0")}</span>
                            <span className="truncate text-sm font-medium">{document.title}</span>
                          </span>
                          <StatusBadge status={document.processingStatus} />
                        </span>
                        <span className="flex items-center justify-between gap-2 pl-5 font-mono text-[10px] text-muted">
                          {formatDateTime(document.uploadedAt)}
                          {document.complexityScore === null ? null : (
                            <ComplexityChip
                              category={document.complexityScore < 35 ? "LOW" : document.complexityScore <= 65 ? "MODERATE" : "HIGH"}
                              compact
                            />
                          )}
                        </span>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </div>
            <div className="border-t-2 border-foreground px-5 py-3">
              <Link href="/documents" className="inline-flex items-center gap-1.5 font-mono text-[10px] font-semibold uppercase tracking-[0.12em] text-accent hover:underline">
                All documents <ArrowRight className="size-3.5" aria-hidden="true" />
              </Link>
            </div>
          </section>
        </div>
      )}
    </div>
  );
}

function Stat({ label, value, suffix, icon: Icon, index }: {
  label: string;
  value: string;
  suffix?: string;
  icon: typeof FileText;
  index: string;
}) {
  return (
    <div className="rounded-[8px] border-2 border-foreground bg-card p-4">
      <div className="flex items-start justify-between">
        <span className="font-mono text-[9px] uppercase tracking-[0.18em] text-muted">{index}</span>
        <Icon className="size-4 text-accent" aria-hidden="true" />
      </div>
      <p className="mt-4 font-mono text-3xl font-medium leading-none tabular-nums">
        {value}<span className="text-sm font-normal text-muted">{suffix}</span>
      </p>
      <p className="mt-2 font-mono text-[10px] uppercase tracking-[0.1em] text-muted">{label}</p>
    </div>
  );
}

function DashboardSkeleton() {
  return (
    <div className="wrap flex flex-col gap-6 py-10" aria-busy="true" aria-label="Loading dashboard">
      <Skeleton className="h-12 w-72" />
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {[0, 1, 2, 3].map((index) => <Skeleton key={index} className="h-28 w-full" />)}
      </div>
      <div className="grid gap-5 lg:grid-cols-5">
        <Skeleton className="h-80 lg:col-span-3" />
        <Skeleton className="h-80 lg:col-span-2" />
      </div>
    </div>
  );
}
