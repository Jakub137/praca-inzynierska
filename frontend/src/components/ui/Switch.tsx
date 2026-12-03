"use client";

import { useId } from "react";
import { FOCUS_RING } from "@/lib/focusRing";

type SwitchProps = {
  label: string;
  description: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
  disabled?: boolean;
};

export function Switch({
  label,
  description,
  checked,
  onChange,
  disabled = false,
}: SwitchProps) {
  const id = useId();
  const labelId = `${id}-label`;
  const descriptionId = `${id}-description`;

  return (
    <div className="flex min-h-11 items-start justify-between gap-4 py-3">
      <div className="flex min-w-0 flex-col gap-0.5">
        <span id={labelId} className="text-sm font-medium text-ink">
          {label}
        </span>
        <span id={descriptionId} className="text-sm text-muted">
          {description}
        </span>
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-labelledby={labelId}
        aria-describedby={descriptionId}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={`inline-flex h-11 w-14 shrink-0 items-center justify-center rounded-full disabled:cursor-not-allowed disabled:opacity-60 ${FOCUS_RING}`}
      >
        <span
          aria-hidden="true"
          className={`relative h-7 w-12 rounded-full ${checked ? "bg-brand" : "bg-input-border"}`}
        >
          <span
            className={`absolute left-1 top-1 size-5 rounded-full bg-card transition-transform motion-reduce:transition-none ${checked ? "translate-x-5" : "translate-x-0"}`}
          />
        </span>
      </button>
    </div>
  );
}
