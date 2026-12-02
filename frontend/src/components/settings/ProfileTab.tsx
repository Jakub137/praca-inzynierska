"use client";

import { useEffect, useId, useRef } from "react";
import { LockIcon } from "@/components/icons/LockIcon";
import { Alert } from "@/components/ui/Alert";
import { FormInput } from "@/components/ui/FormInput";
import { SelectField } from "@/components/ui/SelectField";
import type { ProfileFormState } from "@/hooks/useProfileForm";
import { FOCUS_RING } from "@/lib/focusRing";
import { getInitials } from "@/lib/format/userName";
import { CURRENCY_OPTIONS } from "@/lib/transactions/transactionForm";
import { NAME_MAX_LENGTH } from "@/lib/validation/registration";
import type { AuthUserResponse } from "@/types/api";

const EMAIL_HINT =
  "Adres e-mail jest loginem do konta, więc nie można go zmienić.";

type ProfileTabProps = {
  // The saved user: the initials shown as the profile photo and the read-only e-mail.
  user: AuthUserResponse;
  form: ProfileFormState;
  // Id of the <form>: the submit button sits in the dialog footer and points to it.
  formId: string;
};

export function ProfileTab({ user, form, formId }: ProfileTabProps) {
  const currencyId = useId();
  const emailId = useId();
  const emailHintId = `${emailId}-hint`;
  const alertRef = useRef<HTMLDivElement>(null);
  const { values, errors, refs, submitError, setField, handleSubmit } = form;

  // Destructured on purpose: after ref={…}, react-hooks/refs reports every later refs.* read.
  const {
    firstName: firstNameRef,
    lastName: lastNameRef,
    defaultCurrency: currencyRef,
  } = refs;

  // After a failed request the focus moves to the message, as in FormDialogFrame.
  useEffect(() => {
    if (submitError !== null) {
      alertRef.current?.focus();
    }
  }, [submitError]);

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center gap-4">
        <span
          aria-hidden="true"
          className="flex size-16 shrink-0 items-center justify-center rounded-full bg-brand/10 text-xl font-semibold text-ink"
        >
          {getInitials(user.firstName, user.lastName)}
        </span>
        <div>
          <p className="text-sm font-medium text-ink">Zdjęcie profilu</p>
          <p className="text-sm text-muted">
            Na razie pokazujemy Twoje inicjały.
          </p>
        </div>
      </div>
      {submitError !== null && (
        <Alert variant="error" ref={alertRef}>
          {submitError}
        </Alert>
      )}
      <form
        id={formId}
        noValidate
        onSubmit={handleSubmit}
        className="flex flex-col gap-3"
      >
        <p className="text-sm text-muted">Pola oznaczone * są wymagane.</p>
        <FormInput
          ref={firstNameRef}
          label="Imię *"
          name="firstName"
          autoComplete="given-name"
          maxLength={NAME_MAX_LENGTH}
          value={values.firstName}
          onChange={(event) => setField("firstName", event.target.value)}
          error={errors.firstName}
        />
        <FormInput
          ref={lastNameRef}
          label="Nazwisko *"
          name="lastName"
          autoComplete="family-name"
          maxLength={NAME_MAX_LENGTH}
          value={values.lastName}
          onChange={(event) => setField("lastName", event.target.value)}
          error={errors.lastName}
        />
        <div>
          <label
            htmlFor={emailId}
            className="block text-sm font-medium text-ink"
          >
            E-mail
          </label>
          <div className="relative mt-1">
            <input
              id={emailId}
              type="email"
              readOnly
              value={user.email}
              aria-describedby={emailHintId}
              className={`h-11 w-full rounded-lg border border-input-border bg-slate-50 pr-11 pl-3 text-base text-muted ${FOCUS_RING}`}
            />
            <LockIcon className="pointer-events-none absolute top-1/2 right-3 size-5 -translate-y-1/2 text-muted" />
          </div>
          <p id={emailHintId} className="mt-1 text-sm text-muted">
            {EMAIL_HINT}
          </p>
        </div>
        <SelectField
          ref={currencyRef}
          id={currencyId}
          label="Waluta domyślna *"
          value={values.defaultCurrency}
          onChange={(value) => setField("defaultCurrency", value)}
          fullWidth
          error={errors.defaultCurrency}
        >
          {CURRENCY_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </SelectField>
      </form>
    </div>
  );
}
