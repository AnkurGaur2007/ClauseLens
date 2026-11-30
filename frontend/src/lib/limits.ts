/**
 * Client-side mirrors of the server's limits (see .env.example). They only give fast feedback;
 * the backend re-checks everything.
 */
export const MAX_FILE_BYTES = 10 * 1024 * 1024;
export const MAX_PASTED_CHARACTERS = 200_000;
export const ACCEPTED_EXTENSIONS = [".pdf", ".docx"] as const;
export const ACCEPT_ATTRIBUTE =
  "application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document,.pdf,.docx";
