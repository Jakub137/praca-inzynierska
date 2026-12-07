import { formatPercent, formatPln } from "@/lib/format/money";
import type { BudgetStatus, BudgetUsageResponse } from "@/types/api";

export type LimitWarning = {
  readonly status: Exclude<BudgetStatus, "NORMAL">;
  readonly message: string;
};

// "921.00" -> 92100: the digits are moved as text, so no floating point arithmetic is involved.
function toGrosze(amount: number): number {
  return Number(amount.toFixed(2).replace(".", ""));
}

// The reverse of toGrosze for a positive value, only to hand it over to formatPln: 5 -> 0.05.
function toZlote(grosze: number): number {
  const digits = String(grosze).padStart(3, "0");
  return Number(`${digits.slice(0, -2)}.${digits.slice(-2)}`);
}

export function calculateExceededGrosze(
  spentAmount: number,
  limitAmount: number,
): number {
  return toGrosze(spentAmount) - toGrosze(limitAmount);
}

// The status comes from the backend. A limit used exactly in full is EXCEEDED with nothing above it,
// so it reads as "100%" instead of "exceeded by 0,00 zł".
export function buildLimitWarning({
  categoryName,
  limitAmount,
  spentAmount,
  percentage,
  status,
}: BudgetUsageResponse): LimitWarning | null {
  if (status === "NORMAL") {
    return null;
  }
  const exceededGrosze = calculateExceededGrosze(spentAmount, limitAmount);
  if (status === "EXCEEDED" && exceededGrosze > 0) {
    const exceeded = formatPln(toZlote(exceededGrosze));
    return {
      status,
      message: `Przekroczono limit w kategorii ${categoryName} o ${exceeded}`,
    };
  }
  const percent = formatPercent(percentage);
  return {
    status,
    message: `Wykorzystano ${percent} limitu w kategorii ${categoryName}`,
  };
}
