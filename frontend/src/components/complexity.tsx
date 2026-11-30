import { AlertTriangle, CheckCircle2, Gauge } from "lucide-react";

import { Badge } from "@/components/ui/badge";
import type { ComplexityCategory } from "@/lib/api/types";
import { cn } from "@/lib/utils";

const CATEGORY = {
  LOW: {
    label: "Low complexity",
    short: "Low",
    icon: CheckCircle2,
    badge: "success" as const,
    text: "text-success",
    bar: "bg-success",
    border: "border-success/30",
  },
  MODERATE: {
    label: "Moderate complexity",
    short: "Moderate",
    icon: Gauge,
    badge: "warning" as const,
    text: "text-warning",
    bar: "bg-warning",
    border: "border-warning/30",
  },
  HIGH: {
    label: "High complexity",
    short: "High",
    icon: AlertTriangle,
    badge: "danger" as const,
    text: "text-danger",
    bar: "bg-danger",
    border: "border-danger/30",
  },
};

/** Colour is never the only signal: every chip includes an icon and a text label. */
export function categoryMeta(category: ComplexityCategory | null) {
  return category ? CATEGORY[category] : null;
}

export function ComplexityChip({ category, compact = false }: {
  category: ComplexityCategory | null;
  compact?: boolean;
}) {
  const meta = categoryMeta(category);
  if (!meta) {
    return <Badge variant="outline">Not scored</Badge>;
  }
  const Icon = meta.icon;
  return (
    <Badge variant={meta.badge}>
      <Icon className="size-3" aria-hidden="true" />
      {compact ? meta.short : meta.label}
    </Badge>
  );
}

export function ComplexityGauge({ score, category }: {
  score: number | null;
  category: ComplexityCategory | null;
}) {
  const meta = categoryMeta(category);
  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-end justify-between gap-4">
        <div>
          <p className="eyebrow text-muted">Complexity</p>
          <p className="mt-1 font-mono text-5xl font-medium leading-none tracking-tight tabular-nums">
            {score === null ? "—" : Math.round(score)}
            <span className="ml-1 font-sans text-sm font-normal tracking-normal text-muted">/100</span>
          </p>
        </div>
        <ComplexityChip category={category} />
      </div>
      <div className="relative h-3 overflow-hidden rounded-[2px] border-2 border-foreground/80 bg-muted-background">
        <div
          className={cn("h-full transition-[width] duration-500", meta?.bar ?? "bg-muted")}
          style={{ width: `${Math.max(0, Math.min(100, score ?? 0))}%` }}
        />
      </div>
      <div className="flex justify-between font-mono text-[9px] uppercase tracking-[0.14em] text-muted">
        <span>0 · calm</span>
        <span>35</span>
        <span>65</span>
        <span>100 · dense</span>
      </div>
    </div>
  );
}
