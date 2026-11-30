import { ACCEPTED_EXTENSIONS, MAX_FILE_BYTES } from "@/lib/limits";

export { ACCEPTED_EXTENSIONS, ACCEPT_ATTRIBUTE, MAX_FILE_BYTES } from "@/lib/limits";

export interface FileLike {
  name: string;
  size: number;
  type?: string;
}

export type FileValidation =
  | { ok: true }
  | { ok: false; message: string };

/**
 * Client-side pre-check for fast feedback. The server re-detects the real type from the bytes, so
 * this is never a security boundary.
 */
export function validateDocumentFile(file: FileLike): FileValidation {
  const name = file.name.toLowerCase();
  const hasAcceptedExtension = ACCEPTED_EXTENSIONS.some((extension) => name.endsWith(extension));
  if (!hasAcceptedExtension) {
    return { ok: false, message: "Choose a PDF or DOCX file. Other formats are not supported." };
  }
  if (file.size === 0) {
    return { ok: false, message: "That file is empty. Choose a PDF or DOCX file with content." };
  }
  if (file.size > MAX_FILE_BYTES) {
    return { ok: false, message: "That file is larger than the 10 MB limit." };
  }
  return { ok: true };
}

export function formatBytes(bytes: number | null | undefined): string {
  if (bytes === null || bytes === undefined) {
    return "—";
  }
  if (bytes < 1024) {
    return `${bytes} B`;
  }
  if (bytes < 1024 * 1024) {
    return `${(bytes / 1024).toFixed(1)} KB`;
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}
