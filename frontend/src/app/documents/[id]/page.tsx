"use client";

import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import {
  ArrowLeft,
  ChevronRight,
  Download,
  FileJson,
  HelpCircle,
  Layers,
  RefreshCw,
  RotateCw,
  Star,
  Trash2,
} from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { ComplexityChip, ComplexityGauge } from "@/components/complexity";
import { StatusBadge, isProcessing } from "@/components/status-badge";
import { useToast } from "@/components/toast-provider";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import {
  exportUrl,
  getClauseAnalysis,
  getDocumentSummary,
  rateClause,
  reanalyzeDocument,
} from "@/lib/api/analysis";
import { ApiClientError } from "@/lib/api/client";
import { listClauses } from "@/lib/api/clauses";
import { deleteDocument, retryDocument } from "@/lib/api/documents";
import type {
  Clause,
  ClauseAnalysis,
  DocumentAnalysisSummary,
  Explanation,
} from "@/lib/api/types";
import { analysisHighlights, segmentText, type HighlightType } from "@/lib/highlights";
import { formatDateTime } from "@/lib/format";
import { useDocumentPolling } from "@/lib/use-document-polling";
import { cn } from "@/lib/utils";

const HIGHLIGHT_CLASS: Record<HighlightType, string> = {
  TERM: "rounded-[2px] bg-accent-soft px-0.5 text-accent-strong",
  VAGUE: "rounded-[2px] bg-warning-soft px-0.5 text-foreground",
  REFERENCE: "rounded-[2px] bg-muted-background px-0.5 text-foreground",
  CROSS_REFERENCE: "rounded-[2px] bg-success-soft px-0.5 text-foreground",
};

const HIGHLIGHT_LABEL: Record<HighlightType, string> = {
  TERM: "Legal term",
  VAGUE: "Vague qualifier",
  REFERENCE: "Unspecified reference",
  CROSS_REFERENCE: "Cross-reference",
};

type Filter = "all" | "moderate" | "high";
type InterpretationMode = "original" | "interpretation" | "compare";

