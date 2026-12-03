import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { apiDownload, DOWNLOAD_TIMEOUT_MS } from "@/lib/api/client";
import {
  ApiError,
  getUserMessage,
  NetworkError,
  RequestTimeoutError,
} from "@/lib/api/errors";
import { UNAUTHORIZED_EVENT } from "@/lib/auth/constants";

const BASE_URL = "http://localhost:8080/api/v1";
const fetchMock = vi.fn<typeof fetch>();
const listener = vi.fn();

function fileResponse(): Response {
  return new Response("a;b", {
    status: 200,
    headers: {
      "Content-Type": "text/csv",
      "Content-Disposition": 'attachment; filename="saldo.csv"',
    },
  });
}

function problemResponse(status: number, detail: string): Response {
  return new Response(JSON.stringify({ status, detail }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

describe("apiDownload", () => {
  beforeEach(() => {
    vi.stubEnv("NEXT_PUBLIC_API_URL", BASE_URL);
    vi.stubGlobal("fetch", fetchMock);
    window.addEventListener(UNAUTHORIZED_EVENT, listener);
  });

  afterEach(() => {
    window.removeEventListener(UNAUTHORIZED_EVENT, listener);
    listener.mockReset();
    fetchMock.mockReset();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("returns the file and the Content-Disposition header", async () => {
    fetchMock.mockResolvedValue(fileResponse());

    const result = await apiDownload("/reports/x", "abc");

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/reports/x`);
    expect(init?.method).toBe("GET");
    expect(init?.headers).toEqual({
      Accept: "*/*",
      Authorization: "Bearer abc",
    });
    expect(await result.blob.text()).toBe("a;b");
    expect(result.contentDisposition).toBe('attachment; filename="saldo.csv"');
  });

  it("returns null when the response has no Content-Disposition", async () => {
    fetchMock.mockResolvedValue(new Response("a;b", { status: 200 }));

    const result = await apiDownload("/reports/x", "abc");

    expect(result.contentDisposition).toBeNull();
  });

  it("uses the longer download time limit", async () => {
    const timeoutSpy = vi.spyOn(AbortSignal, "timeout");
    fetchMock.mockResolvedValue(fileResponse());

    await apiDownload("/reports/x", "abc");

    expect(timeoutSpy).toHaveBeenCalledWith(DOWNLOAD_TIMEOUT_MS);
    timeoutSpy.mockRestore();
  });

  it("throws ApiError with the server message for a 400", async () => {
    fetchMock.mockResolvedValue(problemResponse(400, "Nieprawidłowy miesiąc."));

    const error = await apiDownload("/reports/x", "abc").catch(
      (caught: unknown) => caught,
    );

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 400 });
    expect(getUserMessage(error)).toBe("Nieprawidłowy miesiąc.");
    expect(listener).not.toHaveBeenCalled();
  });

  it("announces a 401 and still throws ApiError", async () => {
    fetchMock.mockResolvedValue(problemResponse(401, "Sesja wygasła."));

    await expect(apiDownload("/reports/x", "abc")).rejects.toBeInstanceOf(
      ApiError,
    );

    expect(listener).toHaveBeenCalledTimes(1);
  });

  it("throws RequestTimeoutError when the request times out", async () => {
    fetchMock.mockRejectedValue(new DOMException("timed out", "TimeoutError"));

    await expect(apiDownload("/reports/x", "abc")).rejects.toBeInstanceOf(
      RequestTimeoutError,
    );
  });

  it("throws NetworkError when the server cannot be reached", async () => {
    fetchMock.mockRejectedValue(new TypeError("Failed to fetch"));

    await expect(apiDownload("/reports/x", "abc")).rejects.toBeInstanceOf(
      NetworkError,
    );
  });

  it("throws RequestTimeoutError when reading the body times out", async () => {
    const response = fileResponse();
    vi.spyOn(response, "blob").mockRejectedValue(
      new DOMException("timed out", "TimeoutError"),
    );
    fetchMock.mockResolvedValue(response);

    await expect(apiDownload("/reports/x", "abc")).rejects.toBeInstanceOf(
      RequestTimeoutError,
    );
  });
});
