import {
  type FieldMessages,
  type FormParseResult,
  pickFieldErrors,
} from "@/lib/forms/fieldErrors";
import {
  PASSWORD_MAX_BYTES,
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  PASSWORD_TOO_MANY_BYTES_MESSAGE,
  validatePassword,
} from "@/lib/validation/registration";
import type { ChangePasswordRequest, FieldError } from "@/types/api";

export const PASSWORD_CHANGED_MESSAGE = "Hasło zostało zmienione";
export const NEW_PASSWORD_HINT = `Od ${PASSWORD_MIN_LENGTH} do ${PASSWORD_MAX_LENGTH} znaków, w tym co najmniej jedna cyfra, wielka litera i znak specjalny.`;

// The first two copied 1:1 from ChangePasswordCommand (@NotBlank); the strength rules come from validatePassword.
const CURRENT_REQUIRED_MESSAGE = "Obecne hasło jest wymagane";
const NEW_REQUIRED_MESSAGE = "Nowe hasło jest wymagane";
const CONFIRMATION_REQUIRED_MESSAGE =
  "Powtórz nowe hasło, aby upewnić się, że nie ma w nim literówki";
const CONFIRMATION_MISMATCH_MESSAGE =
  "Hasła nie są takie same. Wpisz to samo hasło w obu polach.";

// Order of the fields in the form: the first invalid one gets the focus.
export const PASSWORD_FORM_FIELDS = [
  "currentPassword",
  "newPassword",
  "newPasswordConfirmation",
] as const;

export type PasswordFormField = (typeof PASSWORD_FORM_FIELDS)[number];

export type PasswordFormValues = {
  readonly [Field in PasswordFormField]: string;
};

export type PasswordFormErrors = FieldMessages<PasswordFormField>;

export type PasswordFormResult = FormParseResult<
  PasswordFormField,
  ChangePasswordRequest
>;

export const INITIAL_PASSWORD_FORM_VALUES: PasswordFormValues = {
  currentPassword: "",
  newPassword: "",
  newPasswordConfirmation: "",
};

// No strength rules: this is a check of the existing password, limited only like at login.
function validateCurrentPassword(value: string): string | null {
  if (value.trim().length === 0) {
    return CURRENT_REQUIRED_MESSAGE;
  }
  if (new TextEncoder().encode(value).length > PASSWORD_MAX_BYTES) {
    return PASSWORD_TOO_MANY_BYTES_MESSAGE;
  }
  return null;
}

export function validateNewPassword(value: string): string | null {
  if (value.trim().length === 0) {
    return NEW_REQUIRED_MESSAGE;
  }
  return validatePassword(value) ?? null;
}

export function validateConfirmation(
  confirmation: string,
  newPassword: string,
): string | null {
  if (confirmation.length === 0) {
    return CONFIRMATION_REQUIRED_MESSAGE;
  }
  return confirmation === newPassword ? null : CONFIRMATION_MISMATCH_MESSAGE;
}

// Passwords are never trimmed: spaces are part of the password, as at registration and login.
export function parsePasswordForm(
  values: PasswordFormValues,
): PasswordFormResult {
  const currentPassword = validateCurrentPassword(values.currentPassword);
  const newPassword = validateNewPassword(values.newPassword);
  const confirmation = validateConfirmation(
    values.newPasswordConfirmation,
    values.newPassword,
  );
  if (
    currentPassword !== null ||
    newPassword !== null ||
    confirmation !== null
  ) {
    return {
      status: "invalid",
      errors: {
        ...(currentPassword !== null && { currentPassword }),
        ...(newPassword !== null && { newPassword }),
        ...(confirmation !== null && {
          newPasswordConfirmation: confirmation,
        }),
      },
    };
  }
  return {
    status: "valid",
    request: {
      currentPassword: values.currentPassword,
      newPassword: values.newPassword,
    },
  };
}

// The repeated password is checked only here: the backend does not know it.
export function mapPasswordServerErrors(
  fieldErrors: readonly FieldError[] | undefined,
): PasswordFormErrors {
  return pickFieldErrors(PASSWORD_FORM_FIELDS, fieldErrors);
}