export default function DocumentAnalysisPage() {
  const params = useParams<{ id: string }>();
  const documentId = Array.isArray(params.id) ? params.id[0] : params.id;
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const { notify } = useToast();
  const { document, loading, error, reload } = useDocumentPolling(documentId);

  const [clauses, setClauses] = useState<Clause[] | null>(null);
  const [summary, setSummary] = useState<DocumentAnalysisSummary | null>(null);
  const [analyses, setAnalyses] = useState<Record<string, ClauseAnalysis>>({});
  const [loadError, setLoadError] = useState<string | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [filter, setFilter] = useState<Filter>("all");
  const [visibleHighlights, setVisibleHighlights] = useState<Record<HighlightType, boolean>>({
    TERM: true,
    VAGUE: true,
    REFERENCE: true,
    CROSS_REFERENCE: true,
  });
  const [mode, setMode] = useState<InterpretationMode>("original");
  const [rating, setRating] = useState(0);
  const [notes, setNotes] = useState("");
  const [savingRating, setSavingRating] = useState(false);
  const [reanalyzing, setReanalyzing] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [retrying, setRetrying] = useState(false);
  const [dataVersion, setDataVersion] = useState(0);
  const outlineRef = useRef<HTMLDetailsElement>(null);

  const status = document?.processingStatus ?? null;
  const settled = document?.settled ?? false;

  useEffect(() => {
    if (!authLoading && !user) {
      router.replace(`/login?next=/documents/${documentId}`);
    }
  }, [authLoading, user, router, documentId]);

  useEffect(() => {
    if (!settled || status === "FAILED" || status === "EXTRACTED" || status === "SEGMENTED") {
      return;
    }
    const controller = new AbortController();
    Promise.all([
      listClauses(documentId, controller.signal),
      getDocumentSummary(documentId, controller.signal),
    ])
      .then(async ([clauseList, summaryData]) => {
        if (controller.signal.aborted) {
          return;
        }
        setClauses(clauseList);
        setSummary(summaryData);
        setLoadError(null);
        const analysesData = await Promise.all(clauseList.map(async (clause) => {
          try {
            return [clause.id, await getClauseAnalysis(clause.id, controller.signal)] as const;
          } catch {
            return null;
          }
        }));
        if (!controller.signal.aborted) {
          setAnalyses(Object.fromEntries(analysesData.filter((entry) => entry !== null)));
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setLoadError(cause instanceof ApiClientError ? cause.message : "Could not load the analysis.");
        }
      });
    return () => controller.abort();
  }, [documentId, settled, status, dataVersion]);

  const activeId = useMemo(() => {
    if (!clauses || clauses.length === 0) {
      return null;
    }
    return clauses.some((clause) => clause.id === selectedId) ? selectedId : clauses[0].id;
  }, [clauses, selectedId]);
  const selected = useMemo(
    () => clauses?.find((clause) => clause.id === activeId) ?? null,
    [clauses, activeId],
  );
  const selectedAnalysis = activeId ? analyses[activeId] ?? null : null;

  const visibleClauses = useMemo(() => {
    if (!clauses) {
      return [];
    }
    if (filter === "all") {
      return clauses;
    }
    return clauses.filter((clause) => {
      const category = analyses[clause.id]?.complexityCategory;
      if (!category) {
        return false;
      }
      return filter === "high" ? category === "HIGH" : category === "MODERATE" || category === "HIGH";
    });
  }, [clauses, analyses, filter]);

  const selectClause = useCallback((clauseId: string, scroll = true) => {
    setSelectedId(clauseId);
    if (scroll) {
      window.requestAnimationFrame(() => {
        const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
        window.document.getElementById(`clause-${clauseId}`)?.scrollIntoView({
          block: "start",
          behavior: reduceMotion ? "auto" : "smooth",
        });
      });
    }
  }, []);

  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (!clauses || !activeId) {
        return;
      }
      const target = event.target as HTMLElement | null;
      if (target && (target.closest("input, textarea, select, [contenteditable='true']"))) {
        return;
      }
      if (event.key !== "j" && event.key !== "k") {
        return;
      }
      event.preventDefault();
      const index = clauses.findIndex((clause) => clause.id === activeId);
      const nextIndex = event.key === "j" ? index + 1 : index - 1;
      if (nextIndex >= 0 && nextIndex < clauses.length) {
        selectClause(clauses[nextIndex].id);
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [clauses, activeId, selectClause]);

  function jumpToNextHigh() {
    if (!clauses || !activeId) {
      return;
    }
    const start = clauses.findIndex((clause) => clause.id === activeId);
    for (let offset = 1; offset <= clauses.length; offset++) {
      const clause = clauses[(start + offset) % clauses.length];
      if (analyses[clause.id]?.complexityCategory === "HIGH") {
        selectClause(clause.id);
        return;
      }
    }
    notify("No high-complexity clause was found.", "info");
  }

  async function handleRate() {
    if (!selected || rating < 1) {
      return;
    }
    setSavingRating(true);
    try {
      await rateClause(selected.id, rating, notes);
      notify("Rating saved for this clause.", "success");
    } catch (cause) {
      notify(cause instanceof ApiClientError ? cause.message : "The rating could not be saved.", "error");
    } finally {
      setSavingRating(false);
    }
  }

  async function handleReanalyze() {
    setReanalyzing(true);
    try {
      await reanalyzeDocument(documentId);
      notify("Re-analysis finished; a new run was stored.", "success");
      setDataVersion((value) => value + 1);
      reload();
    } catch (cause) {
      notify(cause instanceof ApiClientError ? cause.message : "The document could not be re-analysed.", "error");
    } finally {
      setReanalyzing(false);
    }
  }

  async function handleDelete() {
    if (!document) {
      return;
    }
    if (!window.confirm(`Delete “${document.title}” permanently? This removes the file, clauses and results.`)) {
      return;
    }
    setDeleting(true);
    try {
      await deleteDocument(documentId);
      router.push("/documents");
    } catch (cause) {
      notify(cause instanceof ApiClientError ? cause.message : "The document could not be deleted.", "error");
      setDeleting(false);
    }
  }

  async function handleRetry() {
    setRetrying(true);
    try {
      await retryDocument(documentId);
      setClauses(null);
      setAnalyses({});
      setSummary(null);
      reload();
    } catch (cause) {
      notify(cause instanceof ApiClientError ? cause.message : "The retry could not be started.", "error");
    } finally {
      setRetrying(false);
    }
  }

  if (authLoading || (loading && !document)) {
    return <AnalysisSkeleton />;
  }

  if (!user) {
    return null;
  }

  if (error && !document) {
    return (
      <div className="wrap flex flex-col gap-4 py-10">
        <BackLink />
        <Alert variant="danger">{error}</Alert>
        <Button variant="outline" size="sm" className="w-fit" onClick={reload}>
          <RefreshCw className="size-4" aria-hidden="true" /> Try again
        </Button>
      </div>
    );
  }

  if (!document) {
    return null;
  }

  return (
    <div className="wrap py-8 sm:py-10">
      <BackLink />

      <header className="mt-4 border-b-2 border-foreground pb-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="min-w-0">
            <p className="eyebrow text-muted">04 / Analysis</p>
            <div className="mt-3 flex flex-wrap items-center gap-3">
              <h1 className="display max-w-3xl text-3xl leading-[1.02] sm:text-5xl">{document.title}</h1>
              <StatusBadge status={document.processingStatus} />
            </div>
            <p className="mt-3 font-mono text-[10px] uppercase tracking-[0.12em] text-muted">
              {document.pageCount ? `${document.pageCount} pages · ` : ""}
              uploaded {formatDateTime(document.uploadedAt)}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" size="sm" onClick={handleReanalyze} disabled={reanalyzing || isProcessing(document.processingStatus)}>
              <RotateCw className={reanalyzing ? "size-4 animate-spin" : "size-4"} aria-hidden="true" />
              {reanalyzing ? "Re-analysing…" : "Re-analyse"}
            </Button>
            <Button variant="ghost" size="sm" onClick={handleDelete} disabled={deleting}>
              <Trash2 className="size-4" aria-hidden="true" /> Delete
            </Button>
          </div>
        </div>
      </header>

      <div className="mt-5 flex flex-col gap-4">
        {document.processingStatus === "FAILED" ? (
          <Alert variant="danger">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <p className="font-medium">Processing did not finish</p>
                <p className="mt-1">{document.failureReason ?? "Please retry the document."}</p>
              </div>
              <Button variant="outline" size="sm" onClick={handleRetry} disabled={retrying}>
                <RotateCw className={retrying ? "size-4 animate-spin" : "size-4"} aria-hidden="true" />
                {retrying ? "Retrying…" : "Retry"}
              </Button>
            </div>
          </Alert>
        ) : null}

        {document.processingStatus !== "COMPLETED" && document.processingStatus !== "FAILED" ? (
          <Alert variant="warning">
            <div className="flex items-center gap-2">
              <RefreshCw className="size-4 animate-spin" aria-hidden="true" />
              <span>Processing: {document.processingStatus.toLowerCase()}. This page refreshes itself.</span>
            </div>
          </Alert>
        ) : null}
      </div>

      {summary ? (
        <section className="mt-5 rounded-[10px] border-2 border-foreground bg-card" aria-label="Document summary">
          <div className="flex flex-wrap items-center justify-between gap-5 px-5 py-4">
            <div className="flex flex-wrap items-center gap-x-8 gap-y-4">
              <div>
                <p className="eyebrow text-muted">Overall</p>
                <div className="mt-1 flex items-baseline gap-2">
                  <span className="font-mono text-4xl font-medium leading-none tabular-nums">
                    {summary.overallComplexity === null ? "—" : Math.round(summary.overallComplexity)}
                  </span>
                  <ComplexityChip category={summary.overallCategory} compact />
                </div>
              </div>
              <div>
                <p className="eyebrow text-muted">Clauses scored</p>
                <p className="mt-1 font-mono text-lg tabular-nums">{summary.scoredClauseCount} <span className="text-muted">of {summary.clauseCount}</span></p>
              </div>
              <div>
                <p className="eyebrow text-muted">Distribution</p>
                <div className="mt-1 flex flex-wrap items-center gap-1.5">
                  {(["LOW", "MODERATE", "HIGH"] as const).map((category) => (
                    <ComplexityChip key={category} category={category} compact />
                  ))}
                  <span className="font-mono text-[10px] text-muted">
                    {summary.distribution.LOW ?? 0} / {summary.distribution.MODERATE ?? 0} / {summary.distribution.HIGH ?? 0}
                  </span>
                </div>
              </div>
              {summary.topClauses.length > 0 ? (
                <div className="min-w-40">
                  <p className="eyebrow text-muted">Hardest clauses</p>
                  <div className="mt-1 flex flex-wrap gap-1">
                    {summary.topClauses.slice(0, 5).map((clause) => (
                      <button
                        key={clause.clauseId}
                        type="button"
                        onClick={() => selectClause(clause.clauseId)}
                        className="rounded-[3px] border-2 border-foreground/70 px-1.5 py-0.5 font-mono text-[10px] font-semibold hover:bg-acid"
                        title={clause.excerpt}
                      >
                        {clause.clauseNumber ?? "—"}
                      </button>
                    ))}
                  </div>
                </div>
              ) : null}
            </div>
            <div className="flex flex-wrap gap-2">
              <a
                href={exportUrl(documentId, "csv")}
                className="inline-flex h-9 items-center gap-1.5 rounded-[8px] border-2 border-foreground/85 bg-card px-3 font-mono text-[11px] font-semibold uppercase tracking-[0.1em] hover:bg-acid"
              >
                <Download className="size-3.5" aria-hidden="true" /> CSV
              </a>
              <a
                href={exportUrl(documentId, "json")}
                className="inline-flex h-9 items-center gap-1.5 rounded-[8px] border-2 border-foreground/85 bg-card px-3 font-mono text-[11px] font-semibold uppercase tracking-[0.1em] hover:bg-acid"
              >
                <FileJson className="size-3.5" aria-hidden="true" /> JSON
              </a>
            </div>
          </div>
        </section>
      ) : null}

      {loadError ? <Alert variant="warning" className="mt-4">{loadError}</Alert> : null}

      <div className="mt-5 grid gap-5 lg:grid-cols-[minmax(0,1fr)_24rem]">
        <div className="flex flex-col gap-4">
          <section className="overflow-hidden rounded-[10px] border-2 border-foreground bg-card">
            <div className="border-b-2 border-foreground px-4 py-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="flex items-center gap-2 font-serif text-xl">
                  <Layers className="size-4 text-accent" aria-hidden="true" /> The agreement
                </h2>
                <div className="flex flex-wrap items-center gap-2">
                  <label className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted" htmlFor="clause-filter">
                    Filter
                  </label>
                  <select
                    id="clause-filter"
                    value={filter}
                    onChange={(event) => setFilter(event.target.value as Filter)}
                    className="h-9 rounded-[6px] border-2 border-foreground/70 bg-card px-2 font-mono text-[11px] focus-visible:border-accent focus-visible:outline-none"
                  >
                    <option value="all">All clauses</option>
                    <option value="moderate">Moderate and high</option>
                    <option value="high">High only</option>
                  </select>
                  <Button variant="outline" size="sm" onClick={jumpToNextHigh}>
                    <ChevronRight className="size-4" aria-hidden="true" /> Next high
                  </Button>
                </div>
              </div>
              <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2">
                <span className="font-mono text-[9px] uppercase tracking-[0.14em] text-muted">Marks</span>
                {(Object.keys(HIGHLIGHT_LABEL) as HighlightType[]).map((type) => (
                  <label key={type} className="inline-flex min-h-8 cursor-pointer items-center gap-1.5 font-mono text-[10px]">
                    <input
                      type="checkbox"
                      className="size-3.5 accent-[var(--accent)]"
                      checked={visibleHighlights[type]}
                      onChange={(event) => setVisibleHighlights((current) => ({ ...current, [type]: event.target.checked }))}
                    />
                    <span className={cn("rounded-[2px] px-1", HIGHLIGHT_CLASS[type])}>{HIGHLIGHT_LABEL[type]}</span>
                  </label>
                ))}
              </div>
            </div>

            <div className="flex flex-col gap-4 p-4">
              {clauses === null ? (
                <Skeleton className="h-64 w-full" />
              ) : (
                <>
                  <details ref={outlineRef} open className="rounded-[6px] border-2 border-foreground/20 bg-surface">
                    <summary className="cursor-pointer px-3 py-2 font-mono text-[10px] font-semibold uppercase tracking-[0.12em]">
                      Clause navigator
                    </summary>
                    <ol className="max-h-64 overflow-auto px-2 pb-2">
                      {clauses.map((clause) => (
                        <li key={clause.id} style={{ paddingLeft: `${Math.min(Math.max(clause.depth - 1, 0), 4) * 0.9}rem` }}>
                          <button
                            type="button"
                            onClick={() => selectClause(clause.id)}
                            aria-current={clause.id === activeId ? "true" : undefined}
                            className={cn(
                              "flex w-full items-center justify-between gap-2 rounded-[3px] px-2 py-1.5 text-left text-sm",
                              clause.id === activeId ? "bg-acid/60 text-foreground" : "hover:bg-muted-background/70",
                            )}
                          >
                            <span className="truncate">
                              <span className="mr-2 font-mono text-[10px] text-muted">{clause.clauseNumber ?? "—"}</span>
                              {clause.heading ?? clause.originalText.slice(0, 60)}
                            </span>
                            {analyses[clause.id] ? (
                              <ComplexityChip category={analyses[clause.id].complexityCategory} compact />
                            ) : null}
                          </button>
                        </li>
                      ))}
                    </ol>
                  </details>

                  {visibleClauses.length === 0 ? (
                    <p className="py-6 text-sm text-muted">No clauses match this filter.</p>
                  ) : (
                    <div className="flex max-h-[72vh] flex-col gap-3 overflow-auto pr-1">
                      {visibleClauses.map((clause) => {
                        const analysis = analyses[clause.id];
                        const highlights = analysis
                          ? analysisHighlights(analysis.features, analysis.detectedTerms)
                              .filter((hit) => visibleHighlights[hit.type])
                          : [];
                        const segments = segmentText(clause.originalText, highlights);
                        const active = clause.id === activeId;
                        return (
                          <section
                            key={clause.id}
                            id={`clause-${clause.id}`}
                            tabIndex={-1}
                            aria-current={active ? "true" : undefined}
                            onClick={() => selectClause(clause.id, false)}
                            className={cn(
                              "cursor-pointer rounded-[6px] border-2 border-l-[5px] px-4 py-3 transition-[background-color,border-color,transform]",
                              active
                                ? "border-foreground bg-acid/20"
                                : "border-foreground/15 border-l-foreground/35 bg-card hover:border-foreground/40 hover:bg-surface",
                            )}
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <div className="flex flex-wrap items-baseline gap-2">
                                {clause.clauseNumber ? (
                                  <span className="rounded-[2px] border border-foreground/60 px-1 font-mono text-[10px] font-semibold">
                                    {clause.clauseNumber}
                                  </span>
                                ) : null}
                                {clause.heading ? <h3 className="font-serif text-lg leading-tight">{clause.heading}</h3> : null}
                              </div>
                              <div className="flex items-center gap-2">
                                {clause.pageNumber ? <span className="font-mono text-[9px] text-muted">p.{clause.pageNumber}</span> : null}
                                {analysis ? <ComplexityChip category={analysis.complexityCategory} compact /> : null}
                              </div>
                            </div>
                            <p className="mt-2 whitespace-pre-wrap font-serif text-[15px] leading-7 text-foreground/90">
                              {segments.map((segment, index) => segment.type ? (
                                <mark key={index} className={cn("bg-transparent", HIGHLIGHT_CLASS[segment.type])}>
                                  {segment.text}
                                </mark>
                              ) : (
                                <span key={index}>{segment.text}</span>
                              ))}
                            </p>
                            {clause.flags.length > 0 ? (
                              <p className="mt-2 font-mono text-[9px] uppercase tracking-[0.1em] text-warning">{clause.flags.join(", ")}</p>
                            ) : null}
                          </section>
                        );
                      })}
                    </div>
                  )}
                </>
              )}
            </div>
          </section>
        </div>

        <aside className="lg:sticky lg:top-24 lg:max-h-[calc(100vh-7rem)] lg:overflow-auto lg:pb-2">
          {selected ? (
            <div className="flex flex-col gap-4">
              <Card>
                <CardHeader className="gap-1 border-b-2 border-foreground/15 pb-3">
                  <p className="font-mono text-[10px] font-semibold uppercase tracking-[0.12em] text-accent">
                    {selected.clauseNumber ?? "Unnumbered"}
                  </p>
                  <CardTitle className="text-xl">{selected.heading ?? "Clause detail"}</CardTitle>
                  <CardDescription>
                    {selectedAnalysis?.lowConfidence
                      ? "Short clause: the linguistic measures are less stable."
                      : `Config ${selectedAnalysis?.configVersion ?? "—"} · ${selectedAnalysis?.processingMs ?? "—"} ms`}
                  </CardDescription>
                </CardHeader>
                <CardContent className="pt-4">
                  <ComplexityGauge
                    score={selectedAnalysis?.complexityScore ?? null}
                    category={selectedAnalysis?.complexityCategory ?? null}
                  />
                  {selectedAnalysis?.scoreUnavailableReason ? (
                    <p className="mt-3 text-sm text-muted">{selectedAnalysis.scoreUnavailableReason}</p>
                  ) : null}
                </CardContent>
              </Card>

              {selectedAnalysis ? (
                <>
                  <Card>
                    <CardHeader>
                      <p className="eyebrow text-muted">Breakdown</p>
                      <CardTitle className="text-base">How this score was calculated</CardTitle>
                    </CardHeader>
                    <CardContent>
                      <details open>
                        <summary className="cursor-pointer font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
                          {selectedAnalysis.scoreBreakdown.length} indicators
                        </summary>
                        <div className="mt-3 flex flex-col gap-3">
                          {selectedAnalysis.scoreBreakdown.map((component) => (
                            <div key={component.indicator}>
                              <div className="flex items-baseline justify-between gap-2">
                                <span className="font-mono text-[10px] uppercase tracking-[0.06em]">{component.indicator}</span>
                                <span className="font-mono text-[10px] tabular-nums text-muted">
                                  {component.normalisedValue.toFixed(1)} × {component.weight.toFixed(2)} = {component.contribution.toFixed(2)}
                                </span>
                              </div>
                              <div className="mt-1 h-2 border border-foreground/30 bg-muted-background">
                                <div className="h-full bg-accent" style={{ width: `${component.normalisedValue}%` }} />
                              </div>
                              <p className="mt-1 text-xs leading-relaxed text-muted">{component.reason}</p>
                            </div>
                          ))}
                        </div>
                      </details>
                      <p className="mt-3 border-t-2 border-dashed border-foreground/20 pt-3 font-mono text-[9px] leading-relaxed text-muted">
                        Final score = sum of contributions / sum of weights.
                      </p>
                    </CardContent>
                  </Card>

                  <Card>
                    <CardHeader><CardTitle className="text-base">Readability</CardTitle></CardHeader>
                    <CardContent className="grid grid-cols-2 gap-3">
                      <div>
                        <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-muted" title="206.835 − 1.015 × words/sentences − 84.6 × syllables/words">
                          Flesch ease
                        </p>
                        <p className="mt-1 font-mono text-2xl tabular-nums">
                          {selectedAnalysis.fleschReadingEase?.toFixed(1) ?? "—"}
                        </p>
                      </div>
                      <div>
                        <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-muted" title="0.39 × words/sentences + 11.8 × syllables/words − 15.59">
                          Flesch–Kincaid
                        </p>
                        <p className="mt-1 font-mono text-2xl tabular-nums">
                          {selectedAnalysis.fleschKincaidGrade?.toFixed(1) ?? "—"}
                        </p>
                      </div>
                      <p className="col-span-2 border-t border-foreground/15 pt-2 text-xs leading-relaxed text-muted">
                        General-prose measures, not calibrated on legal drafting; unstable on short clauses.
                      </p>
                    </CardContent>
                  </Card>

                  {selectedAnalysis.detectedTerms.length > 0 ? (
                    <Card>
                      <CardHeader><CardTitle className="text-base">Legal terms</CardTitle></CardHeader>
                      <CardContent className="flex flex-col gap-3">
                        {selectedAnalysis.detectedTerms.map((term) => (
                          <div key={term.id} className="border-b border-foreground/10 pb-3 last:border-0 last:pb-0">
                            <div className="flex items-center justify-between gap-2">
                              <p className="text-sm font-semibold capitalize">{term.term}</p>
                              <Badge variant="secondary">{term.category.replaceAll("_", " ").toLowerCase()}</Badge>
                            </div>
                            <p className="mt-1 text-xs leading-relaxed text-muted">{term.definition}</p>
                          </div>
                        ))}
                      </CardContent>
                    </Card>
                  ) : null}

                  {selectedAnalysis.warnings.length > 0 ? (
                    <Card>
                      <CardHeader><CardTitle className="text-base">Structural warnings</CardTitle></CardHeader>
                      <CardContent>
                        <ul className="flex flex-col gap-2">
                          {selectedAnalysis.warnings.map((warning) => (
                            <li key={warning.type + warning.message} className="flex gap-2 text-sm">
                              <span className="mt-1.5 size-1.5 shrink-0 bg-warning" aria-hidden="true" />
                              <span>{warning.message}</span>
                            </li>
                          ))}
                        </ul>
                      </CardContent>
                    </Card>
                  ) : null}

                  <Card>
                    <CardHeader><CardTitle className="text-base">Why this is difficult</CardTitle></CardHeader>
                    <CardContent>
                      <p className="text-sm leading-relaxed">
                        {selectedAnalysis.explanation?.whyHard ?? "No explanation was stored for this clause."}
                      </p>
                    </CardContent>
                  </Card>

                  <InterpretationPanel
                    explanation={selectedAnalysis.explanation}
                    mode={mode}
                    onMode={setMode}
                  />

                  <Card>
                    <CardHeader>
                      <CardTitle className="flex items-center gap-2 text-base">
                        <Star className="size-4 text-accent" aria-hidden="true" /> Your difficulty rating
                      </CardTitle>
                      <CardDescription>Used for research; one rating per clause per account.</CardDescription>
                    </CardHeader>
                    <CardContent className="flex flex-col gap-3">
                      <div className="flex gap-1" role="group" aria-label="Difficulty rating from 1 to 5">
                        {[1, 2, 3, 4, 5].map((value) => (
                          <button
                            key={value}
                            type="button"
                            aria-label={`${value} of 5`}
                            aria-pressed={rating === value}
                            onClick={() => setRating(value)}
                            className={cn(
                              "grid size-9 place-items-center rounded-[4px] border-2 font-mono text-sm font-semibold transition-colors",
                              rating >= value
                                ? "border-foreground bg-acid"
                                : "border-foreground/25 text-muted hover:border-foreground/60",
                            )}
                          >
                            {value}
                          </button>
                        ))}
                      </div>
                      <label className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted" htmlFor="rating-notes">
                        Notes (optional)
                      </label>
                      <textarea
                        id="rating-notes"
                        value={notes}
                        onChange={(event) => setNotes(event.target.value)}
                        maxLength={2000}
                        rows={2}
                        className="w-full rounded-[6px] border-2 border-foreground/70 bg-card px-3 py-2 text-sm focus-visible:border-accent focus-visible:outline-none"
                        placeholder="Why this rating?"
                      />
                      <Button size="sm" onClick={handleRate} disabled={savingRating || rating < 1}>
                        {savingRating ? "Saving…" : "Save rating"}
                      </Button>
                    </CardContent>
                  </Card>

                  <details className="rounded-[6px] border-2 border-foreground/25 bg-card px-4 py-3 text-sm">
                    <summary className="flex cursor-pointer items-center gap-2 font-mono text-[10px] font-semibold uppercase tracking-[0.1em]">
                      <HelpCircle className="size-3.5" aria-hidden="true" /> Keyboard shortcuts
                    </summary>
                    <dl className="mt-2 grid grid-cols-2 gap-1 text-xs text-muted">
                      <dt><kbd className="rounded border border-foreground/40 px-1 font-mono">j</kbd></dt><dd>Next clause</dd>
                      <dt><kbd className="rounded border border-foreground/40 px-1 font-mono">k</kbd></dt><dd>Previous clause</dd>
                    </dl>
                  </details>
                </>
              ) : (
                <Card><CardContent className="py-6 text-sm text-muted">Loading this clause’s analysis…</CardContent></Card>
              )}
            </div>
          ) : (
            <Card><CardContent className="py-6 text-sm text-muted">Select a clause to see its analysis.</CardContent></Card>
          )}
        </aside>
      </div>
    </div>
  );
}

