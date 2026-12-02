import { renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { useChangePassword } from "@/hooks/useChangePassword";
import { ApiError } from "@/lib/api/errors";
import { PASSWORD_CHANGED_MESSAGE } from "@/lib/password/passwordForm";
import type { ChangePasswordRequest } from "@/types/api";

const changePasswordMock = vi.hoisted(() =>
  vi.fn<(token: string, request: ChangePasswordRequest) => Promise<void>>(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/api/users", () => ({ changePassword: changePasswordMock }));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const REQUEST: ChangePasswordRequest = {
  currentPassword: "Stare1!haslo",
  newPassword: "Nowe2@haslo",
};

function renderChange() {
  const { result } = renderHook(() => useChangePassword());
  return result.current;
}

describe("useChangePassword", () => {
  beforeEach(() => {
    changePasswordMock.mockReset();
    readSessionTokenMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("puts with the session token, then shows the toast", async () => {
    changePasswordMock.mockResolvedValue(undefined);
    const change = renderChange();

    await change(REQUEST);

    expect(changePasswordMock).toHaveBeenCalledWith("token", REQUEST);
    expect(showToastMock).toHaveBeenCalledWith("Hasło zostało zmienione");
    expect(PASSWORD_CHANGED_MESSAGE).toBe("Hasło zostało zmienione");
    const [putOrder = 0] = changePasswordMock.mock.invocationCallOrder;
    const [toastOrder = 0] = showToastMock.mock.invocationCallOrder;
    expect(putOrder).toBeGreaterThan(0);
    expect(putOrder).toBeLessThan(toastOrder);
  });

  it("rejects without a toast when the request fails", async () => {
    const failure = new ApiError(503, { status: 503, detail: "Błąd" });
    changePasswordMock.mockRejectedValue(failure);
    const change = renderChange();

    await expect(change(REQUEST)).rejects.toBe(failure);

    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("rejects without a request when there is no session token", async () => {
    readSessionTokenMock.mockReturnValue(undefined);
    const change = renderChange();

    await expect(change(REQUEST)).rejects.toThrow("Missing session token");

    expect(changePasswordMock).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });
});
