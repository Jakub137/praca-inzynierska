import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import ForgotPasswordPage, {
  metadata,
} from "@/app/(auth)/forgot-password/page";

describe("ForgotPasswordPage", () => {
  it("sets the page title", () => {
    expect(metadata.title).toBe("Nie pamiętasz hasła");
  });

  it("renders the logo name, the heading and the e-mail field", () => {
    render(<ForgotPasswordPage />);

    expect(screen.getByText("Saldo")).toBeDefined();
    expect(
      screen.getByRole("heading", { level: 1, name: "Nie pamiętasz hasła?" }),
    ).toBeDefined();
    expect(screen.getByLabelText("Adres e-mail")).toBeDefined();
  });
});
