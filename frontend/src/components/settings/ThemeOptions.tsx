"use client";

import { useId } from "react";
import { CheckIcon } from "@/components/icons/CheckIcon";
import type { Theme } from "@/types/api";

type ThemeOption = {
  readonly value: Theme;
  readonly title: string;
  readonly description: string;
};

const THEME_OPTIONS = [
  {
    value: "LIGHT",
    title: "Jasny",
    description: "Jasne tło, obecny wygląd aplikacji.",
  },
  {
    value: "DARK",
    title: "Ciemny",
    description: "Ciemne tło, mniej męczy oczy wieczorem.",
  },
  {
    value: "SYSTEM",
    title: "Systemowy",
    description: "Dopasuj do ustawień urządzenia.",
  },
] as const satisfies readonly ThemeOption[];

type ThemeOptionsProps = {
  value: Theme;
  onChange: (theme: Theme) => void;
  disabled: boolean;
};

export function ThemeOptions({ value, onChange, disabled }: ThemeOptionsProps) {
  const id = useId();
  const noteId = `${id}-note`;

  return (
    <fieldset aria-describedby={noteId} className="min-w-0">
      <legend className="mb-3 text-sm font-medium text-ink">
        Motyw wyglądu
      </legend>
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
        {THEME_OPTIONS.map((option) => {
          const isSelected = option.value === value;
          return (
            <label
              key={option.value}
              className={`flex min-h-11 cursor-pointer flex-col gap-1 rounded-lg border-2 p-3 has-focus-visible:ring-2 has-focus-visible:ring-brand has-focus-visible:ring-offset-2 ${isSelected ? "border-brand" : "border-slate-300"}`}
            >
              <input
                type="radio"
                name={id}
                value={option.value}
                checked={isSelected}
                onChange={() => onChange(option.value)}
                disabled={disabled}
                className="sr-only"
              />
              <span className="flex items-center justify-between gap-2 text-sm font-medium text-ink">
                {option.title}
                {isSelected && <CheckIcon className="size-4 text-brand" />}
              </span>
              <span className="text-sm text-muted">{option.description}</span>
            </label>
          );
        })}
      </div>
      <p id={noteId} className="mt-3 text-sm text-muted">
        Ciemny wygląd aplikacji jest w przygotowaniu. Wybór zostanie zapisany i
        zastosowany, gdy będzie gotowy.
      </p>
    </fieldset>
  );
}
