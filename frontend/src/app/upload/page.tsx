"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { ClipboardType, FileUp, Loader2, LogIn, UploadCloud, X } from "lucide-react";

import { useAuth } from "@/components/auth-provider";
import { ProcessingPanel } from "@/components/processing-panel";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Progress } from "@/components/ui/progress";
import { Skeleton } from "@/components/ui/skeleton";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { Textarea } from "@/components/ui/input";
import { APP_NAME } from "@/lib/app-config";
import { ApiClientError } from "@/lib/api/client";
import { submitPastedText, uploadDocument } from "@/lib/api/documents";
import {
  ACCEPT_ATTRIBUTE,
  formatBytes,
  validateDocumentFile,
} from "@/lib/file-validation";
import { MAX_PASTED_CHARACTERS } from "@/lib/limits";

export default function UploadPage() {
  const router = useRouter();
  const { user, loading } = useAuth();

  const [createdId, setCreatedId] = useState<string | null>(null);
  const [createdTitle, setCreatedTitle] = useState<string | undefined>(undefined);

  if (loading) {
    return (
      <div className="wrap flex flex-col gap-4 py-10" aria-busy="true">
        <Skeleton className="h-12 w-72" />
        <Skeleton className="h-5 w-full max-w-xl" />
        <Skeleton className="h-72 w-full" />
      </div>
    );
  }

  if (!user) {
    return (
      <div className="wrap py-16">
        <div className="mx-auto max-w-lg rounded-[10px] border-2 border-foreground bg-card p-8 shadow-[6px_6px_0_0_var(--foreground)]">
          <span className="grid size-11 place-items-center rounded-[6px] border-2 border-foreground bg-acid">
            <LogIn className="size-5" aria-hidden="true" />
          </span>
          <h1 className="display mt-5 text-3xl">Sign in to upload.</h1>
          <p className="mt-2 text-sm leading-relaxed text-muted">
            Documents are private to your account, so the desk needs a name on the sheet first.
          </p>
          <div className="mt-6 flex gap-2">
            <Button onClick={() => router.push("/login")}>Sign in</Button>
            <Button variant="outline" onClick={() => router.push("/register")}>
              Create account
            </Button>
          </div>
        </div>
      </div>
    );
  }

  function handleCreated(id: string, title?: string) {
    setCreatedId(id);
    setCreatedTitle(title);
  }

  return (
    <div className="wrap py-10 sm:py-12">
      <header className="border-b-2 border-foreground pb-6">
        <p className="eyebrow text-muted">03 / Intake</p>
        <h1 className="display mt-3 text-4xl sm:text-5xl">Two ways in.</h1>
        <p className="mt-3 max-w-2xl text-sm leading-relaxed text-muted">
          A file, or the text itself. {APP_NAME} checks the real file type, caps it at 10&nbsp;MB,
          and keeps the extracted text so the analysis can be re-run later.
        </p>
      </header>

      {createdId ? (
        <div className="mt-6">
          <ProcessingPanel
            documentId={createdId}
            title={createdTitle}
            onReset={() => {
              setCreatedId(null);
              setCreatedTitle(undefined);
            }}
          />
        </div>
      ) : null}

      <div className="mt-6 grid gap-6 lg:grid-cols-[0.78fr_1.22fr]">
        <aside className="flex flex-col gap-5">
          <div className="rounded-[8px] border-2 border-foreground/25 bg-card/50 p-5">
            <p className="eyebrow text-muted">House rules</p>
            <ul className="mt-4 flex flex-col gap-3 text-sm leading-relaxed">
              <li className="flex gap-2.5">
                <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true" />
                PDF or DOCX, confirmed from the bytes rather than the extension.
              </li>
              <li className="flex gap-2.5">
                <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true" />
                Pasted text keeps its paragraph breaks and is capped at 200,000 characters.
              </li>
              <li className="flex gap-2.5">
                <span className="mt-1.5 size-1.5 shrink-0 rounded-full bg-accent" aria-hidden="true" />
                The original stays untouched: every interpretation is a separate field.
              </li>
            </ul>
          </div>

          <p className="text-sm leading-relaxed text-muted">
            Prefer to see it in context?{" "}
            <Link className="font-medium text-accent underline underline-offset-4" href="/documents">
              Browse your documents
            </Link>
            .
          </p>
        </aside>

        <Tabs defaultValue="file">
          <TabsList aria-label="Upload method">
            <TabsTrigger value="file">
              <FileUp className="size-4" aria-hidden="true" />
              Upload a file
            </TabsTrigger>
            <TabsTrigger value="text">
              <ClipboardType className="size-4" aria-hidden="true" />
              Paste text
            </TabsTrigger>
          </TabsList>

          <TabsContent value="file">
            <FileUploadForm onCreated={handleCreated} />
          </TabsContent>
          <TabsContent value="text">
            <PasteTextForm onCreated={handleCreated} />
          </TabsContent>
        </Tabs>
      </div>
    </div>
  );
}

