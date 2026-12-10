import { describe, expect, it } from "vitest";
import {
  contrastRatio,
  mixHex,
  relativeLuminance,
} from "@/lib/theme/colorContrast";

describe("colorContrast", () => {
  it("gives black a luminance of 0 and white a luminance of 1", () => {
    expect(relativeLuminance("#000000")).toBe(0);
    expect(relativeLuminance("#ffffff")).toBeCloseTo(1, 10);
  });

  it("measures 21:1 between black and white", () => {
    expect(contrastRatio("#000000", "#ffffff")).toBeCloseTo(21, 10);
  });

  it("measures the WCAG reference value of #767676 on white", () => {
    expect(contrastRatio("#767676", "#ffffff")).toBeCloseTo(4.54, 2);
  });

  it("gives the same ratio whichever colour comes first", () => {
    expect(contrastRatio("#087f75", "#ffffff")).toBe(
      contrastRatio("#ffffff", "#087f75"),
    );
  });

  it("mixes a colour over a background by its opacity", () => {
    expect(mixHex("#000000", 0.5, "#ffffff")).toBe("#808080");
    expect(mixHex("#087f75", 1, "#ffffff")).toBe("#087f75");
    expect(mixHex("#087f75", 0, "#ffffff")).toBe("#ffffff");
  });

  it("rejects a value that is not #rrggbb", () => {
    expect(() => relativeLuminance("red")).toThrow("Not a #rrggbb colour");
  });
});
