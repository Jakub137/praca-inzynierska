import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { apiRequest, apiUpload, IMPORT_TIMEOUT_MS } from "@/lib/api/client";
import { ApiError, NetworkError, RequestTimeoutError } from "@/lib/api/errors";
import { UNAUTHORIZED_EVENT } from "@/lib/auth/constants";

const BASE_URL = "http://localhost:8080/api/v1";
const fetchMock = vi.fn<typeof fetch>();
const listener = vi.fn();

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function makeFormData(): FormData {
  const formData = new FormData();
  formData.append("file", new File(["a;b"], "dane.csv", { type: "text/csv" }));
  return formData;
}

function upload() {
  return apiUpload<{ importedCount: number }>(
    "/transactions/import",
    "abc",
    makeFormData(),
  );
}

describe("apiUpload", () => {
  beforeEach(() => {
    vi.stubEnv("NEXT_PUBLIC_API_URL", BASE_URL);
    vi.stubGlobal("fetch", fetchMock);
    window.addEventListener(UNAUTHORIZED_EVENT, listener);
  });

  afterEach(() => {
    window.removeEventListener(UNAUTHORIZED_EVENT, listener);
    listener.mockReset();
    fetchMock.mockReset();
    vi.restoreAllMocks();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("posts the FormData with the file and without a Content-Type", async () => {
    fetchMock.mockResolvedValue(jsonResponse({ importedCount: 3 }, 201));

    const result = await upload();

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/transactions/import`);
    expect(init?.method).toBe("POST");
    expect(init?.headers).toEqual({
      Accept: "application/json",
      Authorization: "Bearer abc",
    });
    expect(init?.body).toBeInstanceOf(FormData);
    const file = (init?.body as FormData).get("file") as File;
    expect(file.name).toBe("dane.csv");
    expect(result).toEqual({ importedCount: 3 });
  });

  it("uses the import time limit of 60 seconds", async () => {
    const timeoutSpy = vi.spyOn(AbortSignal, "timeout");
    fetchMock.mockResolvedValue(jsonResponse({ importedCount: 1 }, 201));

    await upload();

    expect(IMPORT_TIMEOUT_MS).toBe(60000);
    expect(timeoutSpy).toHaveBeenCalledWith(IMPORT_TIMEOUT_MS);
  });

  it("throws ApiError that keeps the row errors", async () => {
    const rowErrors = [{ row: 2, field: "date", message: "Zła data." }];
    fetchMock.mockResolvedValue(jsonResponse({ status: 400, rowErrors }, 400));

    const error = await upload().catch((caught: unknown) => caught);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).problem?.rowErrors).toEqual(rowErrors);
    expect(listener).not.toHaveBeenCalled();
  });

  it("announces a 401 and still throws ApiError", async () => {
    fetchMock.mockResolvedValue(jsonResponse({ status: 401 }, 401));

    await expect(upload()).rejects.toBeInstanceOf(ApiError);

    expect(listener).toHaveBeenCalledTimes(1);
  });

  it("throws NetworkError when the server cannot be reached", async () => {
    fetchMock.mockRejectedValue(new TypeError("Failed to fetch"));

    await expect(upload()).rejects.toBeInstanceOf(NetworkError);
  });

  it("throws RequestTimeoutError when reading the answer times out", async () => {
    const response = jsonResponse({ importedCount: 1 }, 201);
    vi.spyOn(response, "json").mockRejectedValue(
      new DOMException("timed out", "TimeoutError"),
    );
    fetchMock.mockResolvedValue(response);

    await expect(upload()).rejects.toBeInstanceOf(RequestTimeoutError);
  });

  it("leaves apiRequest sending an object as JSON", async () => {
    fetchMock.mockResolvedValue(jsonResponse({}, 200));

    await apiRequest("/x", { method: "POST", body: { a: 1 } });

    const [, init] = fetchMock.mock.calls[0];
    expect(init?.headers).toMatchObject({
      "Content-Type": "application/json",
    });
    expect(init?.body).toBe('{"a":1}');
  });
});
