export type HighlightType = "TERM" | "VAGUE" | "REFERENCE" | "CROSS_REFERENCE";

export interface Highlight {
  start: number;
  end: number;
  type: HighlightType;
}

export interface Segment {
  text: string;
  type: HighlightType | null;
}

/**
 * Turns clause text plus UTF-16 offsets into renderable spans. Overlaps keep the first-starting,
 * longest range; later overlapping ranges are clipped away, and adjacent plain text is merged.
 */
export function segmentText(text: string, highlights: Highlight[]): Segment[] {
  if (!text) {
    return [];
  }
  const ranges = highlights
    .filter((hit) => Number.isFinite(hit.start) && Number.isFinite(hit.end))
    .map((hit) => ({
      ...hit,
      start: Math.max(0, Math.min(hit.start, text.length)),
      end: Math.max(0, Math.min(hit.end, text.length)),
    }))
    .filter((hit) => hit.end > hit.start)
    .sort((a, b) => a.start - b.start || b.end - a.end);

  const segments: Segment[] = [];
  let cursor = 0;
  for (const hit of ranges) {
    if (hit.start < cursor) {
      continue;
    }
    if (hit.start > cursor) {
      segments.push({ text: text.slice(cursor, hit.start), type: null });
    }
    segments.push({ text: text.slice(hit.start, hit.end), type: hit.type });
    cursor = hit.end;
  }
  if (cursor < text.length) {
    segments.push({ text: text.slice(cursor), type: null });
  }
  return segments;
}

export function analysisHighlights(features: Record<string, unknown>, terms: { startOffset: number; endOffset: number }[]): Highlight[] {
  const hits: Highlight[] = terms.map((term) => ({
    start: term.startOffset,
    end: term.endOffset,
    type: "TERM",
  }));
  const lists: [string, HighlightType][] = [
    ["vagueQualifiers", "VAGUE"],
    ["unspecifiedReferences", "REFERENCE"],
    ["crossReferences", "CROSS_REFERENCE"],
  ];
  for (const [key, type] of lists) {
    const values = features[key];
    if (!Array.isArray(values)) {
      continue;
    }
    for (const value of values) {
      if (value && typeof value === "object") {
        const hit = value as { startOffset?: number; endOffset?: number };
        if (typeof hit.startOffset === "number" && typeof hit.endOffset === "number") {
          hits.push({ start: hit.startOffset, end: hit.endOffset, type });
        }
      }
    }
  }
  return hits;
}
