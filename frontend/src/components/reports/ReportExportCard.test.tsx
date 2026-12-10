import {
  act,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ReportExportCard } from "@/components/reports/ReportExportCard";
import type { AnalyticsMonths } from "@/lib/analytics/period";
import { ApiError } from "@/lib/api/errors";
import type { ReportFile } from "@/lib/reports/loaders";
import { buildMonthOptions } from "@/lib/transactions/months";
import { expectNoAxeViolations } from "@/test-utils/axe";

const loadTransactionsCsvMock = vi.hoisted(() =>
  vi.fn<(token: string, months: number) => Promise<ReportFile>>(),
);
const loadMonthlyPdfMock = vi.hoisted(() =>
  vi.fn<(token: string, month: string) => Promise<ReportFile>>(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const saveBlobMock = vi.hoisted(() =>
  vi.fn<(blob: Blob, fileName: string) => void>(),
);
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/reports/loaders", () => ({
  loadTransactionsCsv: loadTransactionsCsvMock,
  loadMonthlyPdf: loadMonthlyPdfMock,
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/lib/browser/saveBlob", () => ({ saveBlob: saveBlobMock }));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const MONTH_OPTIONS = buildMonthOptions(new Date(2026, 10, 15));
const CSV_FILE: ReportFile = {
  blob: new Blob(["a;b"]),
  fileName: "saldo_transakcje.csv",
};
const PDF_FILE: ReportFile = {
  blob: new Blob(["%PDF"]),
  fileName: "raport_wrzesien_2026.pdf",
};

function renderCard(months: AnalyticsMonths = 6) {
  return render(
    <ReportExportCard months={months} monthOptions={MONTH_OPTIONS} />,
  );
}

function csvButton(): HTMLButtonElement {
  return screen.getByRole("button", {
    name: "Eksportuj do CSV",
  }) as HTMLButtonElement;
}

function pdfButton(): HTMLButtonElement {
  return screen.getByRole("button", {
    name: "Pobierz raport PDF",
  }) as HTMLButtonElement;
}

function monthSelect(): HTMLSelectElement {
  return screen.getByLabelText("Miesiąc raportu") as HTMLSelectElement;
}

describe("ReportExportCard", () => {
  it("has no axe violations", async () => {
    renderCard();

    await expectNoAxeViolations();
  });

  beforeEach(() => {
    loadTransactionsCsvMock.mockReset();
    loadMonthlyPdfMock.mockReset();
    readSessionTokenMock.mockReset();
    saveBlobMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("renders a named region with both download buttons and the CSV period", () => {
    renderCard(12);

    expect(
      screen.getByRole("region", { name: "Eksport raportów" }),
    ).toBeTruthy();
    expect(csvButton()).toBeTruthy();
    expect(pdfButton()).toBeTruthy();
    expect(screen.getByText(/Ostatnie 12 miesięcy/)).toBeTruthy();
  });

  it("offers the twelve last months for the PDF with the current one selected", () => {
    renderCard();

    const select = monthSelect();
    expect(select.options).toHaveLength(12);
    expect(select.options[0].text).toBe("Listopad 2026");
    expect(select.value).toBe("2026-11");
    expect(select.className).toContain("border-input-border");
  });

  it("downloads the CSV of the chosen period, saves it and shows the toast", async () => {
    loadTransactionsCsvMock.mockResolvedValue(CSV_FILE);
    renderCard(12);

    fireEvent.click(csvButton());

    await waitFor(() => {
      expect(saveBlobMock).toHaveBeenCalledWith(
        CSV_FILE.blob,
        "saldo_transakcje.csv",
      );
    });
    expect(loadTransactionsCsvMock).toHaveBeenCalledWith("token", 12);
    expect(showToastMock).toHaveBeenCalledWith("Plik został pobrany");
  });

  it("downloads the PDF of the chosen month", async () => {
    loadMonthlyPdfMock.mockResolvedValue(PDF_FILE);
    renderCard();
    fireEvent.change(monthSelect(), { target: { value: "2026-09" } });

    fireEvent.click(pdfButton());

    await waitFor(() => {
      expect(saveBlobMock).toHaveBeenCalledWith(
        PDF_FILE.blob,
        "raport_wrzesien_2026.pdf",
      );
    });
    expect(loadMonthlyPdfMock).toHaveBeenCalledWith("token", "2026-09");
  });

  it("disables only the loading button and shows the spinner until the file arrives", async () => {
    let resolveCsv: (file: ReportFile) => void = () => undefined;
    loadTransactionsCsvMock.mockReturnValue(
      new Promise<ReportFile>((resolve) => {
        resolveCsv = resolve;
      }),
    );
    renderCard();

    fireEvent.click(csvButton());

    const busy = (await screen.findByRole("button", {
      name: "Pobieranie…",
    })) as HTMLButtonElement;
    expect(busy.disabled).toBe(true);
    expect(busy.getAttribute("aria-busy")).toBe("true");
    expect(busy.querySelector("svg.animate-spin")).not.toBeNull();
    expect(pdfButton().disabled).toBe(false);

    // A browser drops the focus from a disabled button; jsdom does not, so the test does it.
    busy.blur();
    await act(async () => {
      resolveCsv(CSV_FILE);
    });
    const csvAgain = await screen.findByRole("button", {
      name: "Eksportuj do CSV",
    });
    expect(document.activeElement).toBe(csvAgain);
  });

  it("shows the error in an alert and saves nothing when the download fails", async () => {
    loadMonthlyPdfMock.mockRejectedValue(
      new ApiError(400, { status: 400, detail: "Nieprawidłowy miesiąc." }),
    );
    renderCard();

    fireEvent.click(pdfButton());

    const alert = await screen.findByRole("alert");
    expect(alert.textContent).toBe("Nieprawidłowy miesiąc.");
    expect(saveBlobMock).not.toHaveBeenCalled();
    expect(pdfButton().disabled).toBe(false);
  });

  it("removes the error after a successful retry", async () => {
    loadMonthlyPdfMock
      .mockRejectedValueOnce(new ApiError(500))
      .mockResolvedValueOnce(PDF_FILE);
    renderCard();
    fireEvent.click(pdfButton());
    await screen.findByRole("alert");

    fireEvent.click(pdfButton());

    await waitFor(() => {
      expect(screen.queryByRole("alert")).toBeNull();
    });
    expect(saveBlobMock).toHaveBeenCalledTimes(1);
  });
});
