import { describe, expect, it, vi } from "vitest";
import { getNotifications } from "@/lib/api/notifications";
import { PAYMENT_NOTIFICATION } from "@/test-utils/notifications";

const apiRequestMock = vi.hoisted(() => vi.fn());

vi.mock("@/lib/api/client", () => ({ apiRequest: apiRequestMock }));

describe("getNotifications", () => {
  it("asks for /notifications with the token", async () => {
    apiRequestMock.mockResolvedValue([PAYMENT_NOTIFICATION]);

    await expect(getNotifications("abc")).resolves.toEqual([
      PAYMENT_NOTIFICATION,
    ]);
    expect(apiRequestMock).toHaveBeenCalledWith("/notifications", {
      token: "abc",
    });
  });
});
