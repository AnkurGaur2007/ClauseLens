import { describe, expect, it } from "vitest";

import { segmentText } from "./highlights";

describe("segmentText", () => {
  it("splits plain text and highlights around offsets", () => {
    const segments = segmentText("The Tenant shall pay.", [
      { start: 4, end: 10, type: "TERM" },
    ]);
    expect(segments).toEqual([
      { text: "The ", type: null },
      { text: "Tenant", type: "TERM" },
      { text: " shall pay.", type: null },
    ]);
  });

  it("handles adjacent spans", () => {
    const segments = segmentText("abcdef", [
      { start: 0, end: 3, type: "TERM" },
      { start: 3, end: 6, type: "VAGUE" },
    ]);
    expect(segments).toEqual([
      { text: "abc", type: "TERM" },
      { text: "def", type: "VAGUE" },
    ]);
  });

  it("keeps the first-starting range when spans overlap", () => {
    const segments = segmentText("The indemnification clause", [
      { start: 4, end: 13, type: "TERM" },
      { start: 8, end: 21, type: "REFERENCE" },
    ]);
    expect(segments[1]).toEqual({ text: "indemnifi", type: "TERM" });
    expect(segments[2]).toEqual({ text: "cation clause", type: null });
  });

  it("clips out-of-range offsets and ignores empty ranges", () => {
    const segments = segmentText("café", [
      { start: -5, end: 3, type: "TERM" },
      { start: 4, end: 4, type: "VAGUE" },
      { start: 3, end: 99, type: "REFERENCE" },
    ]);
    expect(segments.map((segment) => segment.text).join("")).toBe("café");
  });

  it("returns an empty array for empty text", () => {
    expect(segmentText("", [])).toEqual([]);
  });
});
