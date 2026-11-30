"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { AlertTriangle, ArrowRight, CheckCircle2, FileText, RotateCw } from "lucide-react";

import { StatusBadge, isProcessing } from "@/components/status-badge";
import { Alert } from "@/components/ui/alert";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiClientError } from "@/lib/api/client";
import { getDocumentText, retryDocument } from "@/lib/api/documents";
import type { DocumentText } from "@/lib/api/types";
import { useDocumentPolling } from "@/lib/use-document-polling";

interface ProcessingPanelProps {
  documentId: string;
  title?: string;
  onReset?: () => void;
}

const STAGES = ["Upload", "Extract", "Segment", "Analyse"];

export function ProcessingPanel({ documentId, title, onReset }: ProcessingPanelProps) {
  const { document, loading, error, reload } = useDocumentPolling(documentId);
  const [text, setText] = useState<DocumentText | null>(null);
  const [textError, setTextError] = useState<string | null>(null);
  const [retrying, setRetrying] = useState(false);
  const [retryError, setRetryError] = useState<string | null>(null);

  const settled = document?.settled ?? false;
  const status = document?.processingStatus ?? null;

  useEffect(() => {
    if (!settled || status === "FAILED") {
      return;
    }
    const controller = new AbortController();
    getDocumentText(documentId, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setText(data);
          setTextError(null);
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setTextError(cause instanceof ApiClientError
            ? cause.message
            : "Could not load the extracted text.");
        }
      });
    return () => controller.abort();
  }, [documentId, settled, status]);

  async function handleRetry() {
    setRetrying(true);
    setRetryError(null);
    try {
      await retryDocument(documentId);
      setText(null);
      reload();
    } catch (cause) {
      setRetryError(cause instanceof ApiClientError ? cause.message : "The retry could not be started.");
    } finally {
      setRetrying(false);
    }
  }

  if (loading && !document) {
    return (
      <Card>
        <CardHeader>
          <CardTitle className="text-base">Run sheet</CardTitle>
          <CardDescription>Extracting text and checking the result…</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          <Skeleton className="h-5 w-40" />
          <Skeleton className="h-24 w-full" />
        </CardContent>
      </Card>
    );
  }

  if (error && !document) {
    return (
      <Alert variant="danger">
        <div className="flex flex-col gap-2">
          <p className="font-medium">We could not load the processing status.</p>
          <p>{error}</p>
        </div>
      </Alert>
    );
  }

  if (!document) {
    return null;
  }

  const failed = document.processingStatus === "FAILED";
  const stage = document.processingStatus === "UPLOADED" ? 0
    : document.processingStatus === "EXTRACTING" ? 1
    : document.processingStatus === "EXTRACTED" ? 2
    : document.processingStatus === "SEGMENTING" ? 3
    : document.processingStatus === "SEGMENTED" ? 4
    : 5;

  return (
    <Card aria-live="polite">
      <CardHeader>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="eyebrow text-muted">Run sheet</p>
            <CardTitle className="mt-1 text-base">{title ?? document.title}</CardTitle>
            <CardDescription>
              {failed
                ? "The pipeline stopped before extraction finished."
                : document.settled
                  ? "Extraction finished. The stored text is ready for the next stage."
                  : "Running in the background. This panel updates itself."}
            </CardDescription>
          </div>
          <StatusBadge status={document.processingStatus} />
        </div>
      </CardHeader>
      <CardContent className="flex flex-col gap-4">
        <ol className="grid grid-cols-4 gap-2" aria-label="Processing stages">
          {STAGES.map((label, index) => {
            const done = stage > index || document.processingStatus === "COMPLETED";
            const current = !done && stage === index;
            return (
              <li key={label} className="flex flex-col gap-1.5">
                <span
                  className={
                    done
                      ? "h-2 w-full rounded-[1px] border border-foreground bg-acid"
                      : current
                        ? "h-2 w-full rounded-[1px] border border-foreground bg-accent"
                        : "h-2 w-full rounded-[1px] border border-foreground/25 bg-muted-background"
                  }
                />
                <span className={done || current ? "font-mono text-[10px] uppercase tracking-[0.1em]" : "font-mono text-[10px] uppercase tracking-[0.1em] text-muted"}>
                  {String(index + 1).padStart(2, "0")} {label}
                </span>
              </li>
            );
          })}
        </ol>

        {failed ? (
          <Alert variant="danger">
            <div className="flex gap-3">
              <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
              <div>
                <p className="font-medium">This document could not be processed</p>
                <p className="mt-1">{document.failureReason ?? "Processing failed. Please try again."}</p>
              </div>
            </div>
          </Alert>
        ) : null}

        {retryError ? <Alert variant="danger">{retryError}</Alert> : null}

        {document.settled && !failed ? (
          <>
            <div className="flex flex-wrap gap-x-6 gap-y-2 font-mono text-[11px] text-muted">
              <span className="inline-flex items-center gap-1.5 text-foreground">
                <CheckCircle2 className="size-4 text-success" aria-hidden="true" />
                {(text?.extraction.wordCount ?? document.extraction?.wordCount ?? 0).toLocaleString("en-GB")} words
              </span>
              <span>{(text?.extraction.charCount ?? document.extraction?.charCount ?? 0).toLocaleString("en-GB")} characters</span>
              {document.pageCount ? <span>{document.pageCount} pages</span> : null}
              <span>method: {text?.extraction.method ?? document.extraction?.method ?? "unknown"}</span>
            </div>
            {text?.text ? (
              <div className="rounded-[6px] border-2 border-foreground/80 bg-surface p-4">
                <h3 className="flex items-center gap-2 font-mono text-[10px] font-semibold uppercase tracking-[0.14em]">
                  <FileText className="size-3.5 text-muted" aria-hidden="true" />
                  Extracted text preview
                </h3>
                <pre className="mt-3 max-h-64 overflow-auto whitespace-pre-wrap break-words font-sans text-sm leading-relaxed text-foreground/90">
                  {text.text.slice(0, 900)}
                  {text.text.length > 900 ? "\n…" : ""}
                </pre>
              </div>
            ) : textError ? (
              <Alert variant="warning">{textError}</Alert>
            ) : (
              <Skeleton className="h-20 w-full" />
            )}
          </>
        ) : null}

        {isProcessing(document.processingStatus) ? (
          <div className="rounded-[6px] border-l-4 border-accent bg-accent-soft/50 px-4 py-3 text-sm text-foreground/80">
            {document.processingStatus === "UPLOADED"
              ? "Queued for extraction."
              : "Reading the document and normalising whitespace. This usually takes a few seconds."}
          </div>
        ) : null}

        <div className="flex flex-wrap gap-2">
          <Link
            href={`/documents/${document.id}`}
            className={buttonVariants({ variant: document.processingStatus === "COMPLETED" ? "default" : "outline", size: "sm" })}
          >
            {document.processingStatus === "COMPLETED" ? "Open analysis" : "Open document"}
            <ArrowRight className="size-4" aria-hidden="true" />
          </Link>
          {failed ? (
            <Button variant="outline" size="sm" onClick={handleRetry} disabled={retrying}>
              <RotateCw className={retrying ? "size-4 animate-spin" : "size-4"} aria-hidden="true" />
              {retrying ? "Retrying…" : "Retry"}
            </Button>
          ) : null}
          {onReset ? (
            <Button variant="ghost" size="sm" onClick={onReset}>
              Add another
            </Button>
          ) : null}
        </div>
      </CardContent>
    </Card>
  );
}
