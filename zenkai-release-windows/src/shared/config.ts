import { loadDotEnv } from "./load-env";

loadDotEnv();

export const WEB_URL =
  process.env.ZENKAI_WEB_URL ?? process.env.VITE_SITE_URL ?? "";

export const ALLOWED_ORIGINS: readonly string[] = [
  process.env.ZENKAI_WEB_URL,
  process.env.ZENKAI_API_BASE,
  process.env.ZENKAI_API_FALLBACK_BASE,
  process.env.VITE_SITE_URL,
]
  .map((u) => {
    if (!u) return "";
    try {
      return new URL(u).origin;
    } catch {
      return "";
    }
  })
  .filter(Boolean);

export const API_BASE =
  process.env.ZENKAI_API_BASE ?? process.env.VITE_API_BASE ?? "";

export const API_FALLBACK_BASE =
  process.env.ZENKAI_API_FALLBACK_BASE ?? "";

export const BARRIER_TOKEN =
  process.env.ZENKAI_BARRIER ?? "";

export const DISCORD_APP_ID = process.env.ZENKAI_DISCORD_APP_ID ?? "";
