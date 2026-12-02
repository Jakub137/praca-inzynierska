import { fireEvent, render, screen } from "@testing-library/react";
import { beforeAll, describe, expect, it, vi } from "vitest";
import { UserCard } from "@/components/layout/UserCard";
import { AuthContext, type AuthContextValue } from "@/lib/auth/authContext";
import { makeAuthValue } from "@/test-utils/authContextValue";
import { installDialogStub } from "@/test-utils/dialog";

vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: vi.fn() }),
}));

const PROFILE_BUTTON = "Ustawienia konta, Jakub Janiec";

function renderCard(value: AuthContextValue) {
  render(
    <AuthContext.Provider value={value}>
      <UserCard />
    </AuthContext.Provider>,
  );
}

describe("UserCard", () => {
  beforeAll(installDialogStub);

  it("shows the initials badge and the full name", () => {
    renderCard(makeAuthValue());

    expect(screen.getByText("JJ")).toBeDefined();
    expect(screen.getByText("Jakub Janiec")).toBeDefined();
  });

  it("renders the profile as a button that opens a dialog, named after the account and the user", () => {
    renderCard(makeAuthValue());
    const button = screen.getByRole("button", { name: PROFILE_BUTTON });

    expect(button.getAttribute("type")).toBe("button");
    expect(button.getAttribute("aria-haspopup")).toBe("dialog");
    expect(button.textContent).toContain("Jakub Janiec");
  });

  it("opens the settings dialog on the My Profile tab when the profile is clicked", () => {
    renderCard(makeAuthValue());
    expect(screen.queryByRole("dialog")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: PROFILE_BUTTON }));

    expect(
      screen.getByRole("dialog", { name: "Ustawienia konta" }),
    ).toBeDefined();
    expect(
      screen
        .getByRole("tab", { name: "Mój profil" })
        .getAttribute("aria-selected"),
    ).toBe("true");
  });

  it("closes the dialog with Anuluj and returns the focus to the profile button", () => {
    renderCard(makeAuthValue());
    const button = screen.getByRole("button", { name: PROFILE_BUTTON });
    fireEvent.click(button);

    fireEvent.click(screen.getByRole("button", { name: "Anuluj" }));

    expect(screen.queryByRole("dialog")).toBeNull();
    expect(document.activeElement).toBe(button);
  });

  it("renders the sign-out control as a button with visible text", () => {
    renderCard(makeAuthValue());
    const button = screen.getByRole("button", { name: "Wyloguj się" });

    expect(button.tagName).toBe("BUTTON");
    expect(button.getAttribute("type")).toBe("button");
    expect(button.textContent).toBe("Wyloguj się");
  });

  it("calls logout when the button is clicked", () => {
    const logout = vi.fn();
    renderCard(makeAuthValue({ logout }));

    fireEvent.click(screen.getByRole("button", { name: "Wyloguj się" }));

    expect(logout).toHaveBeenCalledTimes(1);
  });

  it("shows no name and no profile button while the session is loading", () => {
    renderCard(makeAuthValue({ status: "loading", user: undefined }));

    expect(screen.queryByText("Jakub Janiec")).toBeNull();
    expect(
      screen.queryByRole("button", { name: /Ustawienia konta/ }),
    ).toBeNull();
    expect(screen.getByRole("button", { name: "Wyloguj się" })).toBeDefined();
  });

  it("shows no name when the session could not be restored", () => {
    renderCard(makeAuthValue({ status: "error", user: undefined }));

    expect(screen.queryByText("Jakub Janiec")).toBeNull();
    expect(screen.getByRole("button", { name: "Wyloguj się" })).toBeDefined();
  });
});
