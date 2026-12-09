import {
  formatRemainingErrors,
  formatRowError,
} from "@/lib/transactions/importMessages";
import type { ImportRowError } from "@/types/api";

const MAX_VISIBLE_ERRORS = 20;

type ImportRowErrorListProps = {
  errors: readonly ImportRowError[];
};

export function ImportRowErrorList({ errors }: ImportRowErrorListProps) {
  const hidden = errors.length - MAX_VISIBLE_ERRORS;
  return (
    <div className="flex flex-col gap-1 text-sm text-ink">
      <ul aria-label="Błędy w pliku" className="list-disc pl-5 wrap-break-word">
        {errors.slice(0, MAX_VISIBLE_ERRORS).map((error, index) => (
          <li key={`${error.row}-${error.field}-${index}`}>
            {formatRowError(error)}
          </li>
        ))}
      </ul>
      {hidden > 0 && <p>{formatRemainingErrors(hidden)}</p>}
    </div>
  );
}
