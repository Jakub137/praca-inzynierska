import { useEffect } from "react";
import { startThemeSync, storeTheme } from "@/lib/preferences/theme";
import type { Theme } from "@/types/api";

// undefined: the preferences are not known yet, so the attribute set by the script in <head> stays.
export function useThemeSync(theme: Theme | undefined): void {
  useEffect(() => {
    if (theme === undefined) {
      return;
    }
    storeTheme(theme);
    return startThemeSync(theme);
  }, [theme]);
}
