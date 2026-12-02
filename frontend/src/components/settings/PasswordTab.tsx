"use client";

import { useEffect, useRef } from "react";
import { Alert } from "@/components/ui/Alert";
import { FormInput } from "@/components/ui/FormInput";
import type { PasswordFormState } from "@/hooks/usePasswordForm";
import {
  NEW_PASSWORD_HINT,
  PASSWORD_CHANGED_MESSAGE,
} from "@/lib/password/passwordForm";
import { PASSWORD_MAX_LENGTH } from "@/lib/validation/registration";

type PasswordTabProps = {
  form: PasswordFormState;
  // Id of the <form>: the submit button sits in the dialog footer and points to it.
  formId: string;
};

export function PasswordTab({ form, formId }: PasswordTabProps) {
  const alertRef = useRef<HTMLDivElement>(null);
  const {
    values,
    errors,
    refs,
    submitError,
    isChanged,
    setField,
    handleSubmit,
  } = form;

  // Destructured on purpose: after ref={…}, react-hooks/refs reports every later refs.* read.
  const {
    currentPassword: currentPasswordRef,
    newPassword: newPasswordRef,
    newPasswordConfirmation: confirmationRef,
  } = refs;

  // After a failed request the focus moves to the message, as in ProfileTab.
  useEffect(() => {
    if (submitError !== null) {
      alertRef.current?.focus();
    }
  }, [submitError]);

  return (
    <div className="flex flex-col gap-4">
      {submitError !== null && (
        <Alert variant="error" ref={alertRef}>
          {submitError}
        </Alert>
      )}
      {isChanged && <Alert variant="success">{PASSWORD_CHANGED_MESSAGE}</Alert>}
      <form
        id={formId}
        noValidate
        onSubmit={handleSubmit}
        className="flex flex-col gap-3"
      >
        <p className="text-sm text-muted">Pola oznaczone * są wymagane.</p>
        <FormInput
          ref={currentPasswordRef}
          type="password"
          label="Obecne hasło *"
          name="currentPassword"
          autoComplete="current-password"
          maxLength={PASSWORD_MAX_LENGTH}
          value={values.currentPassword}
          onChange={(event) => setField("currentPassword", event.target.value)}
          error={errors.currentPassword}
        />
        <FormInput
          ref={newPasswordRef}
          type="password"
          label="Nowe hasło *"
          name="newPassword"
          autoComplete="new-password"
          maxLength={PASSWORD_MAX_LENGTH}
          value={values.newPassword}
          onChange={(event) => setField("newPassword", event.target.value)}
          hint={NEW_PASSWORD_HINT}
          error={errors.newPassword}
        />
        <FormInput
          ref={confirmationRef}
          type="password"
          label="Powtórz nowe hasło *"
          name="newPasswordConfirmation"
          autoComplete="new-password"
          maxLength={PASSWORD_MAX_LENGTH}
          value={values.newPasswordConfirmation}
          onChange={(event) =>
            setField("newPasswordConfirmation", event.target.value)
          }
          error={errors.newPasswordConfirmation}
        />
      </form>
    </div>
  );
}
