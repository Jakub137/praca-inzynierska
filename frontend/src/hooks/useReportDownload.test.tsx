import { act, renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  MISSING_SESSION_MESSAGE,
  REPORT_DOWNLOADED_MESSAGE,
  useReportDownload,
} from "@/hooks/useReportDownload";
import { ApiError } from "@/lib/api/errors";
import type { ReportFile } from "@/lib/reports/loaders";

const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const saveBlobMock = vi.hoisted(() =>
  vi.fn<(blob: Blob, fileName: string) => void>(),
);
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/lib/browser/saveBlob", () => ({ saveBlob: saveBlobMock }));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const FILE: ReportFile = {
  blob: new Blob(["x"]),
  fileName: "raport_listopad_2026.pdf",
};

type Load = (token: string) => Promise<ReportFile>;

describe("useReportDownload", () => {
  beforeEach(() => {
    readSessionTokenMock.mockReset();
    saveBlobMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("starts idle", () => {
    const { result } = renderHook(() => useReportDownload());

    expect(result.current.state).toEqual({ status: "idle" });
  });

  it("loads with the session token, saves the file and shows the toast", async () => {
    const load = vi.fn<Load>().mockResolvedValue(FILE);
    const { result } = renderHook(() => useReportDownload());

    await act(async () => {
      await result.current.download(load);
    });

    expect(load).toHaveBeenCalledWith("token");
    expect(saveBlobMock).toHaveBeenCalledWith(
      FILE.blob,
      "raport_listopad_2026.pdf",
    );
    expect(showToastMock).toHaveBeenCalledWith(REPORT_DOWNLOADED_MESSAGE);
    expect(REPORT_DOWNLOADED_MESSAGE).toBe("Plik został pobrany");
    expect(result.current.state).toEqual({ status: "idle" });
  });

  it("is loading until the file arrives", async () => {
    let resolveLoad: (file: ReportFile) => void = () => undefined;
    const load = vi.fn<Load>(
      () =>
        new Promise<ReportFile>((resolve) => {
          resolveLoad = resolve;
        }),
    );
    const { result } = renderHook(() => useReportDownload());
    let pending: Promise<void> = Promise.resolve();

    act(() => {
      pending = result.current.download(load);
    });

    expect(result.current.state).toEqual({ status: "loading" });
    await act(async () => {
      resolveLoad(FILE);
      await pending;
    });
    expect(result.current.state).toEqual({ status: "idle" });
  });

  it("shows the server message and saves nothing when loading fails", async () => {
    const load = vi
      .fn<Load>()
      .mockRejectedValue(
        new ApiError(400, { status: 400, detail: "Nieprawidłowy miesiąc." }),
      );
    const { result } = renderHook(() => useReportDownload());

    await act(async () => {
      await result.current.download(load);
    });

    expect(result.current.state).toEqual({
      status: "error",
      message: "Nieprawidłowy miesiąc.",
    });
    expect(saveBlobMock).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("reports a missing session without loading", async () => {
    readSessionTokenMock.mockReturnValue(undefined);
    const load = vi.fn<Load>();
    const { result } = renderHook(() => useReportDownload());

    await act(async () => {
      await result.current.download(load);
    });

    expect(load).not.toHaveBeenCalled();
    expect(result.current.state).toEqual({
      status: "error",
      message: MISSING_SESSION_MESSAGE,
    });
  });

  it("clears the error on the next attempt", async () => {
    const load = vi
      .fn<Load>()
      .mockRejectedValueOnce(new ApiError(500))
      .mockResolvedValueOnce(FILE);
    const { result } = renderHook(() => useReportDownload());
    await act(async () => {
      await result.current.download(load);
    });
    expect(result.current.state.status).toBe("error");

    await act(async () => {
      await result.current.download(load);
    });

    expect(result.current.state).toEqual({ status: "idle" });
  });
});
