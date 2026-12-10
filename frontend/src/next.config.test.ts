import { describe, expect, it } from "vitest";
// The config file lives outside src/, so the "@/" alias cannot reach it.
import nextConfig from "../next.config";

describe("next.config headers", () => {
  it("sends no Referer from the reset password page", async () => {
    expect(await nextConfig.headers?.()).toEqual([
      {
        source: "/reset-password",
        headers: [{ key: "Referrer-Policy", value: "no-referrer" }],
      },
    ]);
  });
});
