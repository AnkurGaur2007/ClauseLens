"use client";

import { useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";

import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { getMethodology } from "@/lib/api/analysis";
import { ApiClientError } from "@/lib/api/client";
import type { Methodology } from "@/lib/api/types";

function prettyIndicator(name: string) {
  return name
    .replace(/([a-z])([A-Z])/g, "$1 $2")
    .replace(/^./, (character) => character.toUpperCase());
}

export default function MethodologyPage() {
  const [data, setData] = useState<Methodology | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    getMethodology(controller.signal)
      .then((value) => {
        if (!controller.signal.aborted) {
          setData(value);
          setError(null);
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof ApiClientError ? cause.message : "Could not load the methodology.");
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  if (error) {
    return (
      <div className="wrap py-12">
        <Alert variant="danger">
          <div className="flex items-center justify-between gap-3">
            <span>{error}</span>
            <Button variant="outline" size="sm" onClick={() => setReloadKey((key) => key + 1)}>
              <RefreshCw className="size-4" aria-hidden="true" /> Try again
            </Button>
          </div>
        </Alert>
      </div>
    );
  }

  if (!data) {
    return (
      <div className="wrap flex flex-col gap-4 py-12" aria-busy="true">
        <Skeleton className="h-14 w-80" />
        <Skeleton className="h-5 w-full max-w-xl" />
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  return (
    <div className="wrap py-10 sm:py-12">
      <header className="border-b-2 border-foreground pb-6">
        <p className="eyebrow text-muted">05 / Method</p>
        <h1 className="display mt-3 max-w-3xl text-4xl sm:text-6xl">The method, unedited.</h1>
        <p className="mt-4 max-w-2xl text-base leading-relaxed text-foreground/80">{data.summary}</p>
        <p className="mt-4 inline-flex flex-wrap items-center gap-x-2 gap-y-1 rounded-[4px] border border-foreground/40 bg-card px-2 py-1 font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
          config {data.configVersion} <span aria-hidden="true">/</span> {data.methodName}
        </p>
      </header>

      <section className="mt-8 rounded-[10px] border-2 border-foreground bg-card">
        <div className="flex flex-wrap items-end justify-between gap-2 border-b-2 border-foreground px-5 py-4">
          <div>
            <p className="eyebrow text-muted">01 / Indicators</p>
            <h2 className="mt-1 font-serif text-2xl">What gets measured.</h2>
          </div>
          <p className="max-w-md text-xs leading-relaxed text-muted">
            Floors, ceilings and weights are uncalibrated starting assumptions, not validated thresholds.
          </p>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[42rem] text-left text-sm">
            <thead className="bg-muted-background/50">
              <tr className="border-b-2 border-foreground">
                <th scope="col" className="px-5 py-2.5 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Indicator</th>
                <th scope="col" className="px-4 py-2.5 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Weight</th>
                <th scope="col" className="px-4 py-2.5 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Floor</th>
                <th scope="col" className="px-4 py-2.5 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Ceiling</th>
                <th scope="col" className="px-4 py-2.5 font-mono text-[9px] font-semibold uppercase tracking-[0.14em]">Measures</th>
              </tr>
            </thead>
            <tbody>
              {data.indicators.map((indicator, index) => (
                <tr key={indicator.name} className="border-b border-foreground/15 last:border-0">
                  <td className="px-5 py-4">
                    <span className="mr-2 font-mono text-[9px] text-muted">{String(index + 1).padStart(2, "0")}</span>
                    <span className="font-medium">{prettyIndicator(indicator.name)}</span>
                  </td>
                  <td className="px-4 py-4 font-mono tabular-nums">{indicator.weight.toFixed(2)}</td>
                  <td className="px-4 py-4 font-mono tabular-nums text-muted">{indicator.floor}</td>
                  <td className="px-4 py-4 font-mono tabular-nums text-muted">{indicator.ceiling}</td>
                  <td className="px-4 py-4 text-muted">{indicator.description}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="flex flex-wrap items-center gap-3 border-t-2 border-foreground/20 px-5 py-4 text-sm">
          <span className="font-mono text-[9px] uppercase tracking-[0.12em] text-muted">Bands</span>
          <span className="rounded-[3px] border border-success/50 bg-success-soft px-1.5 py-0.5 font-mono text-[10px] uppercase text-success">Low &lt; {data.bands.lowMax}</span>
          <span className="rounded-[3px] border border-warning/50 bg-warning-soft px-1.5 py-0.5 font-mono text-[10px] uppercase text-warning">{data.bands.lowMax}–{data.bands.moderateMax} moderate</span>
          <span className="rounded-[3px] border border-danger/50 bg-danger-soft px-1.5 py-0.5 font-mono text-[10px] uppercase text-danger">High &gt; {data.bands.moderateMax}</span>
        </div>
      </section>

      <section className="mt-5 grid gap-5 lg:grid-cols-[1.25fr_0.75fr]">
        <div className="overflow-hidden rounded-[10px] border-2 border-foreground bg-foreground text-background">
          <div className="flex items-center justify-between border-b border-background/20 px-5 py-3">
            <p className="eyebrow text-acid">02 / Formulas</p>
            <p className="font-mono text-[9px] uppercase tracking-[0.12em] text-background/50">from the running config</p>
          </div>
          <pre className="overflow-x-auto whitespace-pre-wrap p-5 font-mono text-xs leading-7 text-background/90">
            {data.formulas.join("\n")}
          </pre>
        </div>

        <div className="rounded-[10px] border-2 border-foreground bg-acid p-5">
          <p className="eyebrow text-foreground/60">The promise</p>
          <p className="mt-3 font-serif text-2xl leading-tight">
            Every score can be rebuilt from its printed rows.
          </p>
          <p className="mt-3 text-sm leading-relaxed text-foreground/75">
            Raw value, normalised value, weight and contribution are stored with each clause. The
            total is the sum of contributions divided by the sum of weights.
          </p>
        </div>
      </section>

      <div className="mt-5 grid gap-5 sm:grid-cols-2">
        <Card>
          <CardHeader>
            <p className="eyebrow text-muted">03 / Limits</p>
            <CardTitle className="text-base">What this cannot do</CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="flex list-disc flex-col gap-2 pl-5 text-sm leading-relaxed text-muted">
              {data.limitations.map((limitation) => <li key={limitation}>{limitation}</li>)}
            </ul>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <p className="eyebrow text-muted">04 / Disclaimer</p>
            <CardTitle className="text-base">Read this before quoting a score</CardTitle>
          </CardHeader>
          <CardContent className="flex flex-col gap-2">
            {data.disclaimers.map((disclaimer) => (
              <p key={disclaimer} className="text-sm font-medium leading-relaxed">{disclaimer}</p>
            ))}
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
