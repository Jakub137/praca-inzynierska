import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import ResetPasswordPage, { metadata } from "@/app/(auth)/reset-password/page";

type SearchParams = { [key: string]: string | string[] | undefined };

async function renderPage(query: SearchParams) {
  render(await ResetPasswordPage({ searchParams: Promise.resolve(query) }));
}

describe("ResetPasswordPage", () => {
  it("sets the page title", () => {
    expect(metadata.title).toBe("Ustaw nowe hasło");
  });

  it("shows the form when the address carries a token", async () => {
    await renderPage({ token: "abc123" });

    expect(
      screen.getByRole("heading", { level: 1, name: "Ustaw nowe hasło" }),
    ).toBeDefined();
    expect(screen.getByLabelText("Nowe hasło")).toBeDefined();
  });

  it.each([
    ["no token", {}],
    ["an empty token", { token: "" }],
    ["a repeated parameter", { token: ["a", "b"] }],
  ])("shows the invalid link view for %s", async (_name, query) => {
    await renderPage(query);

    expect(
      screen.getByRole("heading", {
        level: 1,
        name: "Link do resetu hasła nie działa",
      }),
    ).toBeDefined();
    expect(screen.queryByLabelText("Nowe hasło")).toBeNull();
  });
});
