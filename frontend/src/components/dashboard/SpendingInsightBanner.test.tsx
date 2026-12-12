import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { SpendingInsightBanner } from "@/components/dashboard/SpendingInsightBanner";
import type { DashboardInsightState } from "@/hooks/useDashboardInsight";
import { TEST_INSIGHT_MESSAGE } from "@/test-utils/dashboardInsight";

const READY_WITH_INSIGHT: DashboardInsightState = {
  status: "ready",
  insight: {
    categoryId: 2,
    categoryName: "Rozrywka",
    message: TEST_INSIGHT_MESSAGE,
  },
};

describe("SpendingInsightBanner", () => {
  it("shows the title, the message and a link to the limit of the category", () => {
    render(<SpendingInsightBanner state={READY_WITH_INSIGHT} />);

    const banner = screen.getByRole("region", { name: "Analiza wydatków" });
    expect(banner.textContent).toContain("Analiza wydatków:");
    expect(banner.textContent).toContain(TEST_INSIGHT_MESSAGE);
    expect(banner.textContent).not.toContain("AI");
    const link = screen.getByRole("link", {
      name: "Dostosuj limit: Rozrywka",
    });
    expect(link.getAttribute("href")).toBe("/budgets?edit=2");
  });

  it("ends the link text with an arrow that screen readers skip", () => {
    render(<SpendingInsightBanner state={READY_WITH_INSIGHT} />);

    const link = screen.getByRole("link", {
      name: "Dostosuj limit: Rozrywka",
    });
    expect(link.textContent).toBe("Dostosuj limit →");
    expect(link.querySelector("span")?.getAttribute("aria-hidden")).toBe(
      "true",
    );
  });

  it("uses the brand colours, not the purple AI tokens", () => {
    render(<SpendingInsightBanner state={READY_WITH_INSIGHT} />);

    const banner = screen.getByRole("region", { name: "Analiza wydatków" });
    expect(banner.className).toContain("bg-card");
    expect(banner.className).toContain("border-brand/30");
    expect(banner.innerHTML).not.toContain("-ai");
    expect(
      screen.getByRole("link", { name: "Dostosuj limit: Rozrywka" }).className,
    ).toContain("text-brand-text");
  });

  it.each<[string, DashboardInsightState]>([
    ["idle", { status: "idle" }],
    ["loading", { status: "loading" }],
    ["error", { status: "error" }],
    ["ready without an insight", { status: "ready", insight: null }],
  ])("renders nothing when the state is %s", (_name, state) => {
    const { container } = render(<SpendingInsightBanner state={state} />);

    expect(container.innerHTML).toBe("");
  });
});
