"use client";

import type { ReactNode } from "react";
import { usePreferencesState } from "@/hooks/usePreferencesState";
import { useThemeSync } from "@/hooks/useThemeSync";
import { PreferencesContext } from "@/lib/preferences/preferencesContext";

type PreferencesProviderProps = {
  children: ReactNode;
};

export function PreferencesProvider({ children }: PreferencesProviderProps) {
  const value = usePreferencesState();
  useThemeSync(value.preferences?.theme);

  return (
    <PreferencesContext.Provider value={value}>
      {children}
    </PreferencesContext.Provider>
  );
}
