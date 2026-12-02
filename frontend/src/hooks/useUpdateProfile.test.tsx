import { renderHook } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  PROFILE_UPDATED_MESSAGE,
  useUpdateProfile,
} from "@/hooks/useUpdateProfile";
import { ApiError } from "@/lib/api/errors";
import type { UpdateProfileRequest, UserResponse } from "@/types/api";

const updateProfileMock = vi.hoisted(() =>
  vi.fn<
    (token: string, request: UpdateProfileRequest) => Promise<UserResponse>
  >(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const updateUserMock = vi.hoisted(() => vi.fn());
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/api/users", () => ({ updateProfile: updateProfileMock }));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/hooks/useAuth", () => ({
  useAuth: () => ({ updateUser: updateUserMock }),
}));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const REQUEST: UpdateProfileRequest = {
  firstName: "Anna",
  lastName: "Janiec",
  defaultCurrency: "EUR",
};
const SAVED_USER: UserResponse = {
  id: "1",
  email: "jakub@example.com",
  firstName: "Anna",
  lastName: "Janiec",
  defaultCurrency: "EUR",
  createdAt: "2026-11-01T10:00:00Z",
};

function renderUpdate() {
  const onUpdated = vi.fn();
  const { result } = renderHook(() => useUpdateProfile({ onUpdated }));
  return { update: result.current, onUpdated };
}

describe("useUpdateProfile", () => {
  beforeEach(() => {
    updateProfileMock.mockReset();
    readSessionTokenMock.mockReset();
    updateUserMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("puts with the session token, then updates the session user without createdAt, then notifies, then shows the toast", async () => {
    updateProfileMock.mockResolvedValue(SAVED_USER);
    const { update, onUpdated } = renderUpdate();

    await update(REQUEST);

    expect(updateProfileMock).toHaveBeenCalledWith("token", REQUEST);
    expect(updateUserMock).toHaveBeenCalledWith({
      id: "1",
      email: "jakub@example.com",
      firstName: "Anna",
      lastName: "Janiec",
      defaultCurrency: "EUR",
    });
    expect(onUpdated).toHaveBeenCalledTimes(1);
    expect(showToastMock).toHaveBeenCalledWith("Profil został zaktualizowany");
    expect(PROFILE_UPDATED_MESSAGE).toBe("Profil został zaktualizowany");
    const [userOrder = 0] = updateUserMock.mock.invocationCallOrder;
    const [updatedOrder = 0] = onUpdated.mock.invocationCallOrder;
    const [toastOrder = 0] = showToastMock.mock.invocationCallOrder;
    expect(userOrder).toBeGreaterThan(0);
    expect(userOrder).toBeLessThan(updatedOrder);
    expect(updatedOrder).toBeLessThan(toastOrder);
  });

  it("rejects without touching the session or showing a toast when the request fails", async () => {
    const failure = new ApiError(503, { status: 503, detail: "Błąd" });
    updateProfileMock.mockRejectedValue(failure);
    const { update, onUpdated } = renderUpdate();

    await expect(update(REQUEST)).rejects.toBe(failure);

    expect(updateUserMock).not.toHaveBeenCalled();
    expect(onUpdated).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("rejects without a request when there is no session token", async () => {
    readSessionTokenMock.mockReturnValue(undefined);
    const { update, onUpdated } = renderUpdate();

    await expect(update(REQUEST)).rejects.toThrow("Missing session token");

    expect(updateProfileMock).not.toHaveBeenCalled();
    expect(updateUserMock).not.toHaveBeenCalled();
    expect(onUpdated).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });
});
