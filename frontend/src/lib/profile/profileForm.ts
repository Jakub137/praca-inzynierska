import {
  type FieldMessages,
  type FormParseResult,
  pickFieldErrors,
} from "@/lib/forms/fieldErrors";
import { parseCurrency } from "@/lib/transactions/transactionForm";
import { NAME_MAX_LENGTH } from "@/lib/validation/registration";
import type {
  AuthUserResponse,
  FieldError,
  UpdateProfileRequest,
} from "@/types/api";

// Copied 1:1 from the annotations of UpdateProfileCommand (@NotBlank, @Size, @NotNull).
const FIRST_NAME_REQUIRED_MESSAGE = "Imię jest wymagane";
const FIRST_NAME_TOO_LONG_MESSAGE = `Imię może mieć maksymalnie ${NAME_MAX_LENGTH} znaków`;
const LAST_NAME_REQUIRED_MESSAGE = "Nazwisko jest wymagane";
const LAST_NAME_TOO_LONG_MESSAGE = `Nazwisko może mieć maksymalnie ${NAME_MAX_LENGTH} znaków`;
const CURRENCY_REQUIRED_MESSAGE = "Waluta domyślna jest wymagana";

// Order of the fields in the form: the first invalid one gets the focus.
export const PROFILE_FORM_FIELDS = [
  "firstName",
  "lastName",
  "defaultCurrency",
] as const;

export type ProfileFormField = (typeof PROFILE_FORM_FIELDS)[number];

export type ProfileFormValues = {
  readonly [Field in ProfileFormField]: string;
};

export type ProfileFormErrors = FieldMessages<ProfileFormField>;

export type ProfileFormResult = FormParseResult<
  ProfileFormField,
  UpdateProfileRequest
>;

export function toProfileFormValues(user: AuthUserResponse): ProfileFormValues {
  return {
    firstName: user.firstName,
    lastName: user.lastName,
    defaultCurrency: user.defaultCurrency,
  };
}

function validateName(
  raw: string,
  requiredMessage: string,
  tooLongMessage: string,
): string | null {
  const length = raw.trim().length;
  if (length === 0) {
    return requiredMessage;
  }
  if (length > NAME_MAX_LENGTH) {
    return tooLongMessage;
  }
  return null;
}

export function parseProfileForm(values: ProfileFormValues): ProfileFormResult {
  const firstName = validateName(
    values.firstName,
    FIRST_NAME_REQUIRED_MESSAGE,
    FIRST_NAME_TOO_LONG_MESSAGE,
  );
  const lastName = validateName(
    values.lastName,
    LAST_NAME_REQUIRED_MESSAGE,
    LAST_NAME_TOO_LONG_MESSAGE,
  );
  const defaultCurrency = parseCurrency(values.defaultCurrency);
  if (firstName !== null || lastName !== null || defaultCurrency === null) {
    return {
      status: "invalid",
      errors: {
        ...(firstName !== null && { firstName }),
        ...(lastName !== null && { lastName }),
        ...(defaultCurrency === null && {
          defaultCurrency: CURRENCY_REQUIRED_MESSAGE,
        }),
      },
    };
  }
  return {
    status: "valid",
    request: {
      firstName: values.firstName.trim(),
      lastName: values.lastName.trim(),
      defaultCurrency,
    },
  };
}

export function mapProfileServerErrors(
  fieldErrors: readonly FieldError[] | undefined,
): ProfileFormErrors {
  return pickFieldErrors(PROFILE_FORM_FIELDS, fieldErrors);
}