export function InterpretationPanel({ explanation, mode, onMode }: {
  explanation: Explanation | null;
  mode: InterpretationMode;
  onMode: (mode: InterpretationMode) => void;
}) {
  return (
    <Card>
      <CardHeader>
        <p className="eyebrow text-muted">Plain language</p>
        <CardTitle className="text-base">Interpretation, on its own page</CardTitle>
        <CardDescription>
          Shown separately from the original. Informational only, not legally authoritative.
        </CardDescription>
        <div className="flex flex-wrap gap-1 pt-2" role="group" aria-label="Interpretation view">
          {(["original", "interpretation", "compare"] as const).map((value) => (
            <Button
              key={value}
              type="button"
              size="sm"
              variant={mode === value ? "default" : "outline"}
              aria-pressed={mode === value}
              onClick={() => onMode(value)}
            >
              {value === "original" ? "Original" : value === "interpretation" ? "Interpretation" : "Compare"}
            </Button>
          ))}
        </div>
      </CardHeader>
      <CardContent className="flex flex-col gap-3">
        {explanation === null ? (
          <p className="text-sm text-muted">No explanation is stored for this clause.</p>
        ) : (
          <>
            {mode !== "interpretation" ? (
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.12em] text-muted">Original wording</p>
                <p className="mt-1 whitespace-pre-wrap font-serif text-sm leading-7">
                  {explanation.simplifiedText === null
                    ? "The original wording is the safe version: no simplification was offered."
                    : "Original wording is shown in the agreement text on the left."}
                </p>
              </div>
            ) : null}
            {mode !== "original" ? (
              <div>
                <p className="font-mono text-[9px] uppercase tracking-[0.12em] text-muted">Interpretation</p>
                {explanation.simplifiedText ? (
                  <p className="mt-1 whitespace-pre-wrap rounded-[4px] border-2 border-foreground/70 bg-acid/15 p-3 text-sm leading-7">
                    {explanation.simplifiedText}
                  </p>
                ) : (
                  <Alert variant="warning">
                    <div>
                      <p className="font-medium">No simplification was offered for this clause.</p>
                      <ul className="mt-1 list-disc pl-5 text-xs">
                        {explanation.preservationReasons.map((reason) => <li key={reason}>{reason}</li>)}
                      </ul>
                    </div>
                  </Alert>
                )}
              </div>
            ) : null}
            <p className="font-mono text-[9px] font-semibold uppercase leading-relaxed tracking-[0.08em] text-danger">
              {explanation.disclaimer}
            </p>
            <p className="font-mono text-[9px] uppercase tracking-[0.1em] text-muted">Generated by {explanation.generatedBy}</p>
          </>
        )}
      </CardContent>
    </Card>
  );
}

function BackLink() {
  return (
    <Link href="/documents" className="inline-flex w-fit items-center gap-1.5 font-mono text-[10px] font-semibold uppercase tracking-[0.12em] text-muted hover:text-foreground">
      <ArrowLeft className="size-3.5" aria-hidden="true" /> All documents
    </Link>
  );
}

function AnalysisSkeleton() {
  return (
    <div className="wrap flex flex-col gap-4 py-10" aria-busy="true" aria-label="Loading analysis">
      <Skeleton className="h-4 w-32" />
      <Skeleton className="h-12 w-80" />
      <Skeleton className="h-24 w-full" />
      <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_24rem]">
        <Skeleton className="h-96" />
        <Skeleton className="h-96" />
      </div>
    </div>
  );
}
