import { APP_NAME } from "@/lib/app-config";

import type { ApiEnvelope, ApiErrorPayload, PageMeta } from "./types";

export const API_BASE_URL = (
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080"
).replace(/\/+$/, "");

export class ApiClientError extends Error {
  readonly code: string;
  readonly status: number;
  readonly details: Record<string, unknown> | null;

  constructor(code: string, message: string, status: number, details: Record<string, unknown> | null) {
    super(message);
    this.name = "ApiClientError";
    this.code = code;
    this.status = status;
    this.details = details;
  }

  fieldErrors(): Record<string, string> {
    const fields = this.details?.fields;
    if (!Array.isArray(fields)) {
      return {};
    }
    const result: Record<string, string> = {};
    for (const field of fields) {
      if (
        field &&
        typeof field === "object" &&
        typeof (field as { field?: unknown }).field === "string" &&
        typeof (field as { message?: unknown }).message === "string"
      ) {
        result[(field as { field: string }).field] = (field as { message: string }).message;
      }
    }
    return result;
  }
}

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  headers?: Record<string, string>;
  signal?: AbortSignal;
}

/** Performs a request and returns the full envelope (data, error, meta). Throws on error envelopes. */
export async function request<T>(path: string, options: RequestOptions = {}): Promise<ApiEnvelope<T>> {
  const method = options.method ?? "GET";
  const headers: Record<string, string> = {
    Accept: "application/json",
    ...options.headers,
  };
  if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api${path}`, {
      method,
      headers,
      credentials: "include",
      cache: "no-store",
      signal: options.signal,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
    });
  } catch (cause) {
    if (cause instanceof DOMException && cause.name === "AbortError") {
      throw cause;
    }
    throw new ApiClientError(
      "NETWORK_ERROR",
      `Could not reach the ${APP_NAME} API. Check that the backend is running.`,
      0,
      null,
    );
  }

  if (response.status === 204) {
    return {
      data: null,
      error: null,
      meta: { requestId: "", timestamp: new Date().toISOString(), page: null },
    };
  }

  const text = await response.text();
  let payload: ApiEnvelope<T> | null = null;
  if (text) {
    try {
      payload = JSON.parse(text) as ApiEnvelope<T>;
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const error: ApiErrorPayload | undefined = payload?.error ?? undefined;
    throw new ApiClientError(
      error?.code ?? "UNKNOWN_ERROR",
      error?.message ?? `Request failed with status ${response.status}.`,
      response.status,
      error?.details ?? null,
    );
  }

  if (!payload) {
    throw new ApiClientError(
      "INVALID_RESPONSE",
      `The ${APP_NAME} API returned an unexpected response.`,
      response.status,
      null,
    );
  }

  return payload;
}

export async function get<T>(path: string, signal?: AbortSignal): Promise<T> {
  const envelope = await request<T>(path, { signal });
  return envelope.data as T;
}

export function pageMeta(envelope: { meta: { page: PageMeta | null } }): PageMeta | null {
  return envelope.meta.page;
}

export async function deleteResource(path: string): Promise<void> {
  await request<null>(path, { method: "DELETE" });
}
