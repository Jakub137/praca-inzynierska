import { renderHook } from "@testing-library/react";
import type { ReactNode } from "react";
import { describe, expect, it } from "vitest";
import { useAiSuggestionsEnabled } from "@/hooks/useAiSuggestionsEnabled";
import {
  PreferencesContext,
  type PreferencesContextValue,
} from "@/lib/preferences/preferencesContext";
import {
  makePreferencesValue,
  TEST_PREFERENCES,
} from "@/test-utils/preferences";

function readFlag(value: PreferencesContextValue): boolean {
  function wrapper({ children }: { children: ReactNode }) {
    return (
      <PreferencesContext.Provider value={value}>
        {children}
      </PreferencesContext.Provider>
    );
  }
  return renderHook(() => useAiSuggestionsEnabled(), { wrapper }).result
    .current;
}

describe("useAiSuggestionsEnabled", () => {
  it("is true when the user keeps the suggestions on", () => {
    expect(readFlag(makePreferencesValue())).toBe(true);
  });

  it("is false when the user turned the suggestions off", () => {
    const value = makePreferencesValue({
      preferences: { ...TEST_PREFERENCES, aiSuggestionsEnabled: false },
    });

    expect(readFlag(value)).toBe(false);
  });

  it("is false while the preferences load", () => {
    const value = makePreferencesValue({
      status: "loading",
      preferences: undefined,
    });

    expect(readFlag(value)).toBe(false);
  });

  it("is true when the preferences could not be loaded", () => {
    const value = makePreferencesValue({
      status: "error",
      preferences: undefined,
    });

    expect(readFlag(value)).toBe(true);
  });
});
