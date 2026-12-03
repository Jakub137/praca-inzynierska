"use client";

import { useState } from "react";
import { DashboardSection } from "@/components/dashboard/DashboardSection";
import { ReportDownloadButton } from "@/components/reports/ReportDownloadButton";
import { Alert } from "@/components/ui/Alert";
import { SelectField } from "@/components/ui/SelectField";
import {
  type DownloadState,
  useReportDownload,
} from "@/hooks/useReportDownload";
import {
  type AnalyticsMonths,
  getAnalyticsPeriodLabel,
} from "@/lib/analytics/period";
import { loadMonthlyPdf, loadTransactionsCsv } from "@/lib/reports/loaders";
import type { MonthOption } from "@/lib/transactions/months";

const TITLE = "Eksport raportów";

type ReportExportCardProps = {
  // The period chosen above the charts; the CSV covers the same months.
  months: AnalyticsMonths;
  // The last months for the PDF, built on the server like on the budgets page.
  monthOptions: readonly MonthOption[];
};

type DownloadErrorProps = {
  state: DownloadState;
};

function DownloadError({ state }: DownloadErrorProps) {
  if (state.status !== "error") {
    return null;
  }
  return <Alert variant="error">{state.message}</Alert>;
}

export function ReportExportCard({
  months,
  monthOptions,
}: ReportExportCardProps) {
  const csv = useReportDownload();
  const pdf = useReportDownload();
  const [month, setMonth] = useState(monthOptions[0].value);

  return (
    <DashboardSection title={TITLE}>
      <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
        <div className="flex flex-col gap-3">
          <h3 className="text-sm font-semibold text-ink">Transakcje (CSV)</h3>
          <p className="text-sm text-muted">
            Wszystkie transakcje z okresu wybranego w filtrze „Okres”:{" "}
            {getAnalyticsPeriodLabel(months)}.
          </p>
          <ReportDownloadButton
            label="Eksportuj do CSV"
            loading={csv.state.status === "loading"}
            variant="secondary"
            onClick={() => {
              void csv.download((token) => loadTransactionsCsv(token, months));
            }}
          />
          <DownloadError state={csv.state} />
        </div>
        <div className="flex flex-col gap-3">
          <h3 className="text-sm font-semibold text-ink">
            Raport miesięczny (PDF)
          </h3>
          <SelectField
            id="report-month"
            label="Miesiąc raportu"
            value={month}
            onChange={setMonth}
            fullWidth
          >
            {monthOptions.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </SelectField>
          <ReportDownloadButton
            label="Pobierz raport PDF"
            loading={pdf.state.status === "loading"}
            variant="primary"
            onClick={() => {
              void pdf.download((token) => loadMonthlyPdf(token, month));
            }}
          />
          <DownloadError state={pdf.state} />
        </div>
      </div>
    </DashboardSection>
  );
}
