import type { Theme } from "@/types/api";

export const THEME_STORAGE_KEY = "saldo_theme";

const DARK_SCHEME_QUERY = "(prefers-color-scheme: dark)";

export type ResolvedTheme = "light" | "dark";

export function resolveTheme(
  theme: Theme,
  prefersDark: boolean,
): ResolvedTheme {
  if (theme === "SYSTEM") {
    return prefersDark ? "dark" : "light";
  }
  return theme === "DARK" ? "dark" : "light";
}

export function storeTheme(theme: Theme): void {
  try {
    window.localStorage.setItem(THEME_STORAGE_KEY, theme);
  } catch {
    // Storage can be blocked (private mode); the saved preference still comes from the API.
  }
}

// Sets data-theme on <html> now and, for SYSTEM, whenever the device changes its colour scheme.
// Returns the cleanup that removes the listener.
export function startThemeSync(theme: Theme): () => void {
  const query = window.matchMedia(DARK_SCHEME_QUERY);
  const apply = () => {
    document.documentElement.dataset.theme = resolveTheme(theme, query.matches);
  };
  apply();
  if (theme !== "SYSTEM") {
    return () => {};
  }
  query.addEventListener("change", apply);
  return () => query.removeEventListener("change", apply);
}

// Runs in <head> before the first paint, with the same rules as resolveTheme.
// A missing or unknown stored value means light.
export const THEME_INIT_SCRIPT = `(function(){try{var t=window.localStorage.getItem("${THEME_STORAGE_KEY}");var d=window.matchMedia("${DARK_SCHEME_QUERY}").matches;document.documentElement.dataset.theme=t==="DARK"||(t==="SYSTEM"&&d)?"dark":"light"}catch(e){}})();`;
