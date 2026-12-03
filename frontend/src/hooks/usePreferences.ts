import { useContext } from "react";
import {
  PreferencesContext,
  type PreferencesContextValue,
} from "@/lib/preferences/preferencesContext";

export function usePreferences(): PreferencesContextValue {
  return useContext(PreferencesContext);
}
