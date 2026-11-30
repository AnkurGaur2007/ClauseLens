import { describe, expect, it } from "vitest";

import { formatBytes, validateDocumentFile } from "./file-validation";

describe("validateDocumentFile", () => {
  it("accepts a PDF and a DOCX", () => {
    expect(validateDocumentFile({ name: "agreement.pdf", size: 2048 }).ok).toBe(true);
    expect(validateDocumentFile({ name: "contract.DOCX", size: 4096 }).ok).toBe(true);
  });

  it("rejects other extensions", () => {
    const result = validateDocumentFile({ name: "virus.exe", size: 100 });
    expect(result.ok).toBe(false);
    if (!result.ok) {
      expect(result.message).toMatch(/PDF or DOCX/);
    }
  });

  it("rejects a renamed executable by extension-independent checks only on the server, but blocks unknown extensions", () => {
    const result = validateDocumentFile({ name: "agreement.pdf.exe", size: 100 });
    expect(result.ok).toBe(false);
  });

  it("rejects empty files", () => {
    const result = validateDocumentFile({ name: "empty.pdf", size: 0 });
    expect(result.ok).toBe(false);
    if (!result.ok) {
      expect(result.message).toMatch(/empty/i);
    }
  });

  it("rejects files over 10 MB", () => {
    const result = validateDocumentFile({ name: "large.pdf", size: 10 * 1024 * 1024 + 1 });
    expect(result.ok).toBe(false);
    if (!result.ok) {
      expect(result.message).toMatch(/10 MB/);
    }
  });
});

describe("formatBytes", () => {
  it("formats bytes, kilobytes, and megabytes", () => {
    expect(formatBytes(512)).toBe("512 B");
    expect(formatBytes(2048)).toBe("2.0 KB");
    expect(formatBytes(3 * 1024 * 1024)).toBe("3.0 MB");
    expect(formatBytes(null)).toBe("—");
  });
});
