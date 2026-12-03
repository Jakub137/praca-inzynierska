import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { ApiDownload } from "@/lib/api/client";
import { loadMonthlyPdf, loadTransactionsCsv } from "@/lib/reports/loaders";

const downloadTransactionsCsvMock = vi.hoisted(() =>
  vi.fn<
    (
      token: string,
      range: { dateFrom: string; dateTo: string },
    ) => Promise<ApiDownload>
  >(),
);
const downloadMonthlyPdfMock = vi.hoisted(() =>
  vi.fn<(token: string, month: string) => Promise<ApiDownload>>(),
);

vi.mock("@/lib/api/reports", () => ({
  downloadTransactionsCsv: downloadTransactionsCsvMock,
  downloadMonthlyPdf: downloadMonthlyPdfMock,
}));

const BLOB = new Blob(["data"]);

describe("report loaders", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-11-17T10:00:00Z"));
    downloadTransactionsCsvMock.mockReset();
    downloadMonthlyPdfMock.mockReset();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it("asks for the whole months of the chosen period, the current one included", async () => {
    downloadTransactionsCsvMock.mockResolvedValue({
      blob: BLOB,
      contentDisposition: null,
    });

    await loadTransactionsCsv("abc", 3);

    expect(downloadTransactionsCsvMock).toHaveBeenCalledWith("abc", {
      dateFrom: "2026-09-01",
      dateTo: "2026-11-30",
    });
  });

  it("names the CSV after the backend header", async () => {
    downloadTransactionsCsvMock.mockResolvedValue({
      blob: BLOB,
      contentDisposition:
        'attachment; filename="saldo_transakcje_2026-09-01_2026-11-30.csv"',
    });

    const file = await loadTransactionsCsv("abc", 3);

    expect(file).toEqual({
      blob: BLOB,
      fileName: "saldo_transakcje_2026-09-01_2026-11-30.csv",
    });
  });

  it("falls back to its own CSV name when the header is missing", async () => {
    downloadTransactionsCsvMock.mockResolvedValue({
      blob: BLOB,
      contentDisposition: null,
    });

    const file = await loadTransactionsCsv("abc", 3);

    expect(file.fileName).toBe("transakcje_2026-09-01_2026-11-30.csv");
  });

  it("names the PDF after the Polish month, not after the backend header", async () => {
    downloadMonthlyPdfMock.mockResolvedValue({
      blob: BLOB,
      contentDisposition: 'attachment; filename="raport_2026-10.pdf"',
    });

    const file = await loadMonthlyPdf("abc", "2026-10");

    expect(downloadMonthlyPdfMock).toHaveBeenCalledWith("abc", "2026-10");
    expect(file).toEqual({
      blob: BLOB,
      fileName: "raport_pazdziernik_2026.pdf",
    });
  });
});
