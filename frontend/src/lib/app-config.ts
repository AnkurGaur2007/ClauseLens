/** Product display name. Rename the app by setting NEXT_PUBLIC_APP_NAME at build time. */
export const APP_NAME = (process.env.NEXT_PUBLIC_APP_NAME ?? "").trim() || "ClauseLens";
