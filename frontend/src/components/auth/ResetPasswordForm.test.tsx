import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ResetPasswordForm } from "@/components/auth/ResetPasswordForm";
import {
  ApiError,
  NETWORK_ERROR_MESSAGE,
  NetworkError,
} from "@/lib/api/errors";
import { expectNoAxeViolations } from "@/test-utils/axe";

const { confirmPasswordResetMock } = vi.hoisted(() => ({
  confirmPasswordResetMock: vi.fn(),
}));

vi.mock("@/lib/api/auth", () => ({
  confirmPasswordReset: confirmPasswordResetMock,
}));

const TOKEN = "abc123-token";
const PASSWORD = "Nowe!Haslo1";
const NEW_LABEL = "Nowe hasło";
const CONFIRM_LABEL = "Powtórz nowe hasło";
const SUBMIT_LABEL = "Zmień hasło";
const MISMATCH_MESSAGE =
  "Hasła nie są takie same. Wpisz to samo hasło w obu polach.";
const BAD_LINK_MESSAGE =
  "Link do resetu hasła jest nieprawidłowy lub wygasł. Poproś o nowy link.";
const MISSING_TOKEN_MESSAGE =
  "Link do resetu hasła jest niepełny albo został już użyty. Poproś o nowy link.";
const BAD_LINK_HEADING = "Link do resetu hasła nie działa";

function fillField(label: string, value: string) {
  fireEvent.change(screen.getByLabelText(label), { target: { value } });
}

function fillValidForm() {
  fillField(NEW_LABEL, PASSWORD);
  fillField(CONFIRM_LABEL, PASSWORD);
}

function clickSubmit() {
  fireEvent.click(screen.getByRole("button", { name: SUBMIT_LABEL }));
}

function typeOf(label: string) {
  return screen.getByLabelText(label).getAttribute("type");
}

