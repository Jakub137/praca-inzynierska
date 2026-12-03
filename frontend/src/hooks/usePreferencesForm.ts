import { type FormEvent, useRef, useState } from "react";
import { usePreferences } from "@/hooks/usePreferences";
import { useToast } from "@/hooks/useToast";
import { getUserMessage } from "@/lib/api/errors";
import type { PreferencesStatus } from "@/lib/preferences/preferencesContext";
import type { UpdatePreferencesRequest } from "@/types/api";

export const PREFERENCES_SAVED_MESSAGE = "Ustawienia zostały zapisane";

type UsePreferencesFormOptions = {
  // Called after a successful save, once the toast is shown.
  onSaved: () => void;
};

export type PreferencesFormState = {
  readonly status: PreferencesStatus;
  // The saved preferences with the user's edits; undefined until they are loaded.
  readonly values: UpdatePreferencesRequest | undefined;
  readonly isSubmitting: boolean;
  // Message of the last failed save; null when there is none.
  readonly submitError: string | null;
  readonly setValue: <Key extends keyof UpdatePreferencesRequest>(
    key: Key,
    value: UpdatePreferencesRequest[Key],
  ) => void;
  readonly handleSubmit: (event: FormEvent<HTMLFormElement>) => void;
  readonly retry: () => void;
};

export function usePreferencesForm({
  onSaved,
}: UsePreferencesFormOptions): PreferencesFormState {
  const { status, preferences, retry, save } = usePreferences();
  const { showToast } = useToast();
  // Null until the first edit: the form then shows the saved preferences as they are.
  const [draft, setDraft] = useState<UpdatePreferencesRequest | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  // The state drives the button; the ref also blocks a second submit event that arrives before the re-render.
  const isSendingRef = useRef(false);
  const values = draft ?? preferences;

  function setValue<Key extends keyof UpdatePreferencesRequest>(
    key: Key,
    value: UpdatePreferencesRequest[Key],
  ) {
    if (values === undefined) {
      return;
    }
    setDraft({ ...values, [key]: value });
    setSubmitError(null);
  }

  async function submit(request: UpdatePreferencesRequest) {
    isSendingRef.current = true;
    setSubmitError(null);
    setIsSubmitting(true);
    try {
      await save(request);
      showToast(PREFERENCES_SAVED_MESSAGE);
      onSaved();
    } catch (error) {
      setSubmitError(getUserMessage(error));
    } finally {
      isSendingRef.current = false;
      setIsSubmitting(false);
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (values === undefined || isSendingRef.current) {
      return;
    }
    void submit(values);
  }

  return {
    status,
    values,
    isSubmitting,
    submitError,
    setValue,
    handleSubmit,
    retry,
  };
}
