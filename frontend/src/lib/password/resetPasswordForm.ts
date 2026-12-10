import { type FieldMessages, pickFieldErrors } from "@/lib/forms/fieldErrors";
import {
  validateConfirmation,
  validateNewPassword,
} from "@/lib/password/passwordForm";
import type { FieldError } from "@/types/api";

export const MISSING_TOKEN_MESSAGE =
  "Link do resetu hasła jest niepełny albo został już użyty. Poproś o nowy link.";

const TOKEN_FIELD = "token";

// Order of the fields in the form: the first invalid one gets the focus.
export const RESET_PASSWORD_FIELDS = [
  "newPassword",
  "newPasswordConfirmation",
] as const;

export type ResetPasswordField = (typeof RESET_PASSWORD_FIELDS)[number];

export type ResetPasswordValues = {
  readonly [Field in ResetPasswordField]: string;
};

export type ResetPasswordErrors = FieldMessages<ResetPasswordField>;

export const INITIAL_RESET_PASSWORD_VALUES: ResetPasswordValues = {
  newPassword: "",
  newPasswordConfirmation: "",
};

// The address carries one token; an empty or repeated parameter is no token at all.
export function readResetToken(
  value: string | string[] | undefined,
): string | null {
  if (typeof value !== "string") {
    return null;
  }
  const token = value.trim();
  return token.length === 0 ? null : token;
}

// Passwords are never trimmed: spaces are part of the password, as at registration and login.
export function validateResetPassword(
  values: ResetPasswordValues,
): ResetPasswordErrors {
  const newPassword = validateNewPassword(values.newPassword);
  const confirmation = validateConfirmation(
    values.newPasswordConfirmation,
    values.newPassword,
  );
  return {
    ...(newPassword !== null && { newPassword }),
    ...(confirmation !== null && { newPasswordConfirmation: confirmation }),
  };
}

export function findFirstInvalidResetField(
  errors: ResetPasswordErrors,
): ResetPasswordField | undefined {
  return RESET_PASSWORD_FIELDS.find((field) => errors[field] !== undefined);
}

// The repeated password is checked only here: the backend does not know it.
export function mapResetServerErrors(
  fieldErrors: readonly FieldError[] | undefined,
): ResetPasswordErrors {
  return pickFieldErrors(RESET_PASSWORD_FIELDS, fieldErrors);
}

// A bad, expired or used token is reported on the "token" field, not on a form field.
export function findTokenErrorMessage(
  fieldErrors: readonly FieldError[] | undefined,
): string | undefined {
  return fieldErrors?.find((error) => error.field === TOKEN_FIELD)?.message;
}
