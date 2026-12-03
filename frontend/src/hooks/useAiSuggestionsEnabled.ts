import { usePreferences } from "@/hooks/usePreferences";

// While the preferences load the answer is false, so a hint the user turned off never flashes.
// When they cannot be loaded the answer is true: the default of a new account.
export function useAiSuggestionsEnabled(): boolean {
  const { status, preferences } = usePreferences();
  if (status === "error") {
    return true;
  }
  return preferences?.aiSuggestionsEnabled ?? false;
}
