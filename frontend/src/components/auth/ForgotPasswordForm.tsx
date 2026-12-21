"use client";

import Link from "next/link";
import { AuthStatusView } from "@/components/auth/AuthStatusView";
import { Alert } from "@/components/ui/Alert";
import { FormInput } from "@/components/ui/FormInput";
import { useForgotPasswordForm } from "@/hooks/useForgotPasswordForm";
import { LOGIN_PATH } from "@/lib/auth/constants";
import { AUTH_SUBMIT_BUTTON, AUTH_TEXT_LINK } from "@/lib/buttonStyles";
import { EMAIL_MAX_LENGTH } from "@/lib/validation/registration";

// The same text for every address, so the page never tells whether an account exists.
const SENT_MESSAGE =
  "Jeżeli podany adres e-mail znajduje się w naszej bazie, wysłano link do resetowania hasła.";

export function ForgotPasswordForm() {
  const {
    email,
    emailError,
    formError,
    isSubmitting,
    isSent,
    registerRef,
    handleEmailChange,
    handleSubmit,
  } = useForgotPasswordForm();

  if (isSent) {
    return (
      <AuthStatusView
        tone="success"
        title="Sprawdź skrzynkę e-mail"
        description={SENT_MESSAGE}
        actionHref={LOGIN_PATH}
        actionLabel="Wróć do logowania"
      />
    );
  }

  return (
    <>
      <h1 className="mt-8 text-3xl font-semibold text-ink">
        Nie pamiętasz hasła?
      </h1>
      <p className="mt-2 text-muted">
        Podaj adres e-mail powiązany z kontem. Wyślemy Ci link do ustawienia
        nowego hasła.
      </p>
      <form onSubmit={handleSubmit} method="post" noValidate className="mt-6">
        <FormInput
          label="Adres e-mail"
          type="email"
          name="email"
          autoComplete="email"
          maxLength={EMAIL_MAX_LENGTH}
          value={email}
          onChange={handleEmailChange}
          error={emailError}
          ref={registerRef("email")}
        />
        {formError && (
          <div className="mt-4">
            <Alert variant="error">{formError}</Alert>
          </div>
        )}
        <button
          type="submit"
          disabled={isSubmitting}
          className={`mt-4 ${AUTH_SUBMIT_BUTTON}`}
        >
          {isSubmitting ? "Wysyłanie…" : "Wyślij link do resetu"}
        </button>
        <p className="mt-6 text-center text-sm">
          <Link href={LOGIN_PATH} className={AUTH_TEXT_LINK}>
            ← Powrót do logowania
          </Link>
        </p>
      </form>
    </>
  );
}
