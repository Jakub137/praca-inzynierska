import { act, fireEvent, render, screen } from "@testing-library/react";
import {
  afterEach,
  beforeAll,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vitest";
import { ImportTransactionsDialog } from "@/components/transactions/ImportTransactionsDialog";
import { useImportTransactions } from "@/hooks/useImportTransactions";
import { FILE_TOO_LARGE_MESSAGE } from "@/lib/transactions/importFile";
import { IMPORT_TIMEOUT_MESSAGE } from "@/lib/transactions/importMessages";
import { IMPORT_TEMPLATE_FILE_NAME } from "@/lib/transactions/importTemplate";
import { expectNoAxeViolations } from "@/test-utils/axe";
import { installDialogStub } from "@/test-utils/dialog";
import type { ImportRowError } from "@/types/api";

const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());
const saveBlobMock = vi.hoisted(() =>
  vi.fn<(blob: Blob, fileName: string) => void>(),
);

vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: () => "token",
}));
vi.mock("@/lib/browser/saveBlob", () => ({
  saveBlob: saveBlobMock,
}));

const fetchMock = vi.fn<typeof fetch>();
const onImportedMock = vi.fn();
const onTimeoutMock = vi.fn();

// The dialog with the real hook and API client; only fetch is replaced.
function Harness() {
  const importFile = useImportTransactions({
    onImported: onImportedMock,
    onTimeout: onTimeoutMock,
  });
  return <ImportTransactionsDialog onClose={vi.fn()} onImport={importFile} />;
}

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function makeFile(size = 10): File {
  return new File([new Uint8Array(size)], "dane.csv", { type: "text/csv" });
}

function chooseFile(file: File) {
  fireEvent.change(screen.getByLabelText("Plik CSV"), {
    target: { files: [file] },
  });
}

async function submit() {
  await act(async () => {
    fireEvent.click(screen.getByRole("button", { name: "Importuj" }));
  });
}

async function importWithAnswer(body: unknown, status: number) {
  fetchMock.mockResolvedValue(jsonResponse(body, status));
  render(<Harness />);
  chooseFile(makeFile());
  await submit();
}

function badRequest(rowErrors: readonly ImportRowError[]) {
  return { status: 400, detail: "Plik CSV zawiera błędy.", rowErrors };
}

function errorItems(): (string | null)[] {
  const list = screen.getByRole("list", { name: "Błędy w pliku" });
  return Array.from(list.children, (item) => item.textContent);
}

describe("ImportTransactionsDialog", () => {
  it("has no axe violations", async () => {
    render(<Harness />);

    await expectNoAxeViolations();
  });

  beforeAll(installDialogStub);

  beforeEach(() => {
    vi.stubEnv("NEXT_PUBLIC_API_URL", "http://localhost:8080/api/v1");
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    fetchMock.mockReset();
    onImportedMock.mockReset();
    onTimeoutMock.mockReset();
    showToastMock.mockReset();
    saveBlobMock.mockReset();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("has a labelled CSV input described by the column format", () => {
    render(<Harness />);

    const input = screen.getByLabelText("Plik CSV");
    expect(input.getAttribute("accept")).toBe(".csv,text/csv");
    const helpId = input.getAttribute("aria-describedby") ?? "";
    expect(document.getElementById(helpId)?.textContent).toContain(
      "Date;Type;Category;Description;Original Amount;Currency",
    );
  });

  it("downloads the sample file", () => {
    render(<Harness />);

    fireEvent.click(
      screen.getByRole("button", { name: "Pobierz przykładowy plik CSV" }),
    );

    expect(saveBlobMock).toHaveBeenCalledWith(
      expect.any(Blob),
      IMPORT_TEMPLATE_FILE_NAME,
    );
  });

  it("asks for a file and sends nothing without one", async () => {
    render(<Harness />);

    await submit();

    expect(screen.getByText("Wybierz plik CSV.")).toBeTruthy();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("rejects a file of 1 048 577 bytes without sending it", async () => {
    render(<Harness />);
    chooseFile(makeFile(1_048_577));

    await submit();

    expect(screen.getByText(FILE_TOO_LARGE_MESSAGE)).toBeTruthy();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("sends a file of exactly 1 048 576 bytes", async () => {
    fetchMock.mockResolvedValue(jsonResponse({ importedCount: 1 }, 201));
    render(<Harness />);
    chooseFile(makeFile(1_048_576));

    await submit();

    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it("reports a successful import with a toast", async () => {
    await importWithAnswer({ importedCount: 2 }, 201);

    expect(onImportedMock).toHaveBeenCalledTimes(1);
    expect(showToastMock).toHaveBeenCalledWith("Zaimportowano 2 transakcje");
    expect(screen.queryByRole("alert")).toBeNull();
  });

  it("disables the submit button and marks it busy while importing", async () => {
    fetchMock.mockReturnValue(new Promise(() => {}));
    render(<Harness />);
    chooseFile(makeFile());

    await submit();

    const button = screen.getByRole("button", { name: "Importowanie…" });
    expect((button as HTMLButtonElement).disabled).toBe(true);
    expect(button.getAttribute("aria-busy")).toBe("true");
  });

  it("shows a header error without a row number", async () => {
    await importWithAnswer(
      badRequest([{ row: 1, field: "file", message: "Plik jest pusty." }]),
      400,
    );

    expect(screen.getByRole("alert").textContent).toBe(
      "Plik CSV zawiera błędy.",
    );
    expect(errorItems()).toEqual(["Plik jest pusty."]);
  });

  it("shows the row number of a wrong column count", async () => {
    await importWithAnswer(
      badRequest([{ row: 3, field: "file", message: "Zła liczba kolumn." }]),
      400,
    );

    expect(errorItems()).toEqual(["Wiersz 3: Zła liczba kolumn."]);
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("lists 20 of 25 errors and counts the rest", async () => {
    const errors = Array.from({ length: 25 }, (_, index) => ({
      row: index + 2,
      field: "date",
      message: "Zła data.",
    }));

    await importWithAnswer(badRequest(errors), 400);

    expect(errorItems()).toHaveLength(20);
    expect(screen.getByText("i jeszcze 5 błędów")).toBeTruthy();
  });

  it.each([
    [413, "Plik jest za duży (maks. 1 MB)"],
    [503, "Nie udało się pobrać kursu waluty."],
    [400, "Brak pola file."],
  ])("shows the detail of a %i answer", async (status, detail) => {
    await importWithAnswer({ status, detail }, status);

    expect(screen.getByRole("alert").textContent).toBe(detail);
    expect(screen.queryByRole("list", { name: "Błędy w pliku" })).toBeNull();
    expect(onImportedMock).not.toHaveBeenCalled();
  });

  it("warns that a timed out import may have finished", async () => {
    fetchMock.mockRejectedValue(new DOMException("timed out", "TimeoutError"));
    render(<Harness />);
    chooseFile(makeFile());

    await submit();

    expect(screen.getByRole("alert").textContent).toBe(IMPORT_TIMEOUT_MESSAGE);
    expect(onTimeoutMock).toHaveBeenCalledTimes(1);
    expect(showToastMock).not.toHaveBeenCalled();
  });
});
