import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { downloadMonthlyPdf, downloadTransactionsCsv } from "@/lib/api/reports";

const BASE_URL = "http://localhost:8080/api/v1";
const fetchMock = vi.fn<typeof fetch>();

function fileResponse(): Response {
  return new Response("data", {
    status: 200,
    headers: { "Content-Disposition": 'attachment; filename="file.bin"' },
  });
}

describe("reports API", () => {
  beforeEach(() => {
    vi.stubEnv("NEXT_PUBLIC_API_URL", BASE_URL);
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("downloads the CSV of the given range with the Bearer token", async () => {
    fetchMock.mockResolvedValue(fileResponse());

    const result = await downloadTransactionsCsv("abc", {
      dateFrom: "2026-09-01",
      dateTo: "2026-11-30",
    });

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(
      `${BASE_URL}/reports/transactions/csv?dateFrom=2026-09-01&dateTo=2026-11-30`,
    );
    expect(init?.headers).toEqual({
      Accept: "*/*",
      Authorization: "Bearer abc",
    });
    expect(result.contentDisposition).toBe('attachment; filename="file.bin"');
  });

  it("downloads the PDF of the given month with the Bearer token", async () => {
    fetchMock.mockResolvedValue(fileResponse());

    await downloadMonthlyPdf("abc", "2026-10");

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/reports/monthly/pdf?month=2026-10`);
    expect(init?.headers).toEqual({
      Accept: "*/*",
      Authorization: "Bearer abc",
    });
  });
});
