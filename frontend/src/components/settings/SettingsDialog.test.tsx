import { act, fireEvent, render, screen, within } from "@testing-library/react";
import { beforeAll, beforeEach, describe, expect, it, vi } from "vitest";
import { SettingsDialog } from "@/components/settings/SettingsDialog";
import {
  ApiError,
  NETWORK_ERROR_MESSAGE,
  NetworkError,
} from "@/lib/api/errors";
import { AuthContext } from "@/lib/auth/authContext";
import { makeAuthValue, TEST_USER } from "@/test-utils/authContextValue";
import { expectNoAxeViolations } from "@/test-utils/axe";
import { installDialogStub } from "@/test-utils/dialog";
import type { UpdateProfileRequest, UserResponse } from "@/types/api";

const updateProfileMock = vi.hoisted(() =>
  vi.fn<
    (token: string, request: UpdateProfileRequest) => Promise<UserResponse>
  >(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);
const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/lib/api/users", () => ({
  updateProfile: updateProfileMock,
  changePassword: vi.fn(),
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));
vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const FIRST_NAME = "Imię *";
const LAST_NAME = "Nazwisko *";
const CURRENCY = "Waluta domyślna *";
const PROFILE_TAB = "Mój profil";
const SECURITY_TAB = "Bezpieczeństwo";
const PREFERENCES_TAB = "Preferencje";
const SAVED_USER: UserResponse = {
  ...TEST_USER,
  firstName: "Anna",
  defaultCurrency: "EUR",
  createdAt: "2026-11-01T10:00:00Z",
};

function renderDialog() {
  const onClose = vi.fn();
  const updateUser = vi.fn();
  render(
    <AuthContext.Provider value={makeAuthValue({ updateUser })}>
      <SettingsDialog user={TEST_USER} onClose={onClose} />
    </AuthContext.Provider>,
  );
  return { onClose, updateUser };
}

