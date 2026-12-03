import type { DateRange } from "@/lib/analytics/distributionRange";
import { type ApiDownload, apiDownload } from "@/lib/api/client";

// Protected endpoint. A streamed CSV of the transactions of the range, both dates inclusive.
export function downloadTransactionsCsv(
  token: string,
  range: DateRange,
): Promise<ApiDownload> {
  const query = new URLSearchParams({
    dateFrom: range.dateFrom,
    dateTo: range.dateTo,
  });
  return apiDownload(`/reports/transactions/csv?${query.toString()}`, token);
}

// Protected endpoint. A PDF of one month, "month" is RRRR-MM.
export function downloadMonthlyPdf(
  token: string,
  month: string,
): Promise<ApiDownload> {
  const query = new URLSearchParams({ month });
  return apiDownload(`/reports/monthly/pdf?${query.toString()}`, token);
}
