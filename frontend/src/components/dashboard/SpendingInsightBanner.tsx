import Link from "next/link";
import { BarChartIcon } from "@/components/icons/BarChartIcon";
import type { DashboardInsightState } from "@/hooks/useDashboardInsight";
import { buildBudgetsHref } from "@/lib/budgets/period";
import { FOCUS_RING } from "@/lib/focusRing";

const TITLE = "Analiza wydatków:";

type SpendingInsightBannerProps = {
  state: DashboardInsightState;
};

// The insight is a statistical rule computed by the backend (this month above the 3-month average),
// not a language model, so the banner uses the brand colours and not the purple AI tokens.
// A hint, not a widget: while loading, after an error and without an anomaly nothing is rendered,
// so there is no empty frame, no skeleton and no retry button.
export function SpendingInsightBanner({ state }: SpendingInsightBannerProps) {
  if (state.status !== "ready" || state.insight === null) {
    return null;
  }
  const { categoryId, categoryName, message } = state.insight;

  return (
    <section
      aria-label="Analiza wydatków"
      className="flex flex-col gap-3 rounded-lg border border-brand/30 bg-card p-4 sm:flex-row sm:items-center sm:justify-between"
    >
      <div className="flex min-w-0 items-start gap-3">
        <BarChartIcon className="mt-0.5 size-5 shrink-0 text-brand-text" />
        <p className="min-w-0 text-sm text-ink">
          <span className="font-semibold text-brand-text">{TITLE}</span>{" "}
          {message}
        </p>
      </div>
      <Link
        href={buildBudgetsHref(null, categoryId)}
        aria-label={`Dostosuj limit: ${categoryName}`}
        className={`inline-flex min-h-11 shrink-0 items-center text-sm font-medium text-brand-text hover:underline ${FOCUS_RING}`}
      >
        Dostosuj limit <span aria-hidden="true">→</span>
      </Link>
    </section>
  );
}
