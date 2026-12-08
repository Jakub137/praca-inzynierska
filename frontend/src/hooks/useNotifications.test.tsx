import { act, renderHook, waitFor } from "@testing-library/react";
import type { ReactNode } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useNotifications } from "@/hooks/useNotifications";
import { AuthContext, type AuthStatus } from "@/lib/auth/authContext";
import { makeAuthValue } from "@/test-utils/authContextValue";
import {
  EXCEEDED_NOTIFICATION,
  PAYMENT_NOTIFICATION,
} from "@/test-utils/notifications";
import type { NotificationResponse } from "@/types/api";

const getNotificationsMock = vi.hoisted(() =>
  vi.fn<(token: string) => Promise<readonly NotificationResponse[]>>(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);

vi.mock("@/lib/api/notifications", () => ({
  getNotifications: getNotificationsMock,
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));

function renderNotificationsHook(status: AuthStatus = "authenticated") {
  function wrapper({ children }: { children: ReactNode }) {
    return (
      <AuthContext.Provider value={makeAuthValue({ status })}>
        {children}
      </AuthContext.Provider>
    );
  }
  return renderHook(({ path }) => useNotifications(path), {
    wrapper,
    initialProps: { path: "/dashboard" },
  });
}

describe("useNotifications", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    readSessionTokenMock.mockReturnValue("abc");
    getNotificationsMock.mockResolvedValue([EXCEEDED_NOTIFICATION]);
  });

  it("goes from loading to ready using the session token", async () => {
    const { result } = renderNotificationsHook();

    expect(result.current.state).toEqual({ status: "loading" });
    await waitFor(() => expect(result.current.state.status).toBe("ready"));
    expect(result.current.state).toMatchObject({
      notifications: [EXCEEDED_NOTIFICATION],
    });
    expect(getNotificationsMock).toHaveBeenCalledWith("abc");
  });

  it("fetches again when the path changes", async () => {
    const { result, rerender } = renderNotificationsHook();
    await waitFor(() => expect(result.current.state.status).toBe("ready"));

    rerender({ path: "/budgets" });

    await waitFor(() => expect(getNotificationsMock).toHaveBeenCalledTimes(2));
  });

  it("keeps the old list while refreshing, then shows the new one", async () => {
    const { result } = renderNotificationsHook();
    await waitFor(() => expect(result.current.state.status).toBe("ready"));
    getNotificationsMock.mockResolvedValue([PAYMENT_NOTIFICATION]);

    act(() => result.current.refresh());

    expect(result.current.state).toMatchObject({
      notifications: [EXCEEDED_NOTIFICATION],
    });
    await waitFor(() =>
      expect(result.current.state).toMatchObject({
        notifications: [PAYMENT_NOTIFICATION],
      }),
    );
  });

  it("reports an error when the request fails", async () => {
    getNotificationsMock.mockRejectedValue(new Error("503"));

    const { result } = renderNotificationsHook();

    await waitFor(() =>
      expect(result.current.state).toEqual({ status: "error" }),
    );
  });

  it("stays idle and does not fetch without authentication", () => {
    const { result } = renderNotificationsHook("unauthenticated");

    expect(result.current.state).toEqual({ status: "idle" });
    expect(getNotificationsMock).not.toHaveBeenCalled();
  });
});
