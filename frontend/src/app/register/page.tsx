"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ArrowRight } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { APP_NAME } from "@/lib/app-config";
import { ApiClientError } from "@/lib/api/client";
import { registerUser } from "@/lib/api/auth";

export default function RegisterPage() {
  const router = useRouter();
  const { refresh } = useAuth();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setFieldErrors({});
    setSubmitting(true);
    try {
      await registerUser({ name: name.trim(), email: email.trim(), password });
      await refresh();
      router.push("/upload");
    } catch (cause) {
      if (cause instanceof ApiClientError) {
        setError(cause.message);
        setFieldErrors(cause.fieldErrors());
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="wrap py-10 sm:py-14">
      <div className="mx-auto grid max-w-5xl items-stretch gap-6 lg:grid-cols-[0.95fr_1.05fr]">
        <aside className="hidden flex-col justify-between rounded-[10px] border-2 border-foreground bg-acid p-8 shadow-[7px_7px_0_0_var(--foreground)] lg:flex">
          <span className="inline-flex w-fit items-center gap-2 border-2 border-foreground bg-card px-2 py-1 font-mono text-[9px] uppercase tracking-[0.14em]">
            Private by default
          </span>
          <div className="py-10">
            <p className="eyebrow text-foreground/55">Your own drawer</p>
            <p className="display mt-4 text-5xl leading-[0.95]">
              Every clause
              <br />
              stays on
              <br />
              your bench.
            </p>
            <p className="mt-5 max-w-xs text-sm leading-relaxed text-foreground/75">
              Documents are scoped to your account. Nothing is shared, and no third-party model ever
              sees the text.
            </p>
          </div>
          <ul className="flex flex-col gap-2 border-t-2 border-foreground/25 pt-4 font-mono text-[10px] uppercase tracking-[0.1em]">
            <li>PDF / DOCX / pasted text</li>
            <li>Stored breakdowns, not guesses</li>
            <li>Export to CSV or JSON</li>
          </ul>
        </aside>

        <div className="rounded-[10px] border-2 border-foreground bg-card p-6 sm:p-8">
          <p className="eyebrow text-muted">New account</p>
          <h1 className="display mt-3 text-4xl">Make a bench account.</h1>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            {APP_NAME} keeps your documents private and stores the text so it can explain the
            language later.
          </p>

          <form className="mt-7 flex flex-col gap-5" onSubmit={handleSubmit} noValidate>
            {error ? <Alert variant="danger">{error}</Alert> : null}

            <div className="flex flex-col gap-2">
              <Label htmlFor="name">Name</Label>
              <Input
                id="name"
                name="name"
                autoComplete="name"
                value={name}
                onChange={(event) => setName(event.target.value)}
                aria-invalid={Boolean(fieldErrors.name)}
                aria-describedby={fieldErrors.name ? "name-error" : undefined}
                required
              />
              {fieldErrors.name ? (
                <p id="name-error" className="text-sm text-danger">{fieldErrors.name}</p>
              ) : null}
            </div>

            <div className="flex flex-col gap-2">
              <Label htmlFor="email">Email</Label>
              <Input
                id="email"
                name="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                aria-invalid={Boolean(fieldErrors.email)}
                aria-describedby={fieldErrors.email ? "email-error" : undefined}
                required
              />
              {fieldErrors.email ? (
                <p id="email-error" className="text-sm text-danger">{fieldErrors.email}</p>
              ) : null}
            </div>

            <div className="flex flex-col gap-2">
              <Label htmlFor="password">Password</Label>
              <Input
                id="password"
                name="password"
                type="password"
                autoComplete="new-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby={fieldErrors.password ? "password-error" : "password-hint"}
                minLength={10}
                required
              />
              {fieldErrors.password ? (
                <p id="password-error" className="text-sm text-danger">{fieldErrors.password}</p>
              ) : (
                <p id="password-hint" className="font-mono text-[10px] leading-relaxed text-muted">
                  At least 10 characters. Do not reuse one you use elsewhere.
                </p>
              )}
            </div>

            <Button type="submit" disabled={submitting} className="w-full">
              {submitting ? "Creating account…" : "Create account"}
              {!submitting ? <ArrowRight className="size-4" aria-hidden="true" /> : null}
            </Button>
          </form>

          <p className="mt-6 border-t-2 border-dashed border-foreground/20 pt-4 text-sm text-muted">
            Already registered?{" "}
            <Link className="font-medium text-accent underline underline-offset-4" href="/login">
              Sign in
            </Link>
            .
          </p>
        </div>
      </div>
    </div>
  );
}
