import type { Metadata } from "next";
import Link from "next/link";
import { IBM_Plex_Mono, Instrument_Serif, Space_Grotesk } from "next/font/google";

import { AuthProvider } from "@/components/auth-provider";
import { SiteHeader } from "@/components/site-header";
import { ToastProvider } from "@/components/toast-provider";
import { APP_NAME } from "@/lib/app-config";

import "./globals.css";

const display = Instrument_Serif({
  subsets: ["latin"],
  weight: "400",
  style: ["normal", "italic"],
  variable: "--font-display",
  display: "swap",
});

const sans = Space_Grotesk({
  subsets: ["latin"],
  variable: "--font-space",
  display: "swap",
});

const mono = IBM_Plex_Mono({
  subsets: ["latin"],
  weight: ["400", "500", "600"],
  variable: "--font-plex",
  display: "swap",
});

export const metadata: Metadata = {
  title: {
    default: `${APP_NAME} — a readability lab for the fine print`,
    template: `%s · ${APP_NAME}`,
  },
  description:
    `${APP_NAME} finds confusing language in agreements, explains why it is hard to read, and offers plain-English interpretations. It explains linguistic complexity, not legality.`,
  applicationName: APP_NAME,
};

const FOOTER_LINKS = [
  { href: "/dashboard", label: "Dashboard" },
  { href: "/documents", label: "Documents" },
  { href: "/upload", label: "New analysis" },
  { href: "/methodology", label: "Method" },
  { href: "/terms", label: "Dictionary" },
];

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en" className={`${display.variable} ${sans.variable} ${mono.variable}`}>
      <body className="flex min-h-screen flex-col antialiased">
        <a
          href="#main"
          className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded-[4px] focus:border-2 focus:border-foreground focus:bg-acid focus:px-4 focus:py-2 focus:font-mono focus:text-xs focus:font-semibold focus:uppercase focus:text-foreground"
        >
          Skip to content
        </a>
        <AuthProvider>
          <ToastProvider>
            <SiteHeader />
            <main id="main" className="w-full flex-1">
              {children}
            </main>
            <footer className="mt-24 border-t-2 border-foreground bg-foreground text-background">
              <div className="wrap py-14">
                <div className="grid gap-10 md:grid-cols-[1.5fr_1fr]">
                  <div>
                    <p className="eyebrow text-acid">The boundary</p>
                    <p className="display mt-4 max-w-xl text-3xl text-background sm:text-4xl">
                      It reports how hard the wording is. It never rules on the law.
                    </p>
                    <p className="mt-5 max-w-xl text-sm leading-relaxed text-background/65">
                      {APP_NAME} provides informational assistance. It measures linguistic complexity —
                      how dense, long-winded or jargon-heavy a clause is. It does not judge legality,
                      fairness or enforceability, and it is not legal advice. If a decision matters,
                      speak to a qualified adviser.
                    </p>
                  </div>
                  <nav aria-label="Footer" className="md:justify-self-end">
                    <p className="eyebrow text-background/45">Jump to</p>
                    <ul className="mt-4 flex flex-col gap-1">
                      {FOOTER_LINKS.map((link) => (
                        <li key={link.href}>
                          <Link
                            href={link.href}
                            className="inline-flex min-h-9 items-center font-mono text-[11px] uppercase tracking-[0.12em] text-background/75 underline-offset-4 hover:text-acid hover:underline"
                          >
                            {link.label}
                          </Link>
                        </li>
                      ))}
                    </ul>
                  </nav>
                </div>
                <div className="mt-12 flex flex-wrap items-center justify-between gap-3 border-t border-background/20 pt-5">
                  <p className="font-mono text-[10px] uppercase tracking-[0.16em] text-background/45">
                    {APP_NAME} · linguistic complexity, not legal advice
                  </p>
                  <p className="font-mono text-[10px] uppercase tracking-[0.16em] text-background/45">
                    Undergraduate IT research project · config v1.0.0
                  </p>
                </div>
              </div>
            </footer>
          </ToastProvider>
        </AuthProvider>
      </body>
    </html>
  );
}
