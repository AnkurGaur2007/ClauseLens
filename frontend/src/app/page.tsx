"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import {
  ArrowRight,
  ArrowUpRight,
  Check,
  FileSearch,
  ScanText,
  ShieldCheck,
  X,
} from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { buttonVariants } from "@/components/ui/button";
import { getMethodology } from "@/lib/api/analysis";
import type { Methodology } from "@/lib/api/types";
import { APP_NAME } from "@/lib/app-config";

const WILL = [
  "Split an agreement into ordered, numbered clauses.",
  "Score five linguistic indicators and weight them.",
  "Show the arithmetic behind every single score.",
  "Withhold a simplification that drops a number or a condition.",
];

const WONT = [
  "Call a clause illegal, unfair or unenforceable.",
  "Replace a lawyer, or make the decision for you.",
  "Read a scanned page: there is no OCR here.",
  "Quietly rewrite the original text in place.",
];

const INDICATOR_NAMES = [
  "Sentence length",
  "Vocabulary",
  "Legal jargon",
  "Structural",
  "Reference clarity",
];

const PIPELINE = [
  { step: "01", code: "UPLOAD", title: "Bring the file", body: "PDF, DOCX or pasted text. The type is checked from the bytes, not the filename." },
  { step: "02", code: "EXTRACT", title: "Lift the text", body: "Pages are mapped, whitespace is normalised, and nothing is summarised away." },
  { step: "03", code: "SEGMENT", title: "Cut the clauses", body: "Numbered clauses, nested lists and headings keep their order and depth." },
  { step: "04", code: "ANALYZE", title: "Score and explain", body: "Every clause gets a breakdown, warnings and a guarded plain-language reading." },
];

function prettyIndicator(name: string) {
  return name
    .replace(/([a-z])([A-Z])/g, "$1 $2")
    .replace(/^./, (character) => character.toUpperCase());
}

function RubricSkeleton() {
  return (
    <ul className="flex flex-col gap-3" aria-hidden="true">
      {[72, 58, 66, 90, 44].map((width, index) => (
        <li key={index}>
          <div className="flex items-center justify-between gap-3">
            <span className="h-3 w-28 animate-pulse rounded-sm bg-muted-background" />
            <span className="h-3 w-8 animate-pulse rounded-sm bg-muted-background" />
          </div>
          <div className="mt-1.5 h-1.5 bg-muted-background">
            <div className="h-full bg-border" style={{ width: `${width}%` }} />
          </div>
        </li>
      ))}
    </ul>
  );
}

