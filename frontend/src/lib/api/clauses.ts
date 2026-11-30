import { request } from "./client";
import type { Clause } from "./types";

export async function listClauses(documentId: string, signal?: AbortSignal): Promise<Clause[]> {
  const envelope = await request<Clause[]>(`/documents/${documentId}/clauses`, { signal });
  return envelope.data ?? [];
}

export async function getClause(id: string, signal?: AbortSignal): Promise<Clause> {
  const envelope = await request<Clause>(`/clauses/${id}`, { signal });
  return envelope.data as Clause;
}
