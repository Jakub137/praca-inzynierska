import type { DateRange } from "@/lib/analytics/distributionRange";
import { formatMonthName } from "@/lib/transactions/months";

const QUOTED_FILE_NAME = /filename="([^"]+)"/i;
const PLAIN_FILE_NAME = /filename=([^;\s]+)/i;
const COMBINING_MARKS = /\p{M}/gu;

// The backend sends an ASCII name ("attachment; filename=\"…\""); an extended
// "filename*=" form is not read and the caller falls back to its own name.
export function parseContentDispositionFileName(
  header: string | null,
): string | undefined {
  if (header === null) {
    return undefined;
  }
  const match = QUOTED_FILE_NAME.exec(header) ?? PLAIN_FILE_NAME.exec(header);
  return match?.[1];
}

// "2026-10" becomes "raport_pazdziernik_2026.pdf": the Polish month name without diacritics.
export function buildPdfFileName(month: string): string {
  const [name, year] = formatMonthName(month).split(" ");
  const slug = name.normalize("NFD").replace(COMBINING_MARKS, "");
  return `raport_${slug}_${year}.pdf`;
}

// Used only when the Content-Disposition header cannot be read.
export function buildCsvFallbackFileName(range: DateRange): string {
  return `transakcje_${range.dateFrom}_${range.dateTo}.csv`;
}
