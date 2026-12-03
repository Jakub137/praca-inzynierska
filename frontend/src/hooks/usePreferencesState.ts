import { useCallback, useMemo, useState } from "react";
import {
  ERROR_STATE,
  type LoadState,
  type SettledState,
  useAuthenticatedLoad,
} from "@/hooks/useAuthenticatedLoad";
import { getPreferences, updatePreferences } from "@/lib/api/users";
import { readSessionToken } from "@/lib/auth/session";
import type {
  PreferencesContextValue,
  PreferencesStatus,
} from "@/lib/preferences/preferencesContext";
import type {
  PreferencesResponse,
  UpdatePreferencesRequest,
} from "@/types/api";

type PreferencesReady = {
  readonly status: "ready";
  readonly preferences: PreferencesResponse;
};

// The answer of the last successful save, tied to the loaded copy it replaced.
// A new GET (next sign-in, retry) gives a new copy, so an older save is ignored.
type SavedPreferences = {
  readonly basedOn: PreferencesResponse;
  readonly preferences: PreferencesResponse;
};

// Any failure becomes "error": the API detail is never shown.
async function loadPreferences(): Promise<SettledState<PreferencesReady>> {
  const token = readSessionToken();
  if (token === undefined) {
    return ERROR_STATE;
  }
  try {
    return { status: "ready", preferences: await getPreferences(token) };
  } catch {
    return ERROR_STATE;
  }
}

function toStatus(state: LoadState<PreferencesReady>): PreferencesStatus {
  return state.status === "ready" || state.status === "error"
    ? state.status
    : "loading";
}

export function usePreferencesState(): PreferencesContextValue {
  const { state, retry } = useAuthenticatedLoad(loadPreferences);
  const [saved, setSaved] = useState<SavedPreferences | null>(null);
  const status = toStatus(state);
  const loaded = state.status === "ready" ? state.preferences : undefined;
  const savedForLoaded =
    saved !== null && saved.basedOn === loaded ? saved.preferences : undefined;
  // A save replaces the loaded copy without a second GET.
  const preferences =
    loaded === undefined ? undefined : (savedForLoaded ?? loaded);

  const save = useCallback(
    async (request: UpdatePreferencesRequest) => {
      if (loaded === undefined) {
        throw new Error("Preferences are not loaded");
      }
      const token = readSessionToken();
      if (token === undefined) {
        throw new Error("Missing session token");
      }
      const response = await updatePreferences(token, request);
      setSaved({ basedOn: loaded, preferences: response });
    },
    [loaded],
  );

  return useMemo(
    () => ({ status, preferences, retry, save }),
    [status, preferences, retry, save],
  );
}
