import { describe, expect, it } from "vitest";
import { IMPORT_TEMPLATE } from "@/lib/transactions/importTemplate";

describe("IMPORT_TEMPLATE", () => {
  it("starts with the byte order mark and the header", () => {
    expect(
      IMPORT_TEMPLATE.startsWith(
        "\uFEFFDate;Type;Category;Description;Original Amount;Currency\r\n",
      ),
    ).toBe(true);
  });

  it("has 6 columns in every line", () => {
    const lines = IMPORT_TEMPLATE.trimEnd().split("\r\n");

    expect(lines).toHaveLength(4);
    expect(lines.map((line) => line.split(";").length)).toEqual([6, 6, 6, 6]);
  });
});
