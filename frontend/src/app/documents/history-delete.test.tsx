// @vitest-environment jsdom
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import "@testing-library/jest-dom/vitest";

const mocks = vi.hoisted(() => ({
  notify: vi.fn(),
  push: vi.fn(),
  replace: vi.fn(),
  listDocuments: vi.fn(),
  deleteDocument: vi.fn(),
  getDocumentSummary: vi.fn(),
}));

vi.mock("next/navigation", () => ({
  useRouter: () => ({ push: mocks.push, replace: mocks.replace }),
}));

vi.mock("@/components/auth-provider", () => ({
  useAuth: () => ({
    user: { id: "user-1", name: "Ada", email: "ada@example.com", role: "USER", createdAt: "2026-01-01T00:00:00Z" },
    loading: false,
  }),
}));

vi.mock("@/components/toast-provider", () => ({
  useToast: () => ({ notify: mocks.notify }),
}));

vi.mock("@/lib/api/documents", () => ({
  listDocuments: mocks.listDocuments,
  deleteDocument: mocks.deleteDocument,
}));

vi.mock("@/lib/api/analysis", () => ({
  getDocumentSummary: mocks.getDocumentSummary,
}));

import DocumentsPage from "./page";

const document = {
  id: "doc-1",
  title: "Tenancy agreement",
  originalFilename: "tenancy.pdf",
  contentType: "application/pdf",
  sourceType: "FILE" as const,
  fileSizeBytes: 1024,
  pageCount: 2,
  processingStatus: "COMPLETED" as const,
  settled: true,
  failureReason: null,
  uploadedAt: "2026-01-01T00:00:00Z",
  completedAt: "2026-01-01T00:00:05Z",
};

describe("documents history deletion", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.listDocuments.mockResolvedValue({
      items: [document],
      page: { page: 1, size: 10, totalElements: 1, totalPages: 1 },
    });
    mocks.getDocumentSummary.mockResolvedValue({
      documentId: "doc-1",
      latestRunId: "run-1",
      configVersion: "1.0.0",
      methodName: "weighted-indicators",
      nlpBackend: "heuristic",
      analyzedAt: "2026-01-01T00:00:06Z",
      clauseCount: 4,
      scoredClauseCount: 4,
      overallComplexity: 42.1,
      overallCategory: "MODERATE",
      distribution: { LOW: 1, MODERATE: 2, HIGH: 1 },
      topClauses: [],
    });
    mocks.deleteDocument.mockResolvedValue(undefined);
  });

  it("confirms, deletes and reports success, then reloads the table", async () => {
    const user = userEvent.setup();
    vi.spyOn(window, "confirm").mockReturnValue(true);
    render(<DocumentsPage />);

    expect(await screen.findByText("Tenancy agreement")).toBeInTheDocument();
    const callsBefore = mocks.listDocuments.mock.calls.length;

    await user.click(screen.getByRole("button", { name: "Delete Tenancy agreement" }));

    await waitFor(() => expect(mocks.deleteDocument).toHaveBeenCalledWith("doc-1"));
    expect(window.confirm).toHaveBeenCalledWith(expect.stringContaining("Tenancy agreement"));
    expect(mocks.notify).toHaveBeenCalledWith("Document deleted.", "success");
    await waitFor(() => expect(mocks.listDocuments.mock.calls.length).toBeGreaterThan(callsBefore));
  });

  it("does nothing when the confirmation is cancelled", async () => {
    const user = userEvent.setup();
    vi.spyOn(window, "confirm").mockReturnValue(false);
    render(<DocumentsPage />);

    await screen.findByText("Tenancy agreement");
    await user.click(screen.getByRole("button", { name: "Delete Tenancy agreement" }));

    expect(mocks.deleteDocument).not.toHaveBeenCalled();
  });
});
