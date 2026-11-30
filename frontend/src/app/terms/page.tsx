"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { RefreshCw, Search } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Skeleton } from "@/components/ui/skeleton";
import { ApiClientError } from "@/lib/api/client";
import { listTerms, type LegalTermPage } from "@/lib/api/terms";

const PAGE_SIZE = 20;

const CATEGORIES = [
  "LIABILITY",
  "DISPUTE_RESOLUTION",
  "OBLIGATION",
  "TERMINATION",
  "LATIN_ARCHAIC",
  "PROPERTY",
  "PAYMENT",
  "REMEDY",
  "RIGHT",
  "CONDITION",
  "STRUCTURE",
  "GENERAL",
];

function categoryLabel(category: string): string {
  return category
    .toLowerCase()
    .split("_")
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(" ");
}

export default function TermsPage() {
  const router = useRouter();
  const { user, loading: authLoading } = useAuth();
  const [page, setPage] = useState(1);
  const [searchInput, setSearchInput] = useState("");
  const [search, setSearch] = useState("");
  const [category, setCategory] = useState("");
  const [result, setResult] = useState<LegalTermPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!user) {
      return;
    }
    const controller = new AbortController();
    listTerms(page, PAGE_SIZE, search, category, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setResult(data);
          setError(null);
          setLoading(false);
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof ApiClientError ? cause.message : "Could not load the legal terms.");
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [user, page, search, category, reloadKey]);

  if (authLoading) {
    return <TermsSkeleton />;
  }

  if (!user) {
    return (
      <div className="wrap py-16">
        <div className="mx-auto max-w-lg rounded-[10px] border-2 border-foreground bg-card p-8 shadow-[6px_6px_0_0_var(--foreground)]">
          <p className="eyebrow text-muted">Dictionary</p>
          <h1 className="display mt-3 text-3xl">Sign in to read the shelf.</h1>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            The legal-terms browser is available to signed-in accounts.
          </p>
          <Button className="mt-6" onClick={() => router.push("/login")}>Sign in</Button>
        </div>
      </div>
    );
  }

  const meta = result?.page ?? null;
  const items = result?.items ?? [];

  return (
    <div className="wrap py-10 sm:py-12">
      <header className="border-b-2 border-foreground pb-6">
        <p className="eyebrow text-muted">06 / Dictionary</p>
        <h1 className="display mt-3 text-4xl sm:text-5xl">A dictionary with a spine.</h1>
        <p className="mt-3 max-w-2xl text-sm leading-relaxed text-muted">
          General plain-English meanings for common legal terms. They may differ in your agreement,
          and this is not legal advice.
        </p>
      </header>

      <form
        className="mt-6 flex flex-wrap items-end gap-3 rounded-[8px] border-2 border-foreground bg-card p-4"
        onSubmit={(event) => {
          event.preventDefault();
          setPage(1);
          setSearch(searchInput);
        }}
      >
        <div className="flex min-w-56 flex-1 flex-col gap-1.5">
          <Label htmlFor="term-search">Search</Label>
          <div className="relative">
            <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted" aria-hidden="true" />
            <Input
              id="term-search"
              className="pl-9"
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder="e.g. indemnification"
            />
          </div>
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="term-category">Category</Label>
          <select
            id="term-category"
            value={category}
            onChange={(event) => {
              setPage(1);
              setCategory(event.target.value);
            }}
            className="h-11 rounded-[8px] border-2 border-foreground/70 bg-card px-3 text-sm focus-visible:border-accent focus-visible:outline-none"
          >
            <option value="">All categories</option>
            {CATEGORIES.map((value) => (
              <option key={value} value={value}>{categoryLabel(value)}</option>
            ))}
          </select>
        </div>
        <Button type="submit">
          <Search className="size-4" aria-hidden="true" />
          Search
        </Button>
      </form>

      {error ? (
        <div className="mt-5 flex flex-col gap-3">
          <Alert variant="danger">{error}</Alert>
          <div>
            <Button variant="outline" size="sm" onClick={() => setReloadKey((key) => key + 1)}>
              <RefreshCw className="size-4" aria-hidden="true" />
              Try again
            </Button>
          </div>
        </div>
      ) : null}

      {loading && !result ? (
        <div className="mt-6 grid gap-3" aria-busy="true">
          {[0, 1, 2].map((index) => <Skeleton key={index} className="h-32 w-full" />)}
        </div>
      ) : null}

      {!loading && result && items.length === 0 ? (
        <div className="mt-6 rounded-[10px] border-2 border-dashed border-foreground/50 bg-card/60 px-6 py-12">
          <p className="eyebrow text-muted">No match</p>
          <h2 className="display mt-2 text-3xl">No terms match that search and category.</h2>
        </div>
      ) : null}

      <ul className="mt-6 grid gap-3">
        {items.map((term, index) => (
          <li key={term.id}>
            <div className="group rounded-[8px] border-2 border-foreground/85 bg-card px-5 py-4 transition-[box-shadow,transform] hover:-translate-y-0.5 hover:shadow-[3px_3px_0_0_var(--foreground)]">
              <div className="flex flex-wrap items-baseline justify-between gap-2">
                <div className="flex items-baseline gap-3">
                  <span className="font-mono text-[9px] text-muted">{String(index + 1).padStart(2, "0")}</span>
                  <h2 className="font-serif text-2xl capitalize leading-tight">{term.term}</h2>
                </div>
                <Badge variant="secondary">{categoryLabel(term.category)}</Badge>
              </div>
              <p className="mt-2 text-sm leading-relaxed text-foreground/85">{term.plainMeaning}</p>
              {term.exampleUsage ? (
                <p className="mt-2 border-l-2 border-foreground/25 pl-3 text-sm leading-relaxed text-muted">
                  <span className="font-mono text-[9px] uppercase tracking-[0.1em]">Example / </span>
                  {term.exampleUsage}
                </p>
              ) : null}
              {term.aliases.length > 0 ? (
                <p className="mt-2 font-mono text-[10px] uppercase tracking-[0.08em] text-muted">
                  Also: {term.aliases.join(", ")}
                </p>
              ) : null}
            </div>
          </li>
        ))}
      </ul>

      {meta && meta.totalPages > 1 ? (
        <div className="mt-5 flex items-center justify-between gap-3 border-t-2 border-foreground/20 pt-4">
          <p className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
            Page {meta.page} of {meta.totalPages} · {meta.totalElements} terms
          </p>
          <div className="flex gap-2">
            <Button
              variant="outline"
              size="sm"
              disabled={page <= 1 || loading}
              onClick={() => setPage((current) => Math.max(1, current - 1))}
            >
              Previous
            </Button>
            <Button
              variant="outline"
              size="sm"
              disabled={page >= meta.totalPages || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </Button>
          </div>
        </div>
      ) : null}
    </div>
  );
}

function TermsSkeleton() {
  return (
    <div className="wrap flex flex-col gap-6 py-10" aria-busy="true" aria-label="Loading legal terms">
      <Skeleton className="h-12 w-72" />
      <Skeleton className="h-5 w-full max-w-2xl" />
      <Skeleton className="h-20 w-full max-w-xl" />
      <div className="grid gap-3">
        {[0, 1, 2].map((index) => <Skeleton key={index} className="h-28 w-full" />)}
      </div>
    </div>
  );
}
