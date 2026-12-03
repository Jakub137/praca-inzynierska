import { describe, expect, it } from "vitest";
import {
  buildCsvFallbackFileName,
  buildPdfFileName,
  parseContentDispositionFileName,
} from "@/lib/reports/fileName";

describe("parseContentDispositionFileName", () => {
  it("reads a quoted file name", () => {
    expect(
      parseContentDispositionFileName(
        'attachment; filename="saldo_transakcje_2026-09-01_2026-11-30.csv"',
      ),
    ).toBe("saldo_transakcje_2026-09-01_2026-11-30.csv");
  });

  it("reads an unquoted file name", () => {
    expect(
      parseContentDispositionFileName("attachment; filename=raport.pdf"),
    ).toBe("raport.pdf");
  });

  it.each([null, "attachment", "attachment; filename*=UTF-8''x.csv"])(
    "returns undefined for the header %s",
    (header) => {
      expect(parseContentDispositionFileName(header)).toBeUndefined();
    },
  );
});

describe("buildPdfFileName", () => {
  it.each([
    ["2026-10", "raport_pazdziernik_2026.pdf"],
    ["2026-01", "raport_styczen_2026.pdf"],
    ["2026-08", "raport_sierpien_2026.pdf"],
    ["2025-12", "raport_grudzien_2025.pdf"],
  ])("builds the name for %s", (month, expected) => {
    expect(buildPdfFileName(month)).toBe(expected);
  });
});

describe("buildCsvFallbackFileName", () => {
  it("builds the name from the range", () => {
    expect(
      buildCsvFallbackFileName({
        dateFrom: "2026-09-01",
        dateTo: "2026-11-30",
      }),
    ).toBe("transakcje_2026-09-01_2026-11-30.csv");
  });
});