function fill(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

function valueOf(label: string): string {
  return (screen.getByLabelText(label) as HTMLInputElement).value;
}

function tab(name: string): HTMLElement {
  return screen.getByRole("tab", { name });
}

async function save() {
  await act(async () => {
    fireEvent.click(screen.getByRole("button", { name: "Zapisz zmiany" }));
  });
}

describe("SettingsDialog", () => {
  it("has no axe violations", async () => {
    renderDialog();

    await expectNoAxeViolations();
  });

  beforeAll(installDialogStub);

  beforeEach(() => {
    updateProfileMock.mockReset();
    readSessionTokenMock.mockReset();
    showToastMock.mockReset();
    readSessionTokenMock.mockReturnValue("token");
  });

  it("renders the title and the three tabs with My Profile selected", () => {
    renderDialog();

    expect(
      screen.getByRole("dialog", { name: "Ustawienia konta" }),
    ).toBeTruthy();
    expect(screen.getAllByRole("tab").map((item) => item.textContent)).toEqual([
      PROFILE_TAB,
      SECURITY_TAB,
      PREFERENCES_TAB,
    ]);
    expect(tab(PROFILE_TAB).getAttribute("aria-selected")).toBe("true");
    expect(tab(SECURITY_TAB).getAttribute("aria-selected")).toBe("false");
    expect(tab(PREFERENCES_TAB).getAttribute("aria-selected")).toBe("false");
  });

  it("fills the fields from the user and focuses the first name", () => {
    renderDialog();

    expect(document.activeElement).toBe(screen.getByLabelText(FIRST_NAME));
    expect(valueOf(FIRST_NAME)).toBe("Jakub");
    expect(valueOf(LAST_NAME)).toBe("Janiec");
    expect(valueOf(CURRENCY)).toBe("PLN");
  });

  it("shows the initials as the profile photo", () => {
    renderDialog();

    expect(screen.getByText("JJ")).toBeTruthy();
  });

  it("shows the e-mail as read-only with its explanation", () => {
    renderDialog();

    const email = screen.getByLabelText("E-mail") as HTMLInputElement;
    const hintId = email.getAttribute("aria-describedby") ?? "";
    expect(email.value).toBe(TEST_USER.email);
    expect(email.readOnly).toBe(true);
    expect(document.getElementById(hintId)?.textContent).toBe(
      "Adres e-mail jest loginem do konta, więc nie można go zmienić.",
    );
  });

  it("limits the names to 60 characters", () => {
    renderDialog();

    expect(screen.getByLabelText(FIRST_NAME).getAttribute("maxlength")).toBe(
      "60",
    );
    expect(screen.getByLabelText(LAST_NAME).getAttribute("maxlength")).toBe(
      "60",
    );
  });

  it("offers the five supported currencies", () => {
    renderDialog();

    const options = within(screen.getByLabelText(CURRENCY)).getAllByRole(
      "option",
    );
    expect(
      options.map((option) => (option as HTMLOptionElement).value),
    ).toEqual(["PLN", "EUR", "USD", "GBP", "CHF"]);
  });

  it("gives the fields the input-border token", () => {
    renderDialog();

    for (const label of [FIRST_NAME, LAST_NAME, CURRENCY]) {
      expect(screen.getByLabelText(label).className).toContain(
        "border-input-border",
      );
    }
  });

  it("shows the Preferences panel with its own footer instead of the profile one", () => {
    renderDialog();

    fireEvent.click(tab(PREFERENCES_TAB));

    expect(tab(PREFERENCES_TAB).getAttribute("aria-selected")).toBe("true");
    expect(
      screen.getByRole("tabpanel", { name: PREFERENCES_TAB }).textContent,
    ).toBe("Wczytywanie preferencji…");
    expect(screen.queryByRole("tabpanel", { name: PROFILE_TAB })).toBeNull();
    expect(screen.queryByRole("button", { name: "Zapisz zmiany" })).toBeNull();
    expect(screen.getByRole("button", { name: "Anuluj" })).toBeTruthy();
    expect(
      (
        screen.getByRole("button", {
          name: "Zapisz ustawienia",
        }) as HTMLButtonElement
      ).disabled,
    ).toBe(true);
  });

  it("keeps the typed values when switching tabs", () => {
    renderDialog();

    fill(FIRST_NAME, "Anna");
    fireEvent.click(tab(PREFERENCES_TAB));
    fireEvent.click(tab(PROFILE_TAB));

    expect(valueOf(FIRST_NAME)).toBe("Anna");
  });

  it.each([
    [PROFILE_TAB, "ArrowRight", SECURITY_TAB],
    [PROFILE_TAB, "ArrowLeft", PREFERENCES_TAB],
    [PROFILE_TAB, "End", PREFERENCES_TAB],
    [PREFERENCES_TAB, "ArrowRight", PROFILE_TAB],
    [PREFERENCES_TAB, "Home", PROFILE_TAB],
  ])("from %s the key %s selects and focuses %s", (from, key, to) => {
    renderDialog();
    fireEvent.click(tab(from));

    fireEvent.keyDown(tab(from), { key });

    expect(tab(to).getAttribute("aria-selected")).toBe("true");
    expect(document.activeElement).toBe(tab(to));
  });

  it("ignores keys that do not move between tabs", () => {
    renderDialog();

    fireEvent.keyDown(tab(PROFILE_TAB), { key: "a" });

    expect(tab(PROFILE_TAB).getAttribute("aria-selected")).toBe("true");
  });

  it("keeps only the selected tab in the tab order", () => {
    renderDialog();

    expect(tab(PROFILE_TAB).tabIndex).toBe(0);
    expect(tab(SECURITY_TAB).tabIndex).toBe(-1);
    expect(tab(PREFERENCES_TAB).tabIndex).toBe(-1);
  });

  it("sends nothing, shows both messages and focuses the first name when the names are blank", async () => {
    renderDialog();

    fill(FIRST_NAME, "   ");
    fill(LAST_NAME, "");
    await save();

    expect(updateProfileMock).not.toHaveBeenCalled();
    expect(
      screen.getAllByRole("alert").map((item) => item.textContent),
    ).toEqual(["Imię jest wymagane", "Nazwisko jest wymagane"]);
    expect(document.activeElement).toBe(screen.getByLabelText(FIRST_NAME));
  });

  it("sends the trimmed names and the currency, updates the session user, shows the toast and closes", async () => {
    updateProfileMock.mockResolvedValue(SAVED_USER);
    const { onClose, updateUser } = renderDialog();

    fill(FIRST_NAME, "  Anna  ");
    fill(CURRENCY, "EUR");
    await save();

    expect(updateProfileMock).toHaveBeenCalledWith("token", {
      firstName: "Anna",
      lastName: "Janiec",
      defaultCurrency: "EUR",
    });
    expect(updateUser).toHaveBeenCalledWith({
      id: "1",
      email: "jakub@example.com",
      firstName: "Anna",
      lastName: "Janiec",
      defaultCurrency: "EUR",
    });
    expect(showToastMock).toHaveBeenCalledWith("Profil został zaktualizowany");
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("shows 400 field errors at the fields, focuses the first and keeps the values", async () => {
    updateProfileMock.mockRejectedValue(
      new ApiError(400, {
        status: 400,
        fieldErrors: [
          { field: "lastName", message: "Nazwisko jest wymagane" },
          { field: "firstName", message: "Imię jest wymagane" },
        ],
      }),
    );
    const { onClose, updateUser } = renderDialog();

    fill(FIRST_NAME, "Anna");
    await save();

    expect(
      screen.getAllByRole("alert").map((item) => item.textContent),
    ).toEqual(["Imię jest wymagane", "Nazwisko jest wymagane"]);
    expect(document.activeElement).toBe(screen.getByLabelText(FIRST_NAME));
    expect(valueOf(FIRST_NAME)).toBe("Anna");
    expect(updateUser).not.toHaveBeenCalled();
    expect(onClose).not.toHaveBeenCalled();
  });

  it("shows the detail of a 500 in the dialog, keeps the values and does not touch the session", async () => {
    updateProfileMock.mockRejectedValue(
      new ApiError(500, { status: 500, detail: "Błąd serwera." }),
    );
    const { onClose, updateUser } = renderDialog();

    fill(FIRST_NAME, "Anna");
    await save();

    expect(screen.getByRole("alert").textContent).toBe("Błąd serwera.");
    expect(valueOf(FIRST_NAME)).toBe("Anna");
    expect(updateUser).not.toHaveBeenCalled();
    expect(onClose).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("shows a network failure in the dialog", async () => {
    updateProfileMock.mockRejectedValue(new NetworkError());
    renderDialog();

    await save();

    expect(screen.getByRole("alert").textContent).toBe(NETWORK_ERROR_MESSAGE);
  });

  it("blocks a second submit while the request is pending", async () => {
    let resolveSubmit: () => void = () => {};
    const pending = new Promise<UserResponse>((resolve) => {
      resolveSubmit = () => resolve(SAVED_USER);
    });
    updateProfileMock.mockImplementation(() => pending);
    renderDialog();

    await save();
    const saving = screen.getByRole("button", {
      name: "Zapisywanie…",
    }) as HTMLButtonElement;
    expect(saving.disabled).toBe(true);
    fireEvent.submit(
      screen.getByRole("dialog").querySelector("form") as Element,
    );
    await act(async () => {
      resolveSubmit();
    });

    expect(updateProfileMock).toHaveBeenCalledTimes(1);
    expect(screen.getByRole("button", { name: "Zapisz zmiany" })).toBeTruthy();
  });

  it("closes with Anuluj without sending anything", () => {
    const { onClose } = renderDialog();

    fireEvent.click(screen.getByRole("button", { name: "Anuluj" }));

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(updateProfileMock).not.toHaveBeenCalled();
  });
});
