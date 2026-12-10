import { fireEvent, render, screen } from "@testing-library/react";
import type { ComponentProps, MouseEvent } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { NotificationsBell } from "@/components/notifications/NotificationsBell";
import type { NotificationsState } from "@/hooks/useNotifications";
import { expectNoAxeViolations } from "@/test-utils/axe";
import {
  EXCEEDED_NOTIFICATION,
  PAYMENT_NOTIFICATION,
  TEST_TODAY,
} from "@/test-utils/notifications";
import type { NotificationResponse } from "@/types/api";

const useNotificationsMock = vi.hoisted(() => vi.fn());
const refreshMock = vi.hoisted(() => vi.fn());

vi.mock("@/hooks/useNotifications", () => ({
  useNotifications: useNotificationsMock,
}));
vi.mock("next/navigation", () => ({ usePathname: () => "/dashboard" }));
vi.mock("next/link", async () => {
  const { createElement } = await import("react");
  return {
    default: ({ href, children, onClick, ...rest }: ComponentProps<"a">) =>
      createElement(
        "a",
        {
          href,
          ...rest,
          onClick: (event: MouseEvent<HTMLAnchorElement>) => {
            event.preventDefault();
            onClick?.(event);
          },
        },
        children,
      ),
  };
});

function renderBell(state: NotificationsState) {
  useNotificationsMock.mockReturnValue({ state, refresh: refreshMock });
  return render(<NotificationsBell />);
}

function ready(
  notifications: readonly NotificationResponse[],
): NotificationsState {
  return { status: "ready", notifications, today: TEST_TODAY };
}

function bell() {
  return screen.getByRole("button", { name: "Powiadomienia" });
}

describe("NotificationsBell", () => {
  it("has no axe violations with the list open", async () => {
    renderBell(ready([EXCEEDED_NOTIFICATION, PAYMENT_NOTIFICATION]));
    fireEvent.click(bell());

    await expectNoAxeViolations();
  });

  beforeEach(() => {
    vi.resetAllMocks();
  });

  it("lists notifications with message, date and target page", () => {
    renderBell(ready([EXCEEDED_NOTIFICATION, PAYMENT_NOTIFICATION]));
    fireEvent.click(bell());

    const [limit, payment] = screen.getAllByRole("link");

    expect(limit?.getAttribute("href")).toBe("/budgets");
    expect(limit?.textContent).toContain("przekroczony o 84,20\u00A0zł");
    expect(limit?.textContent).toContain("dziś");
    expect(payment?.getAttribute("href")).toBe("/recurring-payments");
    expect(payment?.textContent).toContain("11 gru");
  });

  it("exposes the count as a badge and as the button description", () => {
    renderBell(ready([EXCEEDED_NOTIFICATION, PAYMENT_NOTIFICATION]));

    const descriptionId = bell().getAttribute("aria-describedby") ?? "";

    expect(bell().textContent).toBe("2");
    expect(document.getElementById(descriptionId)?.textContent).toBe(
      "2 powiadomienia",
    );
  });

  it("shortens a count above nine on the badge", () => {
    const many = Array.from({ length: 10 }, (_, index) => ({
      ...PAYMENT_NOTIFICATION,
      relatedId: index,
    }));

    renderBell(ready(many));

    expect(bell().textContent).toBe("9+");
  });

  it("shows the empty state without a badge", () => {
    renderBell(ready([]));
    fireEvent.click(bell());

    expect(screen.getByText("Brak nowych powiadomień")).toBeTruthy();
    expect(bell().textContent).toBe("");
    expect(bell().hasAttribute("aria-describedby")).toBe(false);
  });

  it("refreshes only when the panel opens", () => {
    renderBell(ready([]));

    fireEvent.click(bell());
    fireEvent.click(bell());

    expect(refreshMock).toHaveBeenCalledTimes(1);
  });

  it("closes on Escape and returns focus to the bell", () => {
    renderBell(ready([PAYMENT_NOTIFICATION]));
    fireEvent.click(bell());
    screen.getByRole("link").focus();

    fireEvent.keyDown(document, { key: "Escape" });

    expect(bell().getAttribute("aria-expanded")).toBe("false");
    expect(document.activeElement).toBe(bell());
  });

  it("closes after a notification is chosen", () => {
    renderBell(ready([PAYMENT_NOTIFICATION]));
    fireEvent.click(bell());

    fireEvent.click(screen.getByRole("link"));

    expect(bell().getAttribute("aria-expanded")).toBe("false");
  });

  it("announces a failed request", () => {
    renderBell({ status: "error" });
    fireEvent.click(bell());

    expect(screen.getByRole("alert").textContent).toContain(
      "Nie udało się pobrać powiadomień",
    );
  });
});
