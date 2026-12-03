"use client";

import { useEffect, useRef } from "react";
import { ThemeOptions } from "@/components/settings/ThemeOptions";
import { Alert } from "@/components/ui/Alert";
import { Button } from "@/components/ui/Button";
import { Switch } from "@/components/ui/Switch";
import type { PreferencesFormState } from "@/hooks/usePreferencesForm";
import type { UpdatePreferencesRequest } from "@/types/api";

export const PREFERENCES_LOADING_MESSAGE = "Wczytywanie preferencji…";
export const PREFERENCES_LOAD_ERROR_MESSAGE =
  "Nie udało się wczytać preferencji.";

type BooleanPreference = Exclude<keyof UpdatePreferencesRequest, "theme">;

type SwitchDefinition = {
  readonly key: BooleanPreference;
  readonly label: string;
  readonly description: string;
};

const SWITCHES = [
  {
    key: "budgetAlertsEnabled",
    label: "Alerty o limitach budżetu",
    description:
      "Powiadomimy Cię, gdy wydatki w kategorii zbliżą się do limitu lub go przekroczą.",
  },
  {
    key: "aiSuggestionsEnabled",
    label: "Inteligentne sugestie AI",
    description:
      "Podpowiedzi kategorii przy dodawaniu transakcji i wnioski na stronie głównej.",
  },
  {
    key: "weeklyEmailDigestEnabled",
    label: "Podsumowanie tygodniowe e-mailem",
    description:
      "Co tydzień wyślemy e-mail z wydatkami z poprzedniego tygodnia. Wysyłka działa tylko wtedy, gdy włączono ją na serwerze.",
  },
] as const satisfies readonly SwitchDefinition[];

type PreferencesTabProps = {
  form: PreferencesFormState;
  // Id of the <form>: the submit button sits in the dialog footer and points to it.
  formId: string;
};

export function PreferencesTab({ form, formId }: PreferencesTabProps) {
  const alertRef = useRef<HTMLDivElement>(null);
  const { status, values, isSubmitting, submitError, setValue, handleSubmit } =
    form;

  // After a failed request the focus moves to the message, as in ProfileTab.
  useEffect(() => {
    if (submitError !== null) {
      alertRef.current?.focus();
    }
  }, [submitError]);

  if (values === undefined) {
    if (status === "error") {
      return (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error">{PREFERENCES_LOAD_ERROR_MESSAGE}</Alert>
          <Button variant="secondary" onClick={form.retry}>
            Spróbuj ponownie
          </Button>
        </div>
      );
    }
    return <p className="text-sm text-muted">{PREFERENCES_LOADING_MESSAGE}</p>;
  }

  return (
    <div className="flex flex-col gap-4">
      {submitError !== null && (
        <Alert variant="error" ref={alertRef}>
          {submitError}
        </Alert>
      )}
      <form
        id={formId}
        noValidate
        onSubmit={handleSubmit}
        className="flex flex-col gap-6"
      >
        <div
          role="group"
          aria-label="Powiadomienia"
          className="flex flex-col divide-y divide-line"
        >
          {SWITCHES.map((item) => (
            <Switch
              key={item.key}
              label={item.label}
              description={item.description}
              checked={values[item.key]}
              onChange={(checked) => setValue(item.key, checked)}
              disabled={isSubmitting}
            />
          ))}
        </div>
        <ThemeOptions
          value={values.theme}
          onChange={(theme) => setValue("theme", theme)}
          disabled={isSubmitting}
        />
      </form>
    </div>
  );
}