describe("ResetPasswordForm", () => {
  it("has no axe violations, also with field errors", async () => {
    render(<ResetPasswordForm token={TOKEN} />);
    await expectNoAxeViolations();

    clickSubmit();

    await expectNoAxeViolations();
  });

  beforeEach(() => {
    confirmPasswordResetMock.mockReset();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("renders the heading, both fields and the password rules", () => {
    render(<ResetPasswordForm token={TOKEN} />);

    expect(
      screen.getByRole("heading", { level: 1, name: "Ustaw nowe hasło" }),
    ).toBeDefined();
    expect(screen.getByLabelText(NEW_LABEL)).toBeDefined();
    expect(screen.getByLabelText(CONFIRM_LABEL)).toBeDefined();
    expect(
      screen.getByText(
        "Od 8 do 64 znaków, w tym co najmniej jedna cyfra, wielka litera i znak specjalny.",
      ),
    ).toBeDefined();
  });

  it("posts the form natively, so an early submit keeps the password out of the URL", () => {
    render(<ResetPasswordForm token={TOKEN} />);

    const form = document.querySelector("form") as HTMLFormElement;
    expect(form.getAttribute("method")).toBe("post");
    expect(fireEvent.submit(form)).toBe(false);
  });

  it("blocks the request and focuses the confirmation when the passwords differ", async () => {
    render(<ResetPasswordForm token={TOKEN} />);
    fillField(NEW_LABEL, PASSWORD);
    fillField(CONFIRM_LABEL, "Inne!Haslo2");

    clickSubmit();

    expect(screen.getByText(MISMATCH_MESSAGE)).toBeDefined();
    expect(confirmPasswordResetMock).not.toHaveBeenCalled();
    await waitFor(() =>
      expect(document.activeElement).toBe(screen.getByLabelText(CONFIRM_LABEL)),
    );
  });

  it("blocks the request for a weak password and says how to fix it", () => {
    render(<ResetPasswordForm token={TOKEN} />);
    fillField(NEW_LABEL, "abc");
    fillField(CONFIRM_LABEL, "abc");

    clickSubmit();

    expect(screen.getByText("Hasło musi mieć od 8 do 64 znaków")).toBeDefined();
    expect(confirmPasswordResetMock).not.toHaveBeenCalled();
  });

  it("sets the password with the token and shows the success view", async () => {
    confirmPasswordResetMock.mockResolvedValue(undefined);
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    const heading = await screen.findByRole("heading", {
      level: 1,
      name: "Hasło zostało zmienione",
    });
    expect(confirmPasswordResetMock).toHaveBeenCalledWith(TOKEN, PASSWORD);
    await waitFor(() => expect(document.activeElement).toBe(heading));
    expect(screen.queryByLabelText(NEW_LABEL)).toBeNull();
    expect(
      screen
        .getByRole("link", { name: "Przejdź do logowania" })
        .getAttribute("href"),
    ).toBe("/login");
  });

  it("removes the token from the address bar and still sends it", async () => {
    const replaceState = vi.spyOn(window.history, "replaceState");
    confirmPasswordResetMock.mockResolvedValue(undefined);
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    expect(replaceState).toHaveBeenCalledWith(null, "", "/reset-password");
    await waitFor(() =>
      expect(confirmPasswordResetMock).toHaveBeenCalledWith(TOKEN, PASSWORD),
    );
  });

  it("shows the invalid link view without a token and calls no API", () => {
    render(<ResetPasswordForm token={null} />);

    expect(
      screen.getByRole("heading", { level: 1, name: BAD_LINK_HEADING }),
    ).toBeDefined();
    expect(screen.getByText(MISSING_TOKEN_MESSAGE)).toBeDefined();
    expect(screen.queryByLabelText(NEW_LABEL)).toBeNull();
    expect(
      screen
        .getByRole("link", { name: "Poproś o nowy link" })
        .getAttribute("href"),
    ).toBe("/forgot-password");
    expect(confirmPasswordResetMock).not.toHaveBeenCalled();
  });

  it("shows the server message and the way to a new link for a rejected token", async () => {
    confirmPasswordResetMock.mockRejectedValue(
      new ApiError(400, {
        status: 400,
        fieldErrors: [{ field: "token", message: BAD_LINK_MESSAGE }],
      }),
    );
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    await screen.findByRole("heading", { level: 1, name: BAD_LINK_HEADING });
    expect(screen.getByText(BAD_LINK_MESSAGE)).toBeDefined();
    expect(
      screen
        .getByRole("link", { name: "Poproś o nowy link" })
        .getAttribute("href"),
    ).toBe("/forgot-password");
  });

  it("shows a 400 reported on the new password under the field", async () => {
    const message = "Hasło musi zawierać co najmniej jedną cyfrę";
    confirmPasswordResetMock.mockRejectedValue(
      new ApiError(400, {
        status: 400,
        fieldErrors: [{ field: "newPassword", message }],
      }),
    );
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    expect(await screen.findByText(message)).toBeDefined();
    expect(screen.getByLabelText(NEW_LABEL).getAttribute("aria-invalid")).toBe(
      "true",
    );
    await waitFor(() =>
      expect(document.activeElement).toBe(screen.getByLabelText(NEW_LABEL)),
    );
  });

  it("keeps the form and the typed passwords after a network error", async () => {
    confirmPasswordResetMock.mockRejectedValue(new NetworkError());
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    expect(await screen.findByText(NETWORK_ERROR_MESSAGE)).toBeDefined();
    expect(screen.getByLabelText<HTMLInputElement>(NEW_LABEL).value).toBe(
      PASSWORD,
    );
  });

  it("disables the button and shows progress while the request runs", async () => {
    confirmPasswordResetMock.mockReturnValue(new Promise(() => undefined));
    render(<ResetPasswordForm token={TOKEN} />);
    fillValidForm();

    clickSubmit();

    const button = await screen.findByRole("button", { name: "Zapisywanie…" });
    expect(button.hasAttribute("disabled")).toBe(true);
    expect(confirmPasswordResetMock).toHaveBeenCalledTimes(1);
  });

  it("toggles the visibility of the two password fields independently", () => {
    render(<ResetPasswordForm token={TOKEN} />);

    fireEvent.click(screen.getByRole("button", { name: "Pokaż nowe hasło" }));

    expect(typeOf(NEW_LABEL)).toBe("text");
    expect(typeOf(CONFIRM_LABEL)).toBe("password");
    expect(
      screen.getByRole("button", { name: "Ukryj nowe hasło" }),
    ).toBeDefined();
    expect(
      screen.getByRole("button", { name: "Pokaż powtórzone hasło" }),
    ).toBeDefined();
  });
});
