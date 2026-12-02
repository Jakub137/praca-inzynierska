import { describe, expect, it } from "vitest";
import {
  INITIAL_PASSWORD_FORM_VALUES,
  mapPasswordServerErrors,
  parsePasswordForm,
  type PasswordFormValues,
} from "@/lib/password/passwordForm";
import { PASSWORD_TOO_MANY_BYTES_MESSAGE } from "@/lib/validation/registration";

const VALID: PasswordFormValues = {
  currentPassword: "Stare1!haslo",
  newPassword: "Nowe2@haslo",
  newPasswordConfirmation: "Nowe2@haslo",
};
const LENGTH_MESSAGE = "Hasło musi mieć od 8 do 64 znaków";
const DIGIT_MESSAGE = "Hasło musi zawierać co najmniej jedną cyfrę";
const UPPERCASE_MESSAGE = "Hasło musi zawierać co najmniej jedną wielką literę";
const SPECIAL_MESSAGE = "Hasło musi zawierać co najmniej jeden znak specjalny";
const MISMATCH_MESSAGE =
  "Hasła nie są takie same. Wpisz to samo hasło w obu polach.";

function parseWith(overrides: Partial<PasswordFormValues>) {
  return parsePasswordForm({ ...VALID, ...overrides });
}

describe("parsePasswordForm", () => {
  it("returns the request with the passwords exactly as typed", () => {
    const result = parseWith({
      currentPassword: " Stare1!haslo ",
      newPassword: " Nowe2@haslo ",
      newPasswordConfirmation: " Nowe2@haslo ",
    });

    expect(result).toEqual({
      status: "valid",
      request: {
        currentPassword: " Stare1!haslo ",
        newPassword: " Nowe2@haslo ",
      },
    });
  });

  it("requires all three fields", () => {
    const result = parsePasswordForm(INITIAL_PASSWORD_FORM_VALUES);

    expect(result).toEqual({
      status: "invalid",
      errors: {
        currentPassword: "Obecne hasło jest wymagane",
        newPassword: "Nowe hasło jest wymagane",
        newPasswordConfirmation:
          "Powtórz nowe hasło, aby upewnić się, że nie ma w nim literówki",
      },
    });
  });

  it("treats a blank current password as missing", () => {
    const result = parseWith({ currentPassword: "   " });

    expect(result).toEqual({
      status: "invalid",
      errors: { currentPassword: "Obecne hasło jest wymagane" },
    });
  });

  it("accepts a current password that does not follow the strength rules", () => {
    const result = parseWith({ currentPassword: "abc" });

    expect(result.status).toBe("valid");
  });

  it("rejects a current password over the BCrypt byte limit", () => {
    const result = parseWith({ currentPassword: "ą".repeat(37) });

    expect(result).toEqual({
      status: "invalid",
      errors: { currentPassword: PASSWORD_TOO_MANY_BYTES_MESSAGE },
    });
  });

  it.each([
    ["Abc1!", LENGTH_MESSAGE],
    ["Abcdefgh!", DIGIT_MESSAGE],
    ["abcdefg1!", UPPERCASE_MESSAGE],
    ["Abcdefg12", SPECIAL_MESSAGE],
  ])(
    "rejects the new password %s with the matching message",
    (password, message) => {
      const result = parseWith({
        newPassword: password,
        newPasswordConfirmation: password,
      });

      expect(result).toEqual({
        status: "invalid",
        errors: { newPassword: message },
      });
    },
  );

  it("rejects a repeated password that differs from the new one", () => {
    const result = parseWith({ newPasswordConfirmation: "Nowe2@hasla" });

    expect(result).toEqual({
      status: "invalid",
      errors: { newPasswordConfirmation: MISMATCH_MESSAGE },
    });
  });
});

describe("mapPasswordServerErrors", () => {
  it("takes the first message of each of the two password fields and ignores other fields", () => {
    const errors = mapPasswordServerErrors([
      { field: "newPassword", message: "A" },
      { field: "newPassword", message: "B" },
      { field: "currentPassword", message: "C" },
      { field: "other", message: "D" },
    ]);

    expect(errors).toEqual({ currentPassword: "C", newPassword: "A" });
  });

  it("returns no messages when there are no field errors", () => {
    expect(mapPasswordServerErrors(undefined)).toEqual({});
  });
});
