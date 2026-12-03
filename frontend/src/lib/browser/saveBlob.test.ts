import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { saveBlob } from "@/lib/browser/saveBlob";

const createObjectURLMock = vi.fn<(blob: Blob) => string>(() => "blob:report");
const revokeObjectURLMock = vi.fn<(url: string) => void>();

describe("saveBlob", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    // jsdom has no object URLs.
    URL.createObjectURL = createObjectURLMock;
    URL.revokeObjectURL = revokeObjectURLMock;
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.useRealTimers();
    createObjectURLMock.mockClear();
    revokeObjectURLMock.mockClear();
  });

  it("clicks a link that downloads the blob under the given name and removes it", () => {
    const blob = new Blob(["x"]);
    let clicked: { href: string; download: string } | undefined;
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(() => {
      const link = document.querySelector("a");
      clicked =
        link === null
          ? undefined
          : { href: link.href, download: link.download };
    });

    saveBlob(blob, "raport_listopad_2026.pdf");

    expect(createObjectURLMock).toHaveBeenCalledWith(blob);
    expect(clicked).toEqual({
      href: "blob:report",
      download: "raport_listopad_2026.pdf",
    });
    expect(document.querySelector("a")).toBeNull();
  });

  it("revokes the object URL after the click, not before", () => {
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(
      () => undefined,
    );

    saveBlob(new Blob(["x"]), "a.csv");

    expect(revokeObjectURLMock).not.toHaveBeenCalled();
    vi.runAllTimers();
    expect(revokeObjectURLMock).toHaveBeenCalledWith("blob:report");
  });
});
