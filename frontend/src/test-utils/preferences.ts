import { vi } from "vitest";
import type { PreferencesContextValue } from "@/lib/preferences/preferencesContext";
import type { PreferencesResponse } from "@/types/api";

// The defaults of a new account (T-101).
export const TEST_PREFERENCES: PreferencesResponse = {
  budgetAlertsEnabled: true,
  aiSuggestionsEnabled: true,
  weeklyEmailDigestEnabled: false,
  theme: "LIGHT",
};

export function makePreferencesValue(
  overrides: Partial<PreferencesContextValue> = {},
): PreferencesContextValue {
  return {
    status: "ready",
    preferences: TEST_PREFERENCES,
    retry: vi.fn(),
    save: vi.fn<PreferencesContextValue["save"]>(() => Promise.resolve()),
    ...overrides,
  };
}
