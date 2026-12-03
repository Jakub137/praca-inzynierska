import { createContext } from "react";
import type {
  PreferencesResponse,
  UpdatePreferencesRequest,
} from "@/types/api";

export type PreferencesStatus = "loading" | "ready" | "error";

export type PreferencesContextValue = {
  readonly status: PreferencesStatus;
  // Defined only when the status is "ready".
  readonly preferences: PreferencesResponse | undefined;
  readonly retry: () => void;
  // Rejects with the failure; on success the new state replaces the old one.
  readonly save: (request: UpdatePreferencesRequest) => Promise<void>;
};

// Without a provider (most tests) the preferences are simply not known yet.
const NOT_LOADED: PreferencesContextValue = {
  status: "loading",
  preferences: undefined,
  retry: () => {},
  save: () => Promise.reject(new Error("PreferencesProvider is missing")),
};

export const PreferencesContext =
  createContext<PreferencesContextValue>(NOT_LOADED);
