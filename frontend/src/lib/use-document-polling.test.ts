// @vitest-environment jsdom
import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { useDocumentPolling } from "./use-document-polling";
import type { DocumentDetail } from "@/lib/api/types";

vi.mock("@/lib/api/documents", () => ({ getDocument: vi.fn() }));

import { getDocument } from "@/lib/api/documents";

function documentWith(overrides: Partial<DocumentDetail>): DocumentDetail {
  return {
    id: "doc-1",
    title: "Tenancy agreement",
    originalFilename: "tenancy.pdf",
    contentType: "application/pdf",
    sourceType: "FILE",
    fileSizeBytes: 1024,
    pageCount: 2,
    processingStatus: "EXTRACTING",
    settled: false,
    failureReason: null,
    uploadedAt: "2026-01-01T00:00:00Z",
    completedAt: null,
    extraction: null,
    ...overrides,
  };
}

describe("useDocumentPolling", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.mocked(getDocument).mockReset();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("polls until the document settles, then stops", async () => {
    vi.mocked(getDocument)
      .mockResolvedValueOnce(documentWith({ processingStatus: "EXTRACTING" }))
      .mockResolvedValueOnce(documentWith({
        processingStatus: "EXTRACTED",
        settled: true,
        completedAt: "2026-01-01T00:00:02Z",
      }));

    const { result } = renderHook(() => useDocumentPolling("doc-1"));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(0);
    });

    expect(getDocument).toHaveBeenCalledTimes(1);
    expect(result.current.document?.settled).toBe(false);

    await act(async () => {
      await vi.advanceTimersByTimeAsync(1500);
    });

    expect(getDocument).toHaveBeenCalledTimes(2);
    expect(result.current.document?.processingStatus).toBe("EXTRACTED");
    expect(result.current.document?.settled).toBe(true);

    await act(async () => {
      await vi.advanceTimersByTimeAsync(10_000);
    });

    expect(getDocument).toHaveBeenCalledTimes(2);
  });

  it("stops polling when a request fails", async () => {
    vi.mocked(getDocument).mockRejectedValueOnce(new Error("offline"));

    const { result } = renderHook(() => useDocumentPolling("doc-1"));

    await act(async () => {
      await vi.advanceTimersByTimeAsync(0);
    });

    expect(result.current.error).toBe("Could not load this document.");

    await act(async () => {
      await vi.advanceTimersByTimeAsync(10_000);
    });

    expect(getDocument).toHaveBeenCalledTimes(1);
  });
});
