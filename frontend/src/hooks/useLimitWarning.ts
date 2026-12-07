import { useState } from "react";
import {
  ERROR_STATE,
  type SettledState,
  useAuthenticatedLoad,
} from "@/hooks/useAuthenticatedLoad";
import { getBudgetUsage } from "@/lib/api/budgets";
import { readSessionToken } from "@/lib/auth/session";
import {
  buildLimitWarning,
  type LimitWarning,
} from "@/lib/budgets/limitWarning";
import { monthToBudgetPeriod } from "@/lib/budgets/period";
import type { CreateTransactionRequest } from "@/types/api";

type SavedExpense = {
  readonly categoryId: number;
  // "RRRR-MM" of the transaction date, not the current month.
  readonly month: string;
};

type LimitCheck = {
  // Grows with every saved expense, so two identical expenses are checked twice.
  readonly sequence: number;
  readonly expense: SavedExpense | null;
};

type WarningReady = {
  readonly status: "ready";
  readonly warning: LimitWarning | null;
};

const NOTHING_TO_CHECK: LimitCheck = { sequence: 0, expense: null };

const MONTH_LENGTH = "RRRR-MM".length;

async function loadLimitWarning(
  expense: SavedExpense | null,
): Promise<SettledState<WarningReady>> {
  if (expense === null) {
    return { status: "ready", warning: null };
  }
  const token = readSessionToken();
  if (token === undefined) {
    return ERROR_STATE;
  }
  try {
    const usage = await getBudgetUsage(
      token,
      monthToBudgetPeriod(expense.month),
    );
    const category = usage.find(
      (position) => position.categoryId === expense.categoryId,
    );
    return {
      status: "ready",
      warning: category === undefined ? null : buildLimitWarning(category),
    };
  } catch {
    return ERROR_STATE;
  }
}

// The warning is only informational: a failed check shows nothing, the transaction is already saved.
export function useLimitWarning() {
  const [check, setCheck] = useState<LimitCheck>(NOTHING_TO_CHECK);
  const { state } = useAuthenticatedLoad(
    () => loadLimitWarning(check.expense),
    JSON.stringify(check),
  );

  // An income leaves the current warning as it is.
  function checkLimit({ type, categoryId, date }: CreateTransactionRequest) {
    if (type !== "EXPENSE") {
      return;
    }
    const expense = { categoryId, month: date.slice(0, MONTH_LENGTH) };
    setCheck(({ sequence }) => ({ sequence: sequence + 1, expense }));
  }

  function clearWarning() {
    setCheck(({ sequence }) => ({ sequence, expense: null }));
  }

  const warning = state.status === "ready" ? state.warning : null;
  return { warning, checkLimit, clearWarning };
}