function FileUploadForm({ onCreated }: { onCreated: (id: string, title?: string) => void }) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);
  const [dragging, setDragging] = useState(false);
  const [progress, setProgress] = useState(0);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function chooseFile(selected: File | null) {
    setError(null);
    if (!selected) {
      setFile(null);
      setValidationError(null);
      return;
    }
    const validation = validateDocumentFile(selected);
    setFile(selected);
    setValidationError(validation.ok ? null : validation.message);
  }

  async function handleUpload(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!file) {
      setValidationError("Choose a PDF or DOCX file first.");
      return;
    }
    const validation = validateDocumentFile(file);
    if (!validation.ok) {
      setValidationError(validation.message);
      return;
    }
    setUploading(true);
    setError(null);
    setProgress(0);
    try {
      const document = await uploadDocument(file, setProgress);
      onCreated(document.id, document.title);
      setFile(null);
      setProgress(0);
    } catch (cause) {
      if (cause instanceof ApiClientError) {
        setError(cause.message);
      } else {
        setError("The upload failed. Please try again.");
      }
      setProgress(0);
    } finally {
      setUploading(false);
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-lg">Drop a PDF or DOCX</CardTitle>
        <CardDescription>
          A renamed executable will be rejected: the type comes from the first bytes, not the name.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form className="flex flex-col gap-5" onSubmit={handleUpload}>
          <div
            onDragOver={(event) => {
              event.preventDefault();
              setDragging(true);
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={(event) => {
              event.preventDefault();
              setDragging(false);
              chooseFile(event.dataTransfer.files?.[0] ?? null);
            }}
            className={`flex flex-col items-center justify-center gap-4 rounded-[8px] border-2 border-dashed px-6 py-12 text-center transition-colors ${
              dragging ? "border-foreground bg-acid/45" : "border-foreground/40 bg-surface hover:border-foreground/70"
            }`}
          >
            <span className="grid size-14 place-items-center rounded-[8px] border-2 border-foreground bg-acid shadow-[3px_3px_0_0_var(--foreground)]">
              <UploadCloud className="size-6" aria-hidden="true" />
            </span>
            <div>
              <p className="font-serif text-xl">Drag a file onto the bench</p>
              <p className="mt-1 font-mono text-[10px] uppercase tracking-[0.12em] text-muted">PDF or DOCX · up to 10 MB</p>
            </div>
            <input
              ref={inputRef}
              type="file"
              accept={ACCEPT_ATTRIBUTE}
              className="sr-only"
              onChange={(event) => chooseFile(event.target.files?.[0] ?? null)}
              aria-label="Choose a PDF or DOCX file"
            />
            <Button variant="outline" size="sm" onClick={() => inputRef.current?.click()}>
              Browse files
            </Button>
          </div>

          {file ? (
            <div className="flex items-center justify-between gap-3 rounded-[6px] border-2 border-foreground bg-surface px-4 py-3">
              <div className="min-w-0">
                <p className="truncate text-sm font-medium">{file.name}</p>
                <p className="font-mono text-[10px] text-muted">{formatBytes(file.size)}</p>
              </div>
              <Button
                variant="ghost"
                size="icon"
                aria-label="Remove selected file"
                onClick={() => {
                  setFile(null);
                  setValidationError(null);
                  if (inputRef.current) {
                    inputRef.current.value = "";
                  }
                }}
              >
                <X className="size-4" aria-hidden="true" />
              </Button>
            </div>
          ) : null}

          {validationError ? <Alert variant="warning">{validationError}</Alert> : null}
          {error ? <Alert variant="danger">{error}</Alert> : null}

          {uploading || progress > 0 ? (
            <div className="flex flex-col gap-2">
              <div className="flex items-center justify-between font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
                <span className="inline-flex items-center gap-2">
                  {uploading ? <Loader2 className="size-4 animate-spin" aria-hidden="true" /> : null}
                  {uploading ? "Uploading" : "Upload complete"}
                </span>
                <span>{progress}%</span>
              </div>
              <Progress value={progress} label="Upload progress" />
            </div>
          ) : null}

          <div className="flex flex-wrap items-center gap-3">
            <Button type="submit" disabled={!file || uploading || Boolean(validationError)}>
              {uploading ? "Uploading…" : "Upload document"}
            </Button>
            <span className="font-mono text-[10px] uppercase tracking-[0.1em] text-muted">
              10 MB max · text stored for analysis
            </span>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}

function PasteTextForm({ onCreated }: { onCreated: (id: string, title?: string) => void }) {
  const [title, setTitle] = useState("");
  const [text, setText] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!text.trim()) {
      setError("Paste or type some agreement text first.");
      return;
    }
    if (text.length > MAX_PASTED_CHARACTERS) {
      setError("Pasted text must be 200,000 characters or fewer.");
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const document = await submitPastedText(title.trim(), text);
      onCreated(document.id, document.title);
      setTitle("");
      setText("");
    } catch (cause) {
      setError(cause instanceof ApiClientError ? cause.message : "The text could not be submitted.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-lg">Paste the wording</CardTitle>
        <CardDescription>
          Paragraph breaks survive. Useful when the original is a scan you had to retype.
        </CardDescription>
      </CardHeader>
      <CardContent>
        <form className="flex flex-col gap-5" onSubmit={handleSubmit}>
          <div className="flex flex-col gap-2">
            <Label htmlFor="paste-title">Title (optional)</Label>
            <Input
              id="paste-title"
              value={title}
              maxLength={200}
              onChange={(event) => setTitle(event.target.value)}
              placeholder="e.g. Tenancy agreement, clause 4"
              autoComplete="off"
            />
          </div>

          <div className="flex flex-col gap-2">
            <Label htmlFor="paste-text">Agreement text</Label>
            <Textarea
              id="paste-text"
              value={text}
              onChange={(event) => setText(event.target.value)}
              rows={12}
              placeholder="Paste the agreement here…"
              aria-describedby="paste-count"
              required
              className="font-serif text-[15px] leading-7"
            />
            <p id="paste-count" className="font-mono text-[10px] uppercase tracking-[0.08em] text-muted">
              {text.length.toLocaleString("en-GB")} / {MAX_PASTED_CHARACTERS.toLocaleString("en-GB")} characters
            </p>
          </div>

          {error ? <Alert variant="danger">{error}</Alert> : null}

          <div>
            <Button type="submit" disabled={submitting || !text.trim()}>
              {submitting ? "Submitting…" : "Submit text"}
            </Button>
          </div>
        </form>
      </CardContent>
    </Card>
  );
}