export default function LandingPage() {
  const { user } = useAuth();
  const [rubric, setRubric] = useState<Methodology | null>(null);
  const [rubricFailed, setRubricFailed] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    getMethodology(controller.signal)
      .then((value) => {
        if (!controller.signal.aborted) {
          setRubric(value);
        }
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setRubricFailed(true);
        }
      });
    return () => controller.abort();
  }, []);

  const weightSum = rubric
    ? rubric.indicators.reduce((total, indicator) => total + indicator.weight, 0)
    : null;

  return (
    <div>
      <section className="dot-grid border-b-2 border-foreground">
        <div className="wrap grid items-start gap-12 py-14 lg:grid-cols-[1.15fr_0.85fr] lg:py-20">
          <div className="enter max-w-2xl">
            <div className="flex flex-wrap items-center gap-3">
              <span className="stamp">Research instrument</span>
              <span className="eyebrow text-muted">Contract readability · not legal advice</span>
            </div>

            <h1 className="display mt-7 text-[3rem] leading-[0.94] sm:text-6xl xl:text-[5.1rem]">
              A readability lab for the <span className="marker">fine print</span>.
            </h1>

            <p className="mt-6 max-w-xl text-lg leading-relaxed text-foreground/80">
              Upload a tenancy agreement, a contract of employment or a wall of terms. {APP_NAME}
              {" "}splits it into clauses, scores each one from 0 to 100 for linguistic complexity,
              and points at the exact wording that moved the number.
            </p>

            <p className="mt-4 max-w-xl border-l-4 border-foreground pl-4 text-sm font-medium leading-relaxed">
              It explains the writing. It never rules on the law.
            </p>

            <div className="mt-8 flex flex-wrap items-center gap-3">
              <Link href={user ? "/upload" : "/register"} className={buttonVariants({ size: "lg" })}>
                {user ? "Analyse an agreement" : "Start with an agreement"}
                <ArrowRight className="size-4" aria-hidden="true" />
              </Link>
              <Link
                href="/methodology"
                className={buttonVariants({ variant: "outline", size: "lg" })}
              >
                Read the method
                <ArrowUpRight className="size-4" aria-hidden="true" />
              </Link>
            </div>

            <dl className="mt-10 grid max-w-lg grid-cols-3 gap-3 border-t-2 border-foreground/20 pt-4">
              {[
                ["Five", "indicators"],
                ["One", "reproducible score"],
                ["Zero", "legal verdicts"],
              ].map(([value, label]) => (
                <div key={label}>
                  <dt className="font-mono text-[10px] uppercase tracking-[0.14em] text-muted">{label}</dt>
                  <dd className="mt-1 font-serif text-2xl leading-none">{value}</dd>
                </div>
              ))}
            </dl>
          </div>

          <div className="enter-late relative mt-2 lg:mt-6">
            <div className="rounded-[10px] border-2 border-foreground bg-card shadow-[7px_7px_0_0_var(--foreground)]">
              <div className="flex items-center justify-between gap-3 border-b-2 border-foreground px-4 py-3">
                <span className="eyebrow inline-flex items-center gap-2">
                  <span className="size-2 rounded-full border border-foreground bg-acid" aria-hidden="true" />
                  Live rubric
                </span>
                <span className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
                  config {rubric?.configVersion ?? "—"}
                </span>
              </div>

              <div className="p-4">
                <p className="font-mono text-[10px] uppercase leading-relaxed tracking-[0.12em] text-muted">
                  Five indicators, weighted. Higher is denser.
                </p>

                <div className="mt-4">
                  {rubric ? (
                    <ul className="flex flex-col gap-3">
                      {rubric.indicators.map((indicator) => (
                        <li key={indicator.name}>
                          <div className="flex items-baseline justify-between gap-3">
                            <span className="font-mono text-[11px] font-medium uppercase tracking-[0.07em]">
                              {prettyIndicator(indicator.name)}
                            </span>
                            <span className="font-mono text-[11px] tabular-nums text-muted">
                              {indicator.weight.toFixed(2)}
                            </span>
                          </div>
                          <div className="mt-1.5 h-1.5 border border-foreground/25 bg-muted-background">
                            <div
                              className="h-full bg-accent"
                              style={{ width: `${Math.min(100, (indicator.weight / 0.25) * 100)}%` }}
                            />
                          </div>
                        </li>
                      ))}
                    </ul>
                  ) : rubricFailed ? (
                    <ul className="flex flex-col gap-3">
                      {INDICATOR_NAMES.map((name) => (
                        <li key={name}>
                          <div className="flex items-baseline justify-between gap-3">
                            <span className="font-mono text-[11px] font-medium uppercase tracking-[0.07em]">{name}</span>
                            <span className="font-mono text-[11px] text-muted">—</span>
                          </div>
                          <div className="mt-1.5 h-1.5 border border-dashed border-foreground/25" />
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <RubricSkeleton />
                  )}
                </div>

                <div className="mt-4 flex items-center justify-between border-t-2 border-dashed border-foreground/25 pt-3 font-mono text-[10px] uppercase tracking-[0.1em]">
                  <span className="text-muted">Sum of weights</span>
                  <span className="tabular-nums">{weightSum === null ? "—" : weightSum.toFixed(2)}</span>
                </div>

                <p className="mt-3 text-xs leading-relaxed text-muted">
                  {rubricFailed
                    ? "The API is offline, so the live weights cannot be read right now. They load straight from the running scoring configuration when it answers."
                    : (
                      <>
                        Read from <span className="font-mono text-[10px]">GET /api/methodology</span> — the
                        running configuration, not a screenshot.
                      </>
                    )}
                </p>
              </div>
            </div>
            <span className="stamp absolute -bottom-4 right-5">No legal verdicts</span>
          </div>
        </div>
      </section>

      <section className="border-b-2 border-foreground bg-foreground text-background">
        <div className="wrap grid gap-12 py-16 lg:grid-cols-[0.85fr_1.15fr] lg:py-20">
          <div>
            <p className="eyebrow text-acid">02 / The boundary</p>
            <h2 className="display mt-5 text-4xl sm:text-5xl">
              A second opinion on the sentences.
              <span className="text-acid"> Not a ruling on the deal.</span>
            </h2>
            <p className="mt-6 max-w-md text-sm leading-relaxed text-background/65">
              A clause can be perfectly lawful and still be miserable to read. {APP_NAME} keeps
              those two questions apart, and only answers the readability one. Every number is
              traceable; every interpretation is allowed to fail.
            </p>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="rounded-[8px] border-2 border-background/25 p-5">
              <p className="eyebrow text-acid">It will</p>
              <ul className="mt-4 flex flex-col gap-3">
                {WILL.map((item) => (
                  <li key={item} className="flex gap-2.5 text-sm leading-relaxed text-background/85">
                    <Check className="mt-0.5 size-4 shrink-0 text-acid" aria-hidden="true" />
                    {item}
                  </li>
                ))}
              </ul>
            </div>
            <div className="rounded-[8px] border-2 border-background/25 p-5">
              <p className="eyebrow text-coral">It won’t</p>
              <ul className="mt-4 flex flex-col gap-3">
                {WONT.map((item) => (
                  <li key={item} className="flex gap-2.5 text-sm leading-relaxed text-background/85">
                    <X className="mt-0.5 size-4 shrink-0 text-coral" aria-hidden="true" />
                    {item}
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>
      </section>

      <section className="border-b-2 border-foreground">
        <div className="wrap py-16 lg:py-20">
          <div className="flex flex-wrap items-end justify-between gap-6">
            <div>
              <p className="eyebrow text-muted">03 / Inside the score</p>
              <h2 className="display mt-4 max-w-2xl text-4xl sm:text-5xl">
                One number. Five arguments. All of them printed.
              </h2>
            </div>
            <p className="max-w-xs text-sm leading-relaxed text-muted">
              Nothing is inferred by a model you cannot inspect. The breakdown that produced a score
              is stored with it.
            </p>
          </div>

          <div className="mt-10 grid gap-4 md:grid-cols-3">
            <div className="rounded-[10px] border-2 border-foreground bg-card p-5">
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-muted">01 / Measure</span>
              <h3 className="mt-3 font-serif text-2xl leading-tight">Five signals, one weighted mean.</h3>
              <p className="mt-3 text-sm leading-relaxed text-muted">
                Sentence length, vocabulary, legal jargon, structure and reference clarity. Each is
                normalised to 0–100, then weighted.
              </p>
              <div className="mt-5 rounded-[4px] border border-foreground/30 bg-surface p-3 font-mono text-[11px] leading-relaxed">
                score = Σ(w × indicator) / Σ(w)
              </div>
            </div>

            <div className="rounded-[10px] border-2 border-foreground bg-card p-5">
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-muted">02 / Show</span>
              <h3 className="mt-3 font-serif text-2xl leading-tight">Receipts, not vibes.</h3>
              <p className="mt-3 text-sm leading-relaxed text-muted">
                Each clause carries its raw value, normalised value, weight, contribution and a plain
                sentence explaining the row. You can redo the sum by hand.
              </p>
              <p className="mt-5 inline-flex items-center gap-2 rounded-[4px] border border-foreground bg-acid-soft px-2 py-1 font-mono text-[10px] uppercase tracking-[0.1em]">
                <ScanText className="size-3.5" aria-hidden="true" />
                Reproducible
              </p>
            </div>

            <div className="rounded-[10px] border-2 border-foreground bg-card p-5">
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-muted">03 / Guard</span>
              <h3 className="mt-3 font-serif text-2xl leading-tight">A plain reading, on probation.</h3>
              <p className="mt-3 text-sm leading-relaxed text-muted">
                Before any simplification is shown, every number, date, negation, condition and
                defined term must survive. If one is missing, the reading is withdrawn.
              </p>
              <p className="mt-5 inline-flex items-center gap-2 rounded-[4px] border border-foreground bg-success-soft px-2 py-1 font-mono text-[10px] uppercase tracking-[0.1em] text-success">
                <ShieldCheck className="size-3.5" aria-hidden="true" />
                Checked, or withheld
              </p>
            </div>
          </div>
        </div>
      </section>

      <section className="border-b-2 border-foreground bg-surface">
        <div className="wrap py-16 lg:py-20">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <p className="eyebrow text-muted">04 / The run</p>
              <h2 className="display mt-4 text-4xl sm:text-5xl">Four stages, no smoke.</h2>
            </div>
            <p className="font-mono text-[10px] uppercase tracking-[0.12em] text-muted">
              Asynchronous pipeline · retryable
            </p>
          </div>

          <ol className="mt-10 grid gap-px border-2 border-foreground bg-foreground md:grid-cols-4">
            {PIPELINE.map((item) => (
              <li key={item.step} className="bg-card p-5">
                <div className="flex items-baseline justify-between">
                  <span className="font-serif text-3xl leading-none text-accent">{item.step}</span>
                  <span className="font-mono text-[9px] uppercase tracking-[0.16em] text-muted">{item.code}</span>
                </div>
                <h3 className="mt-4 font-serif text-xl leading-tight">{item.title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-muted">{item.body}</p>
              </li>
            ))}
          </ol>

          <div className="mt-4 flex items-center gap-2 font-mono text-[10px] uppercase tracking-[0.12em] text-muted">
            <FileSearch className="size-3.5" aria-hidden="true" />
            Failed files keep their reason and can be retried without re-uploading.
          </div>
        </div>
      </section>

      <section className="wrap py-16 lg:py-20">
        <div className="relative overflow-hidden rounded-[12px] border-2 border-foreground bg-acid px-6 py-12 shadow-[8px_8px_0_0_var(--foreground)] sm:px-10">
          <p className="eyebrow text-foreground/60">Start here</p>
          <h2 className="display mt-4 max-w-2xl text-4xl sm:text-5xl">
            Bring one agreement. Leave with the receipts.
          </h2>
          <p className="mt-4 max-w-xl text-sm leading-relaxed text-foreground/75">
            The sample agreements in the project are enough for a first pass. Nothing is sent to a
            third-party model, and no legal conclusion is produced.
          </p>
          <div className="mt-8 flex flex-wrap gap-3">
            <Link href={user ? "/upload" : "/register"} className={buttonVariants({ size: "lg" })}>
              {user ? "Open the upload desk" : "Create an account"}
              <ArrowRight className="size-4" aria-hidden="true" />
            </Link>
            <Link href="/documents" className={buttonVariants({ variant: "outline", size: "lg" })}>
              Browse documents
            </Link>
          </div>
          <span className="pointer-events-none absolute right-6 top-6 hidden rotate-3 rounded-[3px] border-2 border-foreground bg-card px-2 py-1 font-mono text-[9px] uppercase tracking-[0.14em] sm:block">
            Not legal advice
          </span>
        </div>
      </section>
    </div>
  );
}
