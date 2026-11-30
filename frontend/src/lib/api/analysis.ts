import { API_BASE_URL, request } from "./client";
import type {
  ClauseAnalysis,
  DashboardStatistics,
  DocumentAnalysisSummary,
  Explanation,
  Methodology,
} from "./types";

export async function getClauseAnalysis(id: string, signal?: AbortSignal): Promise<ClauseAnalysis> {
  const envelope = await request<ClauseAnalysis>(`/clauses/${id}/analysis`, { signal });
  return envelope.data as ClauseAnalysis;
}

export async function getClauseExplanation(id: string, signal?: AbortSignal): Promise<Explanation> {
  const envelope = await request<Explanation>(`/clauses/${id}/explanation`, { signal });
  return envelope.data as Explanation;
}

export async function getDocumentSummary(
  documentId: string,
  signal?: AbortSignal,
): Promise<DocumentAnalysisSummary> {
  const envelope = await request<DocumentAnalysisSummary>(`/documents/${documentId}/summary`, { signal });
  return envelope.data as DocumentAnalysisSummary;
}

export async function reanalyzeDocument(documentId: string): Promise<void> {
  await request(`/documents/${documentId}/reanalyze`, { method: "POST", body: {} });
}

export async function getDashboard(signal?: AbortSignal): Promise<DashboardStatistics> {
  const envelope = await request<DashboardStatistics>("/dashboard/statistics", { signal });
  return envelope.data as DashboardStatistics;
}

export async function getMethodology(signal?: AbortSignal): Promise<Methodology> {
  const envelope = await request<Methodology>("/methodology", { signal });
  return envelope.data as Methodology;
}

export async function rateClause(
  clauseId: string,
  rating: number,
  notes: string,
): Promise<void> {
  await request(`/clauses/${clauseId}/rating`, {
    method: "POST",
    body: { rating, notes },
  });
}

export function exportUrl(documentId: string, format: "csv" | "json"): string {
  return `${API_BASE_URL}/api/research/export?documentId=${encodeURIComponent(documentId)}&format=${format}`;
}
