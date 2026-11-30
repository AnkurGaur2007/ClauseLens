"use client";

import { useEffect, useState } from "react";

import { ApiClientError } from "@/lib/api/client";
import { getDocument } from "@/lib/api/documents";
import type { DocumentDetail } from "@/lib/api/types";

export const POLL_INTERVAL_MS = 1500;

/**
 * Loads a document and polls while the pipeline is still running. Stops as soon as the API reports
 * the document as settled, so the client never depends on a client-side status list.
 */
export function useDocumentPolling(documentId: string | null) {
  const [document, setDocument] = useState<DocumentDetail | null>(null);
  const [loading, setLoading] = useState(Boolean(documentId));
  const [error, setError] = useState<string | null>(null);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    if (!documentId) {
      return;
    }
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const tick = () => {
      getDocument(documentId)
        .then((data) => {
          if (cancelled) {
            return;
          }
          setDocument(data);
          setError(null);
          setLoading(false);
          if (!data.settled) {
            timer = setTimeout(tick, POLL_INTERVAL_MS);
          }
        })
        .catch((cause: unknown) => {
          if (cancelled) {
            return;
          }
          setError(cause instanceof ApiClientError ? cause.message : "Could not load this document.");
          setLoading(false);
        });
    };

    tick();
    return () => {
      cancelled = true;
      if (timer) {
        clearTimeout(timer);
      }
    };
  }, [documentId, reloadKey]);

  return {
    document,
    loading,
    error,
    reload: () => {
      setLoading(true);
      setReloadKey((key) => key + 1);
    },
  };
}
