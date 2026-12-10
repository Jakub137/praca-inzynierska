import { useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { useFieldFocus } from "@/hooks/useFieldFocus";
import { confirmPasswordReset } from "@/lib/api/auth";
import { ApiError, getUserMessage } from "@/lib/api/errors";
import {
  findFirstInvalidResetField,
  findTokenErrorMessage,
  INITIAL_RESET_PASSWORD_VALUES,
  mapResetServerErrors,
  MISSING_TOKEN_MESSAGE,
  validateResetPassword,
  type ResetPasswordErrors,
  type ResetPasswordField,
  type ResetPasswordValues,
} from "@/lib/password/resetPasswordForm";

const HTTP_BAD_REQUEST = 400;

type ResetView =
  | { readonly kind: "form" }
  | { readonly kind: "success" }
  | { readonly kind: "invalid-link"; readonly message: string };

function withoutField(
  errors: ResetPasswordErrors,
  field: ResetPasswordField,
): ResetPasswordErrors {
  return Object.fromEntries(
    Object.entries(errors).filter(([key]) => key !== field),
  );
}

export function useResetPasswordForm(initialToken: string | null) {
  // The address bar is cleared right after the first render, so the token lives in state.
  const [token] = useState(initialToken);
  const [view, setView] = useState<ResetView>(() =>
    initialToken === null
      ? { kind: "invalid-link", message: MISSING_TOKEN_MESSAGE }
      : { kind: "form" },
  );
  const [values, setValues] = useState<ResetPasswordValues>(
    INITIAL_RESET_PASSWORD_VALUES,
  );
  const [serverErrors, setServerErrors] = useState<ResetPasswordErrors>({});
  const [formError, setFormError] = useState<string>();
  const [hasSubmitted, setHasSubmitted] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  // State updates are asynchronous, so a ref is what blocks a second request in the same tick.
  const isSubmittingRef = useRef(false);
  const { registerRef, focusField } = useFieldFocus<ResetPasswordField>();

  // Errors appear only after the first submit and then follow every change.
  const errors: ResetPasswordErrors = hasSubmitted
    ? { ...serverErrors, ...validateResetPassword(values) }
    : {};

  function handleChange(field: ResetPasswordField) {
    return (event: ChangeEvent<HTMLInputElement>) => {
      const { value } = event.target;
      setValues((current) => ({ ...current, [field]: value }));
      setServerErrors((current) => withoutField(current, field));
    };
  }

  function showSubmitError(error: unknown) {
    if (error instanceof ApiError && error.status === HTTP_BAD_REQUEST) {
      const fieldErrors = error.problem?.fieldErrors;
      const tokenMessage = findTokenErrorMessage(fieldErrors);
      if (tokenMessage !== undefined) {
        setView({ kind: "invalid-link", message: tokenMessage });
        return;
      }
      const mapped = mapResetServerErrors(fieldErrors);
      const field = findFirstInvalidResetField(mapped);
      if (field) {
        setServerErrors(mapped);
        focusField(field);
        return;
      }
    }
    setFormError(getUserMessage(error));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSubmittingRef.current || token === null) {
      return;
    }
    setHasSubmitted(true);
    setFormError(undefined);
    setServerErrors({});

    const invalidField = findFirstInvalidResetField(
      validateResetPassword(values),
    );
    if (invalidField) {
      focusField(invalidField);
      return;
    }

    isSubmittingRef.current = true;
    setIsSubmitting(true);
    try {
      await confirmPasswordReset(token, values.newPassword);
      // The typed passwords must not stay in memory once they are used.
      setValues(INITIAL_RESET_PASSWORD_VALUES);
      setView({ kind: "success" });
    } catch (error) {
      showSubmitError(error);
    } finally {
      isSubmittingRef.current = false;
      setIsSubmitting(false);
    }
  }

  return {
    values,
    errors,
    formError,
    isSubmitting,
    view,
    registerRef,
    handleChange,
    handleSubmit,
  };
}
