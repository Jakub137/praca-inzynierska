import { buildDistributionRange } from "@/lib/analytics/distributionRange";
import { downloadMonthlyPdf, downloadTransactionsCsv } from "@/lib/api/reports";
import { getTodayIso } from "@/lib/goals/deadline";
import {
  buildCsvFallbackFileName,
  buildPdfFileName,
  parseContentDispositionFileName,
} from "@/lib/reports/fileName";

export type ReportFile = {
  readonly blob: Blob;
  readonly fileName: string;
};

// The same whole-month window as the charts, so the file matches what the user sees.
// The name comes from the backend; the fallback is used when the header is hidden from the script.
export async function loadTransactionsCsv(
  token: string,
  months: number,
): Promise<ReportFile> {
  const range = buildDistributionRange(getTodayIso(new Date()), months);
  const { blob, contentDisposition } = await downloadTransactionsCsv(
    token,
    range,
  );
  return {
    blob,
    fileName:
      parseContentDispositionFileName(contentDisposition) ??
      buildCsvFallbackFileName(range),
  };
}

// The backend names the PDF "raport_RRRR-MM.pdf"; the app uses the Polish month name (T-087).
export async function loadMonthlyPdf(
  token: string,
  month: string,
): Promise<ReportFile> {
  const { blob } = await downloadMonthlyPdf(token, month);
  return { blob, fileName: buildPdfFileName(month) };
}
