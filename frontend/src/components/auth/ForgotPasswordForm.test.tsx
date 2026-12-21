import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ForgotPasswordForm } from "@/components/auth/ForgotPasswordForm";
import {
  ApiError,
  NETWORK_ERROR_MESSAGE,
  NetworkError,
} from "@/lib/api/errors";
import { expectNoAxeViolations } from "@/test-utils/axe";

const { requestPasswordResetMock } = vi.hoisted(() => ({
  requestPasswordResetMock: vi.fn(),
}));

vi.mock("@/lib/api/auth", () => ({
  requestPasswordReset: requestPasswordResetMock,
}));

const EMAIL_LABEL = "Adres e-mail";
const SUBMIT_LABEL = "Wyślij link do resetu";
const SENT_MESSAGE =
  "Jeżeli podany adres e-mail znajduje się w naszej bazie, wysłano link do resetowania hasła.";
const SENT_HEADING = "Sprawdź skrzynkę e-mail";

function fillEmail(value: string) {
  fireEvent.change(screen.getByLabelText(EMAIL_LABEL), { target: { value } });
}

function clickSubmit() {
  fireEvent.click(screen.getByRole("button", { name: SUBMIT_LABEL }));
}

describe("ForgotPasswordForm", () => {
  it("has no axe violations, also with a field error", async () => {
    render(<ForgotPasswordForm />);
    await expectNoAxeViolations();

    clickSubmit();

    await expectNoAxeViolations();
  });

  beforeEach(() => {
    requestPasswordResetMock.mockReset();
  });

  it("renders the heading, the e-mail field, the button and the way back", () => {
    render(<ForgotPasswordForm />);

    expect(
      screen.getByRole("heading", { level: 1, name: "Nie pamiętasz hasła?" }),
    ).toBeDefined();
    expect(screen.getByLabelText(EMAIL_LABEL)).toBeDefined();
    expect(screen.getByRole("button", { name: SUBMIT_LABEL })).toBeDefined();
    expect(
      screen
        .getByRole("link", { name: "← Powrót do logowania" })
        .getAttribute("href"),
    ).toBe("/login");
  });

  it("posts the form natively, so an early submit keeps the e-mail out of the URL", () => {
    render(<ForgotPasswordForm />);

    const form = document.querySelector("form") as HTMLFormElement;
    expect(form.getAttribute("method")).toBe("post");
    expect(fireEvent.submit(form)).toBe(false);
  });

  it("asks for the e-mail, focuses the field and does not call the API", async () => {
    render(<ForgotPasswordForm />);

    clickSubmit();

    expect(screen.getByText("Adres e-mail jest wymagany")).toBeDefined();
    expect(requestPasswordResetMock).not.toHaveBeenCalled();
    await waitFor(() =>
      expect(document.activeElement).toBe(screen.getByLabelText(EMAIL_LABEL)),
    );
  });

  it("explains how to fix a malformed e-mail", () => {
    render(<ForgotPasswordForm />);
    fillEmail("nie-email");

    clickSubmit();

    expect(
      screen.getByText("Podaj poprawny adres e-mail, np. jan@example.com"),
    ).toBeDefined();
    expect(requestPasswordResetMock).not.toHaveBeenCalled();
  });

  it("sends the trimmed address and shows the generic message", async () => {
    requestPasswordResetMock.mockResolvedValue({ message: SENT_MESSAGE });
    render(<ForgotPasswordForm />);
    fillEmail("  jan@example.com  ");

    clickSubmit();

    const heading = await screen.findByRole("heading", {
      level: 1,
      name: SENT_HEADING,
    });
    expect(requestPasswordResetMock).toHaveBeenCalledWith("jan@example.com");
    expect(screen.getByText(SENT_MESSAGE)).toBeDefined();
    expect(screen.queryByLabelText(EMAIL_LABEL)).toBeNull();
    expect(
      screen
        .getByRole("link", { name: "Wróć do logowania" })
        .getAttribute("href"),
    ).toBe("/login");
    await waitFor(() => expect(document.activeElement).toBe(heading));
  });

  it.each(["jan@example.com", "nie-istnieje@example.com"])(
    "shows the same message for %s",
    async (address) => {
      requestPasswordResetMock.mockResolvedValue({ message: SENT_MESSAGE });
      render(<ForgotPasswordForm />);
      fillEmail(address);

      clickSubmit();

      await screen.findByRole("heading", { level: 1, name: SENT_HEADING });
      expect(screen.getByText(SENT_MESSAGE)).toBeDefined();
      expect(screen.queryByText(address)).toBeNull();
    },
  );

  it("disables the button and shows progress while the request runs", async () => {
    requestPasswordResetMock.mockReturnValue(new Promise(() => undefined));
    render(<ForgotPasswordForm />);
    fillEmail("jan@example.com");

    clickSubmit();

    const button = await screen.findByRole("button", { name: "Wysyłanie…" });
    expect(button.hasAttribute("disabled")).toBe(true);
    fireEvent.click(button);
    expect(requestPasswordResetMock).toHaveBeenCalledTimes(1);
  });

  it("keeps the form and shows the network error", async () => {
    requestPasswordResetMock.mockRejectedValue(new NetworkError());
    render(<ForgotPasswordForm />);
    fillEmail("jan@example.com");

    clickSubmit();

    expect(await screen.findByText(NETWORK_ERROR_MESSAGE)).toBeDefined();
    expect(screen.queryByText(SENT_MESSAGE)).toBeNull();
    expect(screen.getByLabelText<HTMLInputElement>(EMAIL_LABEL).value).toBe(
      "jan@example.com",
    );
  });

  it("shows a 400 reported on the e-mail field under the field", async () => {
    const message = "Podaj poprawny adres e-mail, np. jan@example.com";
    requestPasswordResetMock.mockRejectedValue(
      new ApiError(400, {
        status: 400,
        fieldErrors: [{ field: "email", message }],
      }),
    );
    render(<ForgotPasswordForm />);
    fillEmail("a@b");

    clickSubmit();

    expect(await screen.findByText(message)).toBeDefined();
    expect(screen.queryByText(SENT_MESSAGE)).toBeNull();
    expect(
      screen.getByLabelText(EMAIL_LABEL).getAttribute("aria-invalid"),
    ).toBe("true");
  });
});
