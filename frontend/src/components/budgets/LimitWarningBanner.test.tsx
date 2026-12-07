import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { LimitWarningBanner } from "@/components/budgets/LimitWarningBanner";
import { buildLimitWarning } from "@/lib/budgets/limitWarning";
import {
  EXCEEDED_USAGE,
  NORMAL_USAGE,
  WARNING_USAGE,
} from "@/test-utils/budgets";
import type { BudgetUsageResponse } from "@/types/api";

const onDismissMock = vi.fn();

function renderBanner(usage: BudgetUsageResponse) {
  const { container } = render(
    <LimitWarningBanner
      warning={buildLimitWarning(usage)}
      onDismiss={onDismissMock}
    />,
  );
  return container.querySelector('[aria-live="polite"]');
}

function queryBanner() {
  return screen.queryByRole("group", { name: "Ostrzeżenie o limicie" });
}

describe("LimitWarningBanner", () => {
  it("shows nothing but keeps an empty live region for a NORMAL limit", () => {
    const liveRegion = renderBanner(NORMAL_USAGE);

    expect(liveRegion?.textContent).toBe("");
    expect(queryBanner()).toBeNull();
  });

  it.each([
    [
      WARNING_USAGE,
      "border-warning",
      "Wykorzystano 99% limitu w kategorii Rozrywka",
    ],
    [
      EXCEEDED_USAGE,
      "border-danger",
      "Przekroczono limit w kategorii Paliwo o 421,00 zł",
    ],
  ])(
    "announces the warning in words and with an icon (%#)",
    (usage, borderClass, message) => {
      const liveRegion = renderBanner(usage);

      expect(liveRegion?.textContent).toBe(message);
      expect(queryBanner()?.textContent).toBe(message);
      expect(queryBanner()?.className).toContain(borderClass);
      expect(queryBanner()?.querySelector("svg")).not.toBeNull();
    },
  );

  it("calls onDismiss from the close button", () => {
    onDismissMock.mockReset();
    renderBanner(WARNING_USAGE);

    fireEvent.click(
      screen.getByRole("button", { name: "Zamknij ostrzeżenie" }),
    );

    expect(onDismissMock).toHaveBeenCalledTimes(1);
  });
});
