import { AlertCircleIcon } from "@/components/icons/AlertCircleIcon";
import { CloseIcon } from "@/components/icons/CloseIcon";
import type { LimitWarning } from "@/lib/budgets/limitWarning";
import { BUDGET_STATUS_PRESENTATION } from "@/lib/budgets/status";
import { FOCUS_RING } from "@/lib/focusRing";

const BORDER_CLASSES: Record<LimitWarning["status"], string> = {
  WARNING: "border-warning",
  EXCEEDED: "border-danger",
};

type LimitWarningBannerProps = {
  warning: LimitWarning | null;
  onDismiss: () => void;
};

export function LimitWarningBanner({
  warning,
  onDismiss,
}: LimitWarningBannerProps) {
  return (
    <>
      {/* Always in the DOM, also when empty: text inserted into an existing region is announced reliably. */}
      <div aria-live="polite" aria-atomic="true" className="sr-only">
        {warning?.message}
      </div>
      {warning !== null && (
        <div
          role="group"
          aria-label="Ostrzeżenie o limicie"
          className={`flex items-center gap-3 rounded-lg border bg-card py-1 pr-1 pl-3 text-sm font-medium ${BORDER_CLASSES[warning.status]} ${BUDGET_STATUS_PRESENTATION[warning.status].textClass}`}
        >
          <AlertCircleIcon className="size-5 shrink-0" />
          <p className="min-w-0 flex-1 wrap-break-word">{warning.message}</p>
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Zamknij ostrzeżenie"
            className={`flex size-11 shrink-0 items-center justify-center rounded-lg text-muted hover:bg-slate-100 hover:text-ink ${FOCUS_RING}`}
          >
            <CloseIcon className="size-5" />
          </button>
        </div>
      )}
    </>
  );
}
