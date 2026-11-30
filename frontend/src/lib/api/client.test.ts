// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import { ApiClientError, request } from "./client";

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

const envelope = (data: unknown) => ({
  data,
  error: null,
  meta: { requestId: "req-1", timestamp: "2026-01-01T00:00:00Z", page: null },
});

describe("api request", () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("unwraps a successful envelope", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(envelope([{ id: "doc-1" }])));

    const result = await request<Array<{ id: string }>>("/documents");

    expect(result.data).toEqual([{ id: "doc-1" }]);
    expect(result.meta.requestId).toBe("req-1");
  });

  it("sends cookies and a JSON body on mutations", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(envelope({ id: "doc-1" })));

    await request("/documents/text", { method: "POST", body: { text: "hi" } });

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(init.method).toBe("POST");
    expect(init.credentials).toBe("include");
    expect((init.headers as Record<string, string>)["Content-Type"]).toBe("application/json");
    expect(init.body).toBe(JSON.stringify({ text: "hi" }));
  });

  it("does not attach an Authorization header (the session is an HttpOnly cookie)", async () => {
    fetchMock.mockResolvedValueOnce(jsonResponse(envelope([])));

    await request("/documents");

    const [, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect((init.headers as Record<string, string>).Authorization).toBeUndefined();
  });

  it("throws a typed error with the server error code and field errors", async () => {
    fetchMock.mockResolvedValueOnce(
      jsonResponse(
        {
          data: null,
          error: {
            code: "VALIDATION_FAILED",
            message: "Some fields need attention.",
            details: { fields: [{ field: "email", message: "Enter a valid email address." }] },
          },
          meta: { requestId: "req-2", timestamp: "2026-01-01T00:00:00Z", page: null },
        },
        400,
      ),
    );

    await expect(request("/auth/register", { method: "POST", body: {} })).rejects.toMatchObject({
      code: "VALIDATION_FAILED",
      status: 400,
    });

    try {
      fetchMock.mockResolvedValueOnce(
        jsonResponse(
          {
            data: null,
            error: { code: "VALIDATION_FAILED", message: "Some fields need attention.", details: { fields: [{ field: "email", message: "Bad email" }] } },
            meta: { requestId: "req-3", timestamp: "2026-01-01T00:00:00Z", page: null },
          },
          400,
        ),
      );
      await request("/auth/register", { method: "POST", body: {} });
    } catch (error) {
      expect(error).toBeInstanceOf(ApiClientError);
      expect((error as ApiClientError).fieldErrors()).toEqual({ email: "Bad email" });
    }
  });

  it("handles 204 responses without a body", async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    const result = await request("/documents/doc-1", { method: "DELETE" });

    expect(result.data).toBeNull();
  });

  it("surfaces a cross-origin rejection as a typed error", async () => {
    fetchMock.mockResolvedValueOnce(
      jsonResponse(
        {
          data: null,
          error: { code: "CSRF_ORIGIN_REJECTED", message: "Reload the page.", details: null },
          meta: { requestId: "req-4", timestamp: "2026-01-01T00:00:00Z", page: null },
        },
        403,
      ),
    );

    await expect(request("/auth/logout", { method: "POST", body: {} })).rejects.toMatchObject({
      code: "CSRF_ORIGIN_REJECTED",
      status: 403,
    });
  });

  it("reports a network failure as a typed error", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("Failed to fetch"));

    await expect(request("/documents")).rejects.toMatchObject({
      code: "NETWORK_ERROR",
    });
  });
});
