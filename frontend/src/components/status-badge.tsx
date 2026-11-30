import {
  AlertTriangle,
  CheckCircle2,
  FileSearch,
  Layers,
  Loader2,
  ScanText,
  Scissors,
  UploadCloud,
} from "lucide-react";

import { Badge, type BadgeProps } from "@/components/ui/badge";
import type { ProcessingStatus } from "@/lib/api/types";

const STATUS: Record<
  ProcessingStatus,
  { label: string; variant: BadgeProps["variant"]; icon: typeof UploadCloud; spin?: boolean }
> = {
  UPLOADED: { label: "Queued", variant: "secondary", icon: UploadCloud },
  EXTRACTING: { label: "Extracting text", variant: "warning", icon: Loader2, spin: true },
  EXTRACTED: { label: "Text extracted", variant: "success", icon: CheckCircle2 },
  SEGMENTING: { label: "Splitting clauses", variant: "warning", icon: Scissors, spin: true },
  SEGMENTED: { label: "Clauses split", variant: "success", icon: Layers },
  ANALYZING: { label: "Analysing complexity", variant: "warning", icon: FileSearch, spin: true },
  COMPLETED: { label: "Analysis complete", variant: "success", icon: CheckCircle2 },
  FAILED: { label: "Could not process", variant: "danger", icon: AlertTriangle },
};

/** True while a stage is running (as opposed to a settled resting state). */
export function isProcessing(status: ProcessingStatus): boolean {
  return status === "UPLOADED"
    || status === "EXTRACTING"
    || status === "SEGMENTING"
    || status === "ANALYZING";
}

export function StatusBadge({ status }: { status: ProcessingStatus }) {
  const meta = STATUS[status] ?? {
    label: status,
    variant: "outline" as BadgeProps["variant"],
    icon: ScanText,
  };
  const Icon = meta.icon;
  return (
    <Badge variant={meta.variant}>
      <Icon className={meta.spin ? "size-3.5 animate-spin" : "size-3.5"} aria-hidden="true" />
      {meta.label}
    </Badge>
  );
}
