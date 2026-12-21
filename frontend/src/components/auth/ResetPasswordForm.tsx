"use client";

import Link from "next/link";
import { useEffect } from "react";
import { AuthStatusView } from "@/components/auth/AuthStatusView";
import { Alert } from "@/components/ui/Alert";
import { FormInput } from "@/components/ui/FormInput";
import { useResetPasswordForm } from "@/hooks/useResetPasswordForm";
import {
  FORGOT_PASSWORD_PATH,
  LOGIN_PATH,
  RESET_PASSWORD_PATH,
} from "@/lib/auth/constants";
import { AUTH_SUBMIT_BUTTON, AUTH_TEXT_LINK } from "@/lib/buttonStyles";
import { NEW_PASSWORD_HINT } from "@/lib/password/passwordForm";
import { PASSWORD_MAX_LENGTH } from "@/lib/validation/registration";

type ResetPasswordFormProps = {
  token: string | null;
};

export function ResetPasswordForm({ token }: ResetPasswordFormProps) {
  const {
    values,
    errors,
    formError,
    isSubmitting,
    view,
    registerRef,
    handleChange,
    handleSubmit,
  } = useResetPasswordForm(token);

  // The token must not stay in the address bar: it could leak through the Referer header or the history.
  useEffect(() => {
    window.history.replaceState(null, "", RESET_PASSWORD_PATH);
  }, []);

  if (view.kind === "success") {
    return (
      <AuthStatusView
        tone="success"
        title="Hasło zostało zmienione"
        description="Zaloguj się nowym hasłem."
        actionHref={LOGIN_PATH}
        actionLabel="Przejdź do logowania"
      />
    );
  }

  if (view.kind === "invalid-link") {
    return (
      <AuthStatusView
        tone="error"
        title="Link do resetu hasła nie działa"
        description={view.message}
        actionHref={FORGOT_PASSWORD_PATH}
        actionLabel="Poproś o nowy link"
      />
    );
  }

  return (
    <>
      <h1 className="mt-8 text-3xl font-semibold text-ink">Ustaw nowe hasło</h1>
      <p className="mt-2 text-muted">Wpisz nowe hasło do swojego konta.</p>
      <form onSubmit={handleSubmit} method="post" noValidate className="mt-6">
        <div className="space-y-2">
          <FormInput
            label="Nowe hasło"
            type="password"
            name="newPassword"
            autoComplete="new-password"
            maxLength={PASSWORD_MAX_LENGTH}
            hint={NEW_PASSWORD_HINT}
            showPasswordLabel="Pokaż nowe hasło"
            hidePasswordLabel="Ukryj nowe hasło"
            value={values.newPassword}
            onChange={handleChange("newPassword")}
            error={errors.newPassword}
            ref={registerRef("newPassword")}
          />
          <FormInput
            label="Powtórz nowe hasło"
            type="password"
            name="newPasswordConfirmation"
            autoComplete="new-password"
            maxLength={PASSWORD_MAX_LENGTH}
            showPasswordLabel="Pokaż powtórzone hasło"
            hidePasswordLabel="Ukryj powtórzone hasło"
            value={values.newPasswordConfirmation}
            onChange={handleChange("newPasswordConfirmation")}
            error={errors.newPasswordConfirmation}
            ref={registerRef("newPasswordConfirmation")}
          />
        </div>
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
          {isSubmitting ? "Zapisywanie…" : "Zmień hasło"}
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
