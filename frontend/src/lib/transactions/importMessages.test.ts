import { describe, expect, it } from "vitest";
import {
  formatImportedMessage,
  formatRemainingErrors,
  formatRowError,
} from "@/lib/transactions/importMessages";

describe("formatImportedMessage", () => {
  it.each([
    [1, "Zaimportowano 1 transakcję"],
    [2, "Zaimportowano 2 transakcje"],
    [5, "Zaimportowano 5 transakcji"],
    [12, "Zaimportowano 12 transakcji"],
    [22, "Zaimportowano 22 transakcje"],
  ])("uses the right form for %i", (count, expected) => {
    expect(formatImportedMessage(count)).toBe(expected);
  });
});

describe("formatRemainingErrors", () => {
  it.each([
    [1, "i jeszcze 1 błąd"],
    [2, "i jeszcze 2 błędy"],
    [5, "i jeszcze 5 błędów"],
  ])("uses the right form for %i", (count, expected) => {
    expect(formatRemainingErrors(count)).toBe(expected);
  });
});

describe("formatRowError", () => {
  it("hides the row number for an error of the whole file", () => {
    expect(
      formatRowError({ row: 1, field: "file", message: "Plik jest pusty." }),
    ).toBe("Plik jest pusty.");
  });

  it("keeps the row number of a wrong column count", () => {
    expect(
      formatRowError({ row: 4, field: "file", message: "Zła liczba kolumn." }),
    ).toBe("Wiersz 4: Zła liczba kolumn.");
  });
});
