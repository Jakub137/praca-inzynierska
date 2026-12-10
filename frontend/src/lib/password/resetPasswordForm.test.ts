import { describe, expect, it } from "vitest";
import {
  findFirstInvalidResetField,
  findTokenErrorMessage,
  mapResetServerErrors,
  readResetToken,
  validateResetPassword,
} from "@/lib/password/resetPasswordForm";

const PASSWORD = "Nowe!Haslo1";

describe("readResetToken", () => {
  it("returns the trimmed token", () => {
    expect(readResetToken(" abc123 ")).toBe("abc123");
  });

  it("returns null when the parameter is missing", () => {
    expect(readResetToken(undefined)).toBeNull();
  });

  it.each(["", "   "])("returns null for the blank value %j", (value) => {
    expect(readResetToken(value)).toBeNull();
  });

  it("returns null for a repeated parameter", () => {
    expect(readResetToken(["a", "b"])).toBeNull();
  });
});

describe("validateResetPassword", () => {
  it("accepts a strong password repeated correctly", () => {
    expect(
      validateResetPassword({
        newPassword: PASSWORD,
        newPasswordConfirmation: PASSWORD,
      }),
    ).toEqual({});
  });

  it("rejects a blank new password", () => {
    expect(
      validateResetPassword({
        newPassword: "   ",
        newPasswordConfirmation: "   ",
      }).newPassword,
    ).toBe("Nowe hasło jest wymagane");
  });

  it("rejects a weak new password with the registration rule", () => {
    const errors = validateResetPassword({
      newPassword: "abc",
      newPasswordConfirmation: "abc",
    });

    expect(errors.newPassword).toBe("Hasło musi mieć od 8 do 64 znaków");
    expect(errors.newPasswordConfirmation).toBeUndefined();
  });

  it("rejects a confirmation that differs from the password", () => {
    const errors = validateResetPassword({
      newPassword: PASSWORD,
      newPasswordConfirmation: "Inne!Haslo2",
    });

    expect(errors.newPassword).toBeUndefined();
    expect(errors.newPasswordConfirmation).toBe(
      "Hasła nie są takie same. Wpisz to samo hasło w obu polach.",
    );
  });

  it("asks for the confirmation when it is empty", () => {
    expect(
      validateResetPassword({
        newPassword: PASSWORD,
        newPasswordConfirmation: "",
      }).newPasswordConfirmation,
    ).toBe("Powtórz nowe hasło, aby upewnić się, że nie ma w nim literówki");
  });
});

describe("findFirstInvalidResetField", () => {
  it("returns the new password first when both fields are invalid", () => {
    expect(
      findFirstInvalidResetField({
        newPassword: "a",
        newPasswordConfirmation: "b",
      }),
    ).toBe("newPassword");
  });

  it("returns the confirmation when only it is invalid", () => {
    expect(findFirstInvalidResetField({ newPasswordConfirmation: "b" })).toBe(
      "newPasswordConfirmation",
    );
  });

  it("returns undefined when there are no errors", () => {
    expect(findFirstInvalidResetField({})).toBeUndefined();
  });
});

describe("mapResetServerErrors", () => {
  it("keeps the new password message and drops other fields", () => {
    expect(
      mapResetServerErrors([
        { field: "newPassword", message: "Hasło jest zbyt słabe" },
        { field: "token", message: "Link nie działa" },
      ]),
    ).toEqual({ newPassword: "Hasło jest zbyt słabe" });
  });
});

describe("findTokenErrorMessage", () => {
  it("returns the message reported on the token field", () => {
    expect(
      findTokenErrorMessage([
        { field: "newPassword", message: "Hasło jest zbyt słabe" },
        { field: "token", message: "Link nie działa" },
      ]),
    ).toBe("Link nie działa");
  });

  it("returns undefined when no error is on the token field", () => {
    expect(
      findTokenErrorMessage([{ field: "newPassword", message: "Błąd" }]),
    ).toBeUndefined();
  });

  it("returns undefined when the response has no field errors", () => {
    expect(findTokenErrorMessage(undefined)).toBeUndefined();
  });
});
