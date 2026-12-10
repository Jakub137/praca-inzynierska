import { useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { useFieldFocus } from "@/hooks/useFieldFocus";
import { requestPasswordReset } from "@/lib/api/auth";
import { ApiError, getUserMessage } from "@/lib/api/errors";
import { pickFieldErrors } from "@/lib/forms/fieldErrors";
import { validateEmail } from "@/lib/validation/registration";

const EMAIL_FIELDS = ["email"] as const;

export function useForgotPasswordForm() {
  const [email, setEmail] = useState("");
  const [serverError, setServerError] = useState<string>();
  const [formError, setFormError] = useState<string>();
  const [hasSubmitted, setHasSubmitted] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isSent, setIsSent] = useState(false);
  // State updates are asynchronous, so a ref is what blocks a second request in the same tick.
  const isSubmittingRef = useRef(false);
  const { registerRef, focusField } = useFieldFocus<"email">();

  // The error appears only after the first submit and then follows every change.
  const currentError = validateEmail(email) ?? serverError;
  const emailError = hasSubmitted ? currentError : undefined;

  function handleEmailChange(event: ChangeEvent<HTMLInputElement>) {
    setEmail(event.target.value);
    setServerError(undefined);
  }

  function showSubmitError(error: unknown) {
    if (error instanceof ApiError) {
      const { email: message } = pickFieldErrors(
        EMAIL_FIELDS,
        error.problem?.fieldErrors,
      );
      if (message !== undefined) {
        setServerError(message);
        focusField("email");
        return;
      }
    }
    setFormError(getUserMessage(error));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (isSubmittingRef.current) {
      return;
    }
    setHasSubmitted(true);
    setFormError(undefined);
    setServerError(undefined);

    if (validateEmail(email) !== undefined) {
      focusField("email");
      return;
    }

    isSubmittingRef.current = true;
    setIsSubmitting(true);
    try {
      await requestPasswordReset(email.trim());
      setIsSent(true);
    } catch (error) {
      showSubmitError(error);
    } finally {
      isSubmittingRef.current = false;
      setIsSubmitting(false);
    }
  }

  return {
    email,
    emailError,
    formError,
    isSubmitting,
    isSent,
    registerRef,
    handleEmailChange,
    handleSubmit,
  };
}
