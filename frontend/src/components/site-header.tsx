"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import { LogOut, Menu, X } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { Button } from "@/components/ui/button";
import { APP_NAME } from "@/lib/app-config";
import { cn } from "@/lib/utils";

const NAV_ITEMS = [
  { href: "/dashboard", label: "Dashboard" },
  { href: "/documents", label: "Documents" },
  { href: "/upload", label: "New analysis" },
  { href: "/methodology", label: "Method" },
  { href: "/terms", label: "Dictionary" },
];

function LensMark() {
  return (
    <span className="grid size-9 shrink-0 place-items-center rounded-[6px] border-2 border-foreground bg-acid text-foreground shadow-[2px_2px_0_0_var(--foreground)]">
      <svg viewBox="0 0 24 24" className="size-5" aria-hidden="true" fill="none">
        <circle cx="12" cy="12" r="8" stroke="currentColor" strokeWidth="2" />
        <circle cx="12" cy="12" r="2.75" fill="currentColor" />
        <path d="M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3" stroke="currentColor" strokeWidth="2" />
      </svg>
    </span>
  );
}

function isActive(pathname: string, href: string) {
  return pathname === href || (href !== "/" && pathname.startsWith(`${href}/`));
}

export function SiteHeader() {
  const pathname = usePathname();
  const router = useRouter();
  const { user, loading, signOut } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);


  async function handleSignOut() {
    await signOut();
    router.push("/login");
  }

  return (
    <header className="sticky top-0 z-40 border-b-2 border-foreground bg-background/92 backdrop-blur supports-[backdrop-filter]:bg-background/85">
      <div className="wrap py-3">
        <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3">
          <Link href="/" className="group flex items-center gap-2.5">
            <LensMark />
            <span className="flex flex-col leading-none">
              <span className="font-serif text-xl tracking-[-0.02em]">{APP_NAME}</span>
              <span className="mt-1 font-mono text-[9px] uppercase tracking-[0.22em] text-muted">
                Readability lab
              </span>
            </span>
          </Link>

          <nav aria-label="Main" className="hidden md:block">
            <ul className="-mx-1 flex items-center gap-0.5">
              {NAV_ITEMS.map((item) => {
                const active = isActive(pathname, item.href);
                return (
                  <li key={item.href}>
                    <Link
                      href={item.href}
                      onClick={() => setMenuOpen(false)}
                      aria-current={active ? "page" : undefined}
                      className={cn(
                        "inline-flex min-h-11 items-center whitespace-nowrap rounded-[4px] border-b-2 px-2.5 font-mono text-[11px] font-medium uppercase tracking-[0.08em] transition-colors",
                        active
                          ? "border-foreground bg-acid text-foreground"
                          : "border-transparent text-muted hover:border-foreground/40 hover:text-foreground",
                      )}
                    >
                      {item.label}
                    </Link>
                  </li>
                );
              })}
            </ul>
          </nav>

          <div className="flex items-center gap-1.5">
            {loading ? (
              <span className="font-mono text-[10px] uppercase tracking-[0.14em] text-muted">
                Checking session
              </span>
            ) : user ? (
              <>
                <span className="hidden max-w-40 truncate font-mono text-[11px] text-muted lg:inline">
                  {user.name}
                </span>
                <Button variant="ghost" size="sm" className="min-h-11 sm:min-h-9" onClick={handleSignOut}>
                  <LogOut className="size-3.5" aria-hidden="true" />
                  Sign out
                </Button>
              </>
            ) : (
              <>
                <Button variant="ghost" size="sm" className="min-h-11 sm:min-h-9" onClick={() => router.push("/login")}>
                  Sign in
                </Button>
                <Button size="sm" className="min-h-11 sm:min-h-9" onClick={() => router.push("/register")}>
                  Create account
                </Button>
              </>
            )}
          </div>
        </div>

        <button
          type="button"
          aria-expanded={menuOpen}
          aria-controls="mobile-index"
          onClick={() => setMenuOpen((open) => !open)}
          className="mt-3 flex min-h-11 w-full items-center justify-between rounded-[6px] border-2 border-foreground bg-card px-3 font-mono text-[10px] font-semibold uppercase tracking-[0.14em] md:hidden"
        >
          <span>Index</span>
          <span className="inline-flex items-center gap-2">
            {menuOpen ? "Close" : "Open"}
            {menuOpen ? <X className="size-4" aria-hidden="true" /> : <Menu className="size-4" aria-hidden="true" />}
          </span>
        </button>

        {menuOpen ? (
          <nav id="mobile-index" aria-label="Index" className="mt-2 md:hidden">
            <ul className="grid gap-1">
              {NAV_ITEMS.map((item) => {
                const active = isActive(pathname, item.href);
                return (
                  <li key={item.href}>
                    <Link
                      href={item.href}
                      onClick={() => setMenuOpen(false)}
                      aria-current={active ? "page" : undefined}
                      className={cn(
                        "flex min-h-11 items-center justify-between rounded-[4px] border-2 px-3 font-mono text-[11px] uppercase tracking-[0.1em]",
                        active
                          ? "border-foreground bg-acid"
                          : "border-foreground/15 bg-card hover:border-foreground/50",
                      )}
                    >
                      {item.label}
                      <span aria-hidden="true" className="text-muted">↗</span>
                    </Link>
                  </li>
                );
              })}
            </ul>
          </nav>
        ) : null}
      </div>
    </header>
  );
}
