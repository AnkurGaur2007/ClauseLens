import { request } from "./client";
import type { LegalTerm, PageMeta } from "./types";

export interface LegalTermPage {
  items: LegalTerm[];
  page: PageMeta | null;
}

export async function listTerms(
  page = 1,
  size = 20,
  search?: string,
  category?: string,
  signal?: AbortSignal,
): Promise<LegalTermPage> {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  if (search?.trim()) {
    params.set("search", search.trim());
  }
  if (category?.trim()) {
    params.set("category", category.trim());
  }
  const envelope = await request<LegalTerm[]>(`/terms?${params.toString()}`, { signal });
  return { items: envelope.data ?? [], page: envelope.meta.page };
}

export async function getTerm(id: string, signal?: AbortSignal): Promise<LegalTerm> {
  const envelope = await request<LegalTerm>(`/terms/${id}`, { signal });
  return envelope.data as LegalTerm;
}
