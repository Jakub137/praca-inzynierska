import { describe, expect, it } from "vitest";
import {
  buildLimitWarning,
  calculateExceededGrosze,
} from "@/lib/budgets/limitWarning";
import {
  EXCEEDED_USAGE,
  NORMAL_USAGE,
  WARNING_USAGE,
} from "@/test-utils/budgets";

describe("calculateExceededGrosze", () => {
  it.each([
    [584.2, 500, 8420],
    [0.3, 0.2, 10],
    [500, 500, 0],
    [1000000.01, 1000000, 1],
  ])("of %s spent with a limit of %s is %i", (spent, limit, expected) => {
    expect(calculateExceededGrosze(spent, limit)).toBe(expected);
  });
});

describe("buildLimitWarning", () => {
  it("returns nothing for a NORMAL limit", () => {
    expect(buildLimitWarning(NORMAL_USAGE)).toBeNull();
  });

  it.each([
    [
      "the truncated percentage of a WARNING limit",
      WARNING_USAGE,
      "Wykorzystano 99% limitu w kategorii Rozrywka",
    ],
    [
      "the amount above an EXCEEDED limit",
      { ...EXCEEDED_USAGE, spentAmount: 584.2 },
      "Przekroczono limit w kategorii Paliwo o 84,20 zł",
    ],
    [
      "100% for a limit used exactly in full",
      { ...EXCEEDED_USAGE, spentAmount: 500, percentage: 100 },
      "Wykorzystano 100% limitu w kategorii Paliwo",
    ],
    [
      "the thousands separator of a large amount",
      { ...EXCEEDED_USAGE, limitAmount: 1500, spentAmount: 2734.5 },
      "Przekroczono limit w kategorii Paliwo o 1\u00A0234,50 zł",
    ],
  ])("shows %s", (_case, usage, message) => {
    expect(buildLimitWarning(usage)).toEqual({
      status: usage.status,
      message,
    });
  });
});
