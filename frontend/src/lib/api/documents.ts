import { APP_NAME } from "@/lib/app-config";

import { API_BASE_URL, ApiClientError, deleteResource, request } from "./client";
import type {
  ApiEnvelope,
  DocumentDetail,
  DocumentSummary,
  DocumentText,
  PageMeta,
} from "./types";

export interface DocumentPage {
  items: DocumentSummary[];
  page: PageMeta | null;
}

export async function listDocuments(
  page = 1,
  size = 20,
  search?: string,
  signal?: AbortSignal,
  sort: "uploadedAt" | "title" = "uploadedAt",
  direction: "asc" | "desc" = "desc",
): Promise<DocumentPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size), sort, direction });
  if (search?.trim()) {
    params.set("search", search.trim());
  }
  const envelope = await request<DocumentSummary[]>(`/documents?${params.toString()}`, { signal });
  return { items: envelope.data ?? [], page: envelope.meta.page };
}

export async function getDocument(id: string, signal?: AbortSignal): Promise<DocumentDetail> {
  const envelope = await request<DocumentDetail>(`/documents/${id}`, { signal });
  return envelope.data as DocumentDetail;
}

export async function getDocumentText(id: string, signal?: AbortSignal): Promise<DocumentText> {
  const envelope = await request<DocumentText>(`/documents/${id}/text`, { signal });
  return envelope.data as DocumentText;
}

export async function deleteDocument(id: string): Promise<void> {
  await deleteResource(`/documents/${id}`);
}

export async function retryDocument(id: string): Promise<DocumentDetail> {
  const envelope = await request<DocumentDetail>(`/documents/${id}/retry`, {
    method: "POST",
    body: {},
  });
  return envelope.data as DocumentDetail;
}

export async function submitPastedText(title: string, text: string): Promise<DocumentSummary> {
  const envelope = await request<DocumentSummary>("/documents/text", {
    method: "POST",
    body: { title, text },
  });
  return envelope.data as DocumentSummary;
}

/**
 * Uploads a file with progress reporting. XMLHttpRequest is used instead of fetch because
 * upload progress events are not available on fetch in browsers.
 */
export function uploadDocument(
  file: File,
  onProgress: (percent: number) => void,
): Promise<DocumentSummary> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("POST", `${API_BASE_URL}/api/documents/upload`);
    xhr.withCredentials = true;
    xhr.setRequestHeader("Accept", "application/json");

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };
    xhr.onerror = () => {
      reject(new ApiClientError(
        "NETWORK_ERROR",
        `Could not reach the ${APP_NAME} API. Check that the backend is running.`,
        0,
        null,
      ));
    };
    xhr.onload = () => {
      const envelope = parseEnvelope(xhr.responseText);
      if (xhr.status >= 200 && xhr.status < 300 && envelope?.data) {
        onProgress(100);
        resolve(envelope.data);
        return;
      }
      const error = envelope?.error;
      reject(new ApiClientError(
        error?.code ?? "UPLOAD_FAILED",
        error?.message ?? "The upload failed. Please try again.",
        xhr.status,
        error?.details ?? null,
      ));
    };

    const formData = new FormData();
    formData.append("file", file);
    xhr.send(formData);
  });
}

function parseEnvelope(text: string): ApiEnvelope<DocumentSummary> | null {
  if (!text) {
    return null;
  }
  try {
    return JSON.parse(text) as ApiEnvelope<DocumentSummary>;
  } catch {
    return null;
  }
}
