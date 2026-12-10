import { act, fireEvent, render, screen } from "@testing-library/react";
import { useState } from "react";
import { beforeAll, beforeEach, describe, expect, it, vi } from "vitest";
import { SettingsDialog } from "@/components/settings/SettingsDialog";
import { ApiError } from "@/lib/api/errors";
import { AuthContext } from "@/lib/auth/authContext";
import {
  NEW_PASSWORD_HINT,
  PASSWORD_CHANGED_MESSAGE,
} from "@/lib/password/passwordForm";
import { makeAuthValue, TEST_USER } from "@/test-utils/authContextValue";
import { expectNoAxeViolations } from "@/test-utils/axe";
import { installDialogStub } from "@/test-utils/dialog";
import type { ChangePasswordRequest } from "@/types/api";

const changePasswordMock = vi.hoisted(() =>
  vi.fn<(token: string, request: ChangePasswordRequest) => Promise<void>>(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/api/users", () => ({
  updateProfile: vi.fn(),
  changePassword: changePasswordMock,
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const CURRENT = "Obecne hasło *";
const NEW = "Nowe hasło *";
const CONFIRMATION = "Powtórz nowe hasło *";
const SECURITY_TAB = "Bezpieczeństwo";
const PREFERENCES_TAB = "Preferencje";
const SHOW_PASSWORD = "Pokaż hasło";
// The spaces are part of the passwords: nothing is trimmed.
const CURRENT_PASSWORD = " Stare1!haslo ";
const NEW_PASSWORD = " Nowe2@haslo ";

function renderDialog() {
  const onClose = vi.fn();
  const updateUser = vi.fn();
  render(
    <AuthContext.Provider value={makeAuthValue({ updateUser })}>
      <SettingsDialog user={TEST_USER} onClose={onClose} />
    </AuthContext.Provider>,
  );
  openSecurityTab();
  return { onClose, updateUser };
}

function openSecurityTab() {
  fireEvent.click(screen.getByRole("tab", { name: SECURITY_TAB }));
}

function fill(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

function fillAll(current: string, next: string, confirmation: string) {
  fill(CURRENT, current);
  fill(NEW, next);
  fill(CONFIRMATION, confirmation);
}

function fillValid() {
  fillAll(CURRENT_PASSWORD, NEW_PASSWORD, NEW_PASSWORD);
}

function valueOf(label: string): string {
  return (screen.getByLabelText(label) as HTMLInputElement).value;
}

function alertTexts() {
  return screen.getAllByRole("alert").map((item) => item.textContent);
}

async function submit() {
  await act(async () => {
    fireEvent.click(screen.getByRole("button", { name: "Zmień hasło" }));
  });
}

// Lets the test close the dialog the way UserCard does: the parent unmounts it.
function ReopenableDialog() {
  const [isOpen, setIsOpen] = useState(true);
  if (!isOpen) {
    return (
      <button type="button" onClick={() => setIsOpen(true)}>
        Otwórz ustawienia
      </button>
    );
  }
  return <SettingsDialog user={TEST_USER} onClose={() => setIsOpen(false)} />;
}

describe("SettingsDialog: Security tab", () => {
  it("has no axe violations, also with field errors", async () => {
    renderDialog();
    await expectNoAxeViolations();

    await submit();

    await expectNoAxeViolations();
  });

  beforeAll(installDialogStub);

  beforeEach(() => {
    changePasswordMock.mockReset();
    readSessionTokenMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("shows three password fields limited to 64 characters and the helper text under the new password", () => {
    renderDialog();

    for (const label of [CURRENT, NEW, CONFIRMATION]) {
      const input = screen.getByLabelText(label) as HTMLInputElement;
      expect(input.type).toBe("password");
      expect(input.getAttribute("maxlength")).toBe("64");
      expect(input.className).toContain("border-input-border");
    }
    const hintId =
      screen.getByLabelText(NEW).getAttribute("aria-describedby") ?? "";
    expect(document.getElementById(hintId)?.textContent).toBe(
      NEW_PASSWORD_HINT,
    );
  });

  it("gives every password field its own show/hide button", () => {
    renderDialog();

    fireEvent.click(screen.getAllByRole("button", { name: SHOW_PASSWORD })[0]);

    expect((screen.getByLabelText(CURRENT) as HTMLInputElement).type).toBe(
      "text",
    );
    expect((screen.getByLabelText(NEW) as HTMLInputElement).type).toBe(
      "password",
    );
    expect((screen.getByLabelText(CONFIRMATION) as HTMLInputElement).type).toBe(
      "password",
    );
    expect(screen.getAllByRole("button", { name: SHOW_PASSWORD })).toHaveLength(
      2,
    );
  });

  it("offers Anuluj and Zmień hasło in the footer instead of the other tabs' buttons", () => {
    renderDialog();

    expect(screen.getByRole("button", { name: "Anuluj" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "Zmień hasło" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "Zapisz zmiany" })).toBeNull();
  });

  it("sends nothing, shows three messages and focuses the current password when the form is empty", async () => {
    renderDialog();

    await submit();

    expect(changePasswordMock).not.toHaveBeenCalled();
    expect(alertTexts()).toEqual([
      "Obecne hasło jest wymagane",
      "Nowe hasło jest wymagane",
      "Powtórz nowe hasło, aby upewnić się, że nie ma w nim literówki",
    ]);
    expect(document.activeElement).toBe(screen.getByLabelText(CURRENT));
  });

  it("sends nothing and focuses the new password when it breaks a rule and the repeat differs", async () => {
    renderDialog();

    fillAll(CURRENT_PASSWORD, "Nowe2haslo", "Nowe2hasla");
    await submit();

    expect(changePasswordMock).not.toHaveBeenCalled();
    expect(alertTexts()).toEqual([
      "Hasło musi zawierać co najmniej jeden znak specjalny",
      "Hasła nie są takie same. Wpisz to samo hasło w obu polach.",
    ]);
    expect(document.activeElement).toBe(screen.getByLabelText(NEW));
  });

  it("sends the passwords untrimmed, shows the toast and the success message, clears the fields and keeps the dialog open", async () => {
    changePasswordMock.mockResolvedValue(undefined);
    const { onClose, updateUser } = renderDialog();

    fillValid();
    await submit();

    expect(changePasswordMock).toHaveBeenCalledWith("token", {
      currentPassword: CURRENT_PASSWORD,
      newPassword: NEW_PASSWORD,
    });
    expect(showToastMock).toHaveBeenCalledWith(PASSWORD_CHANGED_MESSAGE);
    expect(screen.getByRole("status").textContent).toBe(
      PASSWORD_CHANGED_MESSAGE,
    );
    expect(valueOf(CURRENT)).toBe("");
    expect(valueOf(NEW)).toBe("");
    expect(valueOf(CONFIRMATION)).toBe("");
    expect(document.activeElement).toBe(screen.getByLabelText(CURRENT));
    expect(onClose).not.toHaveBeenCalled();
    expect(updateUser).not.toHaveBeenCalled();
  });

  it("removes the success message at the next edit", async () => {
    changePasswordMock.mockResolvedValue(undefined);
    renderDialog();

    fillValid();
    await submit();
    fill(CURRENT, "x");

    expect(screen.queryByRole("status")).toBeNull();
  });

  it("shows 400 field errors at the fields, focuses the first and keeps the values", async () => {
    changePasswordMock.mockRejectedValue(
      new ApiError(400, {
        status: 400,
        fieldErrors: [
          {
            field: "newPassword",
            message: "Nowe hasło musi różnić się od obecnego",
          },
          {
            field: "currentPassword",
            message: "Obecne hasło jest nieprawidłowe",
          },
        ],
      }),
    );
    renderDialog();

    fillValid();
    await submit();

    expect(alertTexts()).toEqual([
      "Obecne hasło jest nieprawidłowe",
      "Nowe hasło musi różnić się od obecnego",
    ]);
    expect(document.activeElement).toBe(screen.getByLabelText(CURRENT));
    expect(valueOf(CURRENT)).toBe(CURRENT_PASSWORD);
    expect(valueOf(NEW)).toBe(NEW_PASSWORD);
    expect(valueOf(CONFIRMATION)).toBe(NEW_PASSWORD);
    expect(showToastMock).not.toHaveBeenCalled();
    expect(screen.queryByRole("status")).toBeNull();
  });

  it("shows the detail of a 500 in the dialog, focuses it and keeps the values", async () => {
    changePasswordMock.mockRejectedValue(
      new ApiError(500, { status: 500, detail: "Błąd serwera." }),
    );
    renderDialog();

    fillValid();
    await submit();

    const alert = screen.getByRole("alert");
    expect(alert.textContent).toBe("Błąd serwera.");
    expect(document.activeElement).toBe(alert);
    expect(valueOf(CURRENT)).toBe(CURRENT_PASSWORD);
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("blocks a second submit while the request is pending", async () => {
    let resolveChange: () => void = () => {};
    const pending = new Promise<void>((resolve) => {
      resolveChange = () => resolve();
    });
    changePasswordMock.mockImplementation(() => pending);
    renderDialog();

    fillValid();
    await submit();
    const saving = screen.getByRole("button", {
      name: "Zapisywanie…",
    }) as HTMLButtonElement;
    expect(saving.disabled).toBe(true);
    fireEvent.submit(screen.getByLabelText(CURRENT).closest("form") as Element);
    await act(async () => {
      resolveChange();
    });

    expect(changePasswordMock).toHaveBeenCalledTimes(1);
    expect(screen.getByRole("button", { name: "Zmień hasło" })).toBeTruthy();
    expect(valueOf(CURRENT)).toBe("");
  });

  it("keeps the typed passwords when switching tabs", () => {
    renderDialog();

    fill(NEW, "abc");
    fireEvent.click(screen.getByRole("tab", { name: PREFERENCES_TAB }));
    openSecurityTab();

    expect(valueOf(NEW)).toBe("abc");
  });

  it("forgets the typed passwords when the dialog is closed and opened again", () => {
    render(
      <AuthContext.Provider value={makeAuthValue()}>
        <ReopenableDialog />
      </AuthContext.Provider>,
    );
    openSecurityTab();
    fillAll("Stare1!haslo", "Nowe2@haslo", "Nowe2@haslo");

    fireEvent.click(screen.getByRole("button", { name: "Anuluj" }));
    expect(screen.queryByRole("dialog")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "Otwórz ustawienia" }));
    openSecurityTab();

    expect(valueOf(CURRENT)).toBe("");
    expect(valueOf(NEW)).toBe("");
    expect(valueOf(CONFIRMATION)).toBe("");
  });

  it("does not make the panels with fields a tab stop", () => {
    renderDialog();

    expect(
      screen
        .getByRole("tabpanel", { name: SECURITY_TAB })
        .hasAttribute("tabindex"),
    ).toBe(false);

    // A hidden panel has no accessible name in Testing Library, so open the tab first.
    fireEvent.click(screen.getByRole("tab", { name: PREFERENCES_TAB }));
    expect(
      screen
        .getByRole("tabpanel", { name: PREFERENCES_TAB })
        .hasAttribute("tabindex"),
    ).toBe(false);
  });
});
