"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { ArrowDownUp, ArrowUpRight, RefreshCw, Search, Trash2 } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { ComplexityChip } from "@/components/complexity";
import { StatusBadge } from "@/components/status-badge";
import { useToast } from "@/components/toast-provider";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { getDocumentSummary } from "@/lib/api/analysis";
import { ApiClientError } from "@/lib/api/client";
import { deleteDocument, listDocuments, type DocumentPage } from "@/lib/api/documents";
import type { ComplexityCategory, DocumentAnalysisSummary } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

const PAGE_SIZE = 10;

export default function DocumentsPage() {
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const { notify } = useToast();
  const [result, setResult] = useState<DocumentPage | null>(null);
  const [summaries, setSummaries] = useState<Record<string, DocumentAnalysisSummary | null>>({});
  const [page, setPage] = useState(1);
  const [search, setSearch] = useState("");
  const [searchInput, setSearchInput] = useState("");
  const [sort, setSort] = useState<"uploadedAt" | "title">("uploadedAt");
  const [direction, setDirection] = useState<"asc" | "desc">("desc");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!authLoading && !user) {
      router.replace("/login?next=/documents");
    }
  }, [authLoading, user, router]);

  useEffect(() => {
    if (!user) {
      return;
    }
    const controller = new AbortController();
    listDocuments(page, PAGE_SIZE, search, controller.signal, sort, direction)
      .then(async (data) => {
        if (controller.signal.aborted) {
          return;
        }
        setResult(data);
        setError(null);
        setLoading(false);
        const entries = await Promise.all(data.items.map(async (document) => {
          try {
            return [document.id, await getDocumentSummary(document.id, controller.signal)] as const;
          } catch {
            return [document.id, null] as const;
          }
        }));
        if (!controller.signal.aborted) {
          setSummaries(Object.fromEntries(entries));
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof ApiClientError ? cause.message : "Could not load your documents.");
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [user, page, search, sort, direction, reloadKey]);

  async function handleDelete(id: string, title: string) {
    if (!window.confirm(`Delete “${title}” permanently? This removes the file, clauses and all analysis results.`)) {
      return;
    }
    setDeleting(id);
    try {
      await deleteDocument(id);
      notify("Document deleted.", "success");
      setSummaries((current) => {
        const next = { ...current };
        delete next[id];
        return next;
      });
      setReloadKey((key) => key + 1);
    } catch (cause) {
      notify(cause instanceof ApiClientError ? cause.message : "The document could not be deleted.", "error");
    } finally {
      setDeleting(null);
    }
  }

  if (authLoading || (loading && !result)) {
    return (
      <div className="wrap flex flex-col gap-3 py-10" aria-busy="true">
        <Skeleton className="h-12 w-72" />
        {[0, 1, 2, 3].map((i) => <Skeleton key={i} className="h-16 w-full" />)}
      </div>
    );
  }

  const items = result?.items ?? [];
  const meta = result?.page ?? null;
  const category = (value: number | null): ComplexityCategory | null =>
    value === null ? null : value < 35 ? "LOW" : value <= 65 ? "MODERATE" : "HIGH";

  return (
    <div className="wrap py-10 sm:py-12">
      <header className="flex flex-wrap items-end justify-between gap-5 border-b-2 border-foreground pb-6">
        <div>
          <p className="eyebrow text-muted">02 / Archive</p>
          <h1 className="display mt-3 text-4xl sm:text-5xl">The filing cabinet.</h1>
          <p className="mt-2 max-w-xl text-sm leading-relaxed text-muted">
            Every document you have put through the lens. Open an analysis, or remove one for good.
          </p>
        </div>
        <Button onClick={() => router.push("/upload")}>New document</Button>
      </header>

      <form
        className="mt-6 flex flex-wrap items-center gap-2 rounded-[8px] border-2 border-foreground bg-card p-3"
        onSubmit={(event) => {
          event.preventDefault();
          setPage(1);
          setSearch(searchInput);
        }}
      >
        <div className="relative min-w-56 flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden="true" />
          <Input
            aria-label="Search documents by title"
            className="border-transparent pl-9 hover:border-foreground/30"
            value={searchInput}
            onChange={(event) => setSearchInput(event.target.value)}
            placeholder="Search by title"
          />
        </div>
        <Button type="submit" variant="outline">Search</Button>
        <Button
          type="button"
          variant="outline"
          onClick={() => {
            setPage(1);
            setSort((current) => current === "title" ? "uploadedAt" : "title");
            setDirection((current) => current === "asc" ? "desc" : "asc");
          }}
        >
          <ArrowDownUp className="size-4" aria-hidden="true" />
          {sort === "title" ? "Title" : "Date"} · {direction === "asc" ? "A→Z" : "Z→A"}
        </Button>
      </form>

      {error ? (
        <Alert variant="danger" className="mt-5">
          <div className="flex items-center justify-between gap-3">
            <span>{error}</span>
            <Button variant="outline" size="sm" onClick={() => setReloadKey((key) => key + 1)}>
              <RefreshCw className="size-4" aria-hidden="true" /> Try again
            </Button>
          </div>
        </Alert>
      ) : null}

      {!loading && items.length === 0 ? (
        <div className="mt-5 rounded-[10px] border-2 border-dashed border-foreground/50 bg-card/60 px-6 py-12">
          <p className="eyebrow text-muted">Empty drawer</p>
          <h2 className="display mt-2 text-3xl">No documents match this search.</h2>
          <p className="mt-2 text-sm text-muted">Upload one to begin, or clear the search.</p>
          <Button className="mt-5" onClick={() => router.push("/upload")}>Upload a document</Button>
        </div>
      ) : (
        <div className="mt-5 overflow-x-auto rounded-[10px] border-2 border-foreground bg-card">
          <table className="w-full min-w-[46rem] text-left text-sm">
            <caption className="sr-only">Your documents</caption>
            <thead className="bg-muted-background/60">
              <tr className="border-b-2 border-foreground">
                <th scope="col" className="px-4 py-3 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Title</th>
                <th scope="col" className="px-4 py-3 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Uploaded</th>
                <th scope="col" className="px-4 py-3 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Clauses</th>
                <th scope="col" className="px-4 py-3 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Complexity</th>
                <th scope="col" className="px-4 py-3 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Status</th>
                <th scope="col" className="px-4 py-3"><span className="sr-only">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              {items.map((document) => {
                const summary = summaries[document.id];
                return (
                  <tr key={document.id} className="border-b border-foreground/15 transition-colors last:border-0 hover:bg-acid/20">
                    <td className="max-w-64 px-4 py-3.5">
                      <Link href={`/documents/${document.id}`} className="font-medium underline-offset-4 hover:text-accent hover:underline">
                        {document.title}
                      </Link>
                      <p className="mt-0.5 truncate font-mono text-[10px] text-muted">{document.originalFilename ?? "Pasted text"}</p>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 font-mono text-[11px] text-muted">{formatDateTime(document.uploadedAt)}</td>
                    <td className="px-4 py-3.5 font-mono text-[12px] tabular-nums">{summary ? summary.clauseCount : "—"}</td>
                    <td className="px-4 py-3.5">
                      {summary === undefined ? <Skeleton className="h-5 w-20" /> : (
                        <ComplexityChip
                          category={category(summary?.overallComplexity ?? null)}
                          compact
                        />
                      )}
                    </td>
                    <td className="px-4 py-3.5"><StatusBadge status={document.processingStatus} /></td>
                    <td className="px-4 py-3.5">
                      <div className="flex items-center justify-end gap-1">
                        <Link
                          href={`/documents/${document.id}`}
                          aria-label={`Open ${document.title}`}
                          className="inline-flex size-9 items-center justify-center rounded-[4px] text-muted transition-colors hover:bg-acid hover:text-foreground"
                        >
                          <ArrowUpRight className="size-4" aria-hidden="true" />
                        </Link>
                        <button
                          type="button"
                          aria-label={`Delete ${document.title}`}
                          disabled={deleting === document.id}
                          onClick={() => handleDelete(document.id, document.title)}
                          className="inline-flex size-9 items-center justify-center rounded-[4px] text-muted transition-colors hover:bg-danger-soft hover:text-danger disabled:opacity-50"
                        >
                          <Trash2 className="size-4" aria-hidden="true" />
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {meta && meta.totalPages > 1 ? (
        <div className="mt-4 flex items-center justify-between gap-3 border-t-2 border-foreground/20 pt-4">
          <p className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
            Page {meta.page} of {meta.totalPages} · {meta.totalElements} documents
          </p>
          <div className="flex gap-2">
            <Button variant="outline" size="sm" disabled={page <= 1} onClick={() => setPage((p) => p - 1)}>Previous</Button>
            <Button variant="outline" size="sm" disabled={page >= meta.totalPages} onClick={() => setPage((p) => p + 1)}>Next</Button>
          </div>
        </div>
      ) : null}
    </div>
  );
}
