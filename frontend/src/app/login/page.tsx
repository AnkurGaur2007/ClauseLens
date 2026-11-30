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
import { ApiClientError } from "@/lib/api/client";
import { loginUser } from "@/lib/api/auth";

export default function LoginPage() {
  const router = useRouter();
  const { refresh } = useAuth();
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
      await loginUser(email.trim(), password);
      await refresh();
      router.push("/");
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
        <aside className="hidden flex-col justify-between rounded-[10px] border-2 border-foreground bg-foreground p-8 text-background shadow-[7px_7px_0_0_var(--accent)] lg:flex">
          <span className="stamp self-start">Not legal advice</span>
          <div className="py-10">
            <p className="eyebrow text-acid">The short version</p>
            <p className="display mt-4 text-5xl leading-[0.95]">
              No verdicts.
              <br />
              Just the
              <br />
              evidence.
            </p>
            <p className="mt-5 max-w-xs text-sm leading-relaxed text-background/60">
              A clause can be lawful and still be unreadable. This tool only takes a position on the
              second one.
            </p>
          </div>
          <dl className="grid grid-cols-3 gap-3 border-t border-background/20 pt-4">
            {[
              ["0–100", "score"],
              ["5", "indicators"],
              ["1", "check"],
            ].map(([value, label]) => (
              <div key={label}>
                <dt className="font-mono text-[9px] uppercase tracking-[0.14em] text-background/45">{label}</dt>
                <dd className="mt-1 font-mono text-xl text-acid">{value}</dd>
              </div>
            ))}
          </dl>
        </aside>

        <div className="rounded-[10px] border-2 border-foreground bg-card p-6 sm:p-8">
          <p className="eyebrow text-muted">Return to the bench</p>
          <h1 className="display mt-3 text-4xl">Welcome back.</h1>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            Sign in to review your documents and keep reading where you stopped.
          </p>

          <form className="mt-7 flex flex-col gap-5" onSubmit={handleSubmit} noValidate>
            {error ? <Alert variant="danger">{error}</Alert> : null}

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
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby={fieldErrors.password ? "password-error" : undefined}
                required
              />
              {fieldErrors.password ? (
                <p id="password-error" className="text-sm text-danger">{fieldErrors.password}</p>
              ) : null}
            </div>

            <Button type="submit" disabled={submitting} className="w-full">
              {submitting ? "Signing in…" : "Sign in"}
              {!submitting ? <ArrowRight className="size-4" aria-hidden="true" /> : null}
            </Button>
          </form>

          <p className="mt-6 border-t-2 border-dashed border-foreground/20 pt-4 text-sm text-muted">
            No account yet?{" "}
            <Link className="font-medium text-accent underline underline-offset-4" href="/register">
              Create one
            </Link>
            .
          </p>
        </div>
      </div>
    </div>
  );
}
