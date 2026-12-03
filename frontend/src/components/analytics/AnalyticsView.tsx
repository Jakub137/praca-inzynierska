import { AnalyticsPeriodSelect } from "@/components/analytics/AnalyticsPeriodSelect";
import { CategoryDistributionCard } from "@/components/analytics/CategoryDistributionCard";
import { MonthlyBalanceCard } from "@/components/analytics/MonthlyBalanceCard";
import { ReportExportCard } from "@/components/reports/ReportExportCard";
import type { AnalyticsMonths } from "@/lib/analytics/period";
import type { MonthOption } from "@/lib/transactions/months";

type AnalyticsViewProps = {
  months: AnalyticsMonths;
  monthOptions: readonly MonthOption[];
};

// The cards get only the number of months: each chart loads its own data.
export function AnalyticsView({ months, monthOptions }: AnalyticsViewProps) {
  return (
    <div className="flex flex-col gap-6">
      <AnalyticsPeriodSelect months={months} />
      <div className="grid grid-cols-1 items-start gap-6 xl:grid-cols-2">
        <MonthlyBalanceCard months={months} />
        <CategoryDistributionCard months={months} />
      </div>
      <ReportExportCard months={months} monthOptions={monthOptions} />
    </div>
  );
}
