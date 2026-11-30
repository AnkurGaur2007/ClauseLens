export type ProcessingStatus =
  | "UPLOADED"
  | "EXTRACTING"
  | "EXTRACTED"
  | "SEGMENTING"
  | "SEGMENTED"
  | "ANALYZING"
  | "COMPLETED"
  | "FAILED";

export type DocumentSourceType = "FILE" | "PASTED";

export type UserRole = "USER" | "ADMIN";

export interface User {
  id: string;
  name: string;
  email: string;
  role: UserRole;
  createdAt: string;
}

export interface PageOffset {
  pageNumber: number;
  startOffset: number;
  endOffset: number;
}

export interface ExtractionInfo {
  method: string;
  charCount: number;
  wordCount: number;
  extractedAt: string;
}

export interface DocumentSummary {
  id: string;
  title: string;
  originalFilename: string | null;
  contentType: string;
  sourceType: DocumentSourceType;
  fileSizeBytes: number | null;
  pageCount: number | null;
  processingStatus: ProcessingStatus;
  /** True when the client can stop polling: failed, completed, or resting at the last stage. */
  settled: boolean;
  failureReason: string | null;
  uploadedAt: string;
  completedAt: string | null;
}

export interface DocumentDetail extends DocumentSummary {
  extraction: ExtractionInfo | null;
}

export interface DocumentText {
  documentId: string;
  text: string;
  pages: PageOffset[];
  extraction: ExtractionInfo;
}

export interface PageMeta {
  /** 1-based page number. */
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type ClauseType =
  | "NUMBERED"
  | "HEADING"
  | "PARAGRAPH"
  | "SENTENCE"
  | "UNCLASSIFIED";

export interface Clause {
  id: string;
  documentId: string;
  parentClauseId: string | null;
  clauseNumber: string | null;
  heading: string | null;
  pageNumber: number | null;
  sequenceNumber: number;
  startOffset: number;
  endOffset: number;
  originalText: string;
  clauseType: ClauseType;
  depth: number;
  flags: string[];
}

export type ComplexityCategory = "LOW" | "MODERATE" | "HIGH";

export interface OffsetHit {
  text: string;
  startOffset: number;
  endOffset: number;
}

export interface ScoreComponent {
  indicator: string;
  rawValues: Record<string, number>;
  normalisedValue: number;
  weight: number;
  contribution: number;
  reason: string;
}

export interface AnalysisWarning {
  type: string;
  message: string;
  startOffset?: number | null;
  endOffset?: number | null;
}

export interface DetectedTermHit {
  id: string;
  term: string;
  category: string;
  definition: string;
  startOffset: number;
  endOffset: number;
}

export interface Explanation {
  id: string;
  whyHard: string;
  simplifiedText: string | null;
  keyTerms: { term: string; category: string; generalMeaning: string }[];
  preservationPassed: boolean;
  preservationReasons: string[];
  generatedBy: string;
  disclaimer: string;
  createdAt: string;
}

export interface ClauseAnalysis {
  id: string;
  clauseId: string;
  analysisRunId: string;
  complexityScore: number | null;
  complexityCategory: ComplexityCategory | null;
  scoreUnavailableReason: string | null;
  lowConfidence: boolean;
  sentenceCount: number;
  wordCount: number;
  avgSentenceLength: number;
  difficultWordCount: number;
  legalTermCount: number;
  fleschReadingEase: number | null;
  fleschKincaidGrade: number | null;
  indicatorScores: Record<string, number>;
  features: Record<string, unknown>;
  warnings: AnalysisWarning[];
  scoreBreakdown: ScoreComponent[];
  configVersion: string;
  processingMs: number | null;
  detectedTerms: DetectedTermHit[];
  explanation: Explanation | null;
  createdAt: string;
}

export interface DocumentAnalysisSummary {
  documentId: string;
  latestRunId: string;
  configVersion: string;
  methodName: string;
  nlpBackend: string;
  analyzedAt: string;
  clauseCount: number;
  scoredClauseCount: number;
  overallComplexity: number | null;
  overallCategory: ComplexityCategory | null;
  distribution: Record<string, number>;
  topClauses: {
    clauseId: string;
    clauseNumber: string | null;
    heading: string | null;
    score: number;
    category: ComplexityCategory;
    excerpt: string;
  }[];
}

export interface DashboardStatistics {
  documentCount: number;
  clauseCount: number;
  analysedClauseCount: number;
  averageComplexityScore: number | null;
  highComplexityCount: number;
  categoryDistribution: Record<string, number>;
  recentDocuments: {
    id: string;
    title: string;
    processingStatus: ProcessingStatus;
    uploadedAt: string;
    complexityScore: number | null;
  }[];
}

export interface Methodology {
  configVersion: string;
  methodName: string;
  summary: string;
  indicators: { name: string; description: string; weight: number; floor: number; ceiling: number }[];
  bands: { lowMax: number; moderateMax: number };
  formulas: string[];
  limitations: string[];
  disclaimers: string[];
}

export interface LegalTerm {
  id: string;
  term: string;
  plainMeaning: string;
  exampleUsage: string | null;
  category: string;
  aliases: string[];
}

export interface ApiErrorPayload {
  code: string;
  message: string;
  details?: Record<string, unknown> | null;
}

export interface ApiMeta {
  requestId: string;
  timestamp: string;
  page: PageMeta | null;
}

export interface ApiEnvelope<T> {
  data: T | null;
  error: ApiErrorPayload | null;
  meta: ApiMeta;
}
