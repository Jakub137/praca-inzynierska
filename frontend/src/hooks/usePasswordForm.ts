import { type RefObject, useRef, useState } from "react";
import { type DialogFormState, useDialogForm } from "@/hooks/useDialogForm";
import {
  INITIAL_PASSWORD_FORM_VALUES,
  mapPasswordServerErrors,
  PASSWORD_FORM_FIELDS,
  type PasswordFormField,
  parsePasswordForm,
} from "@/lib/password/passwordForm";
import type { ChangePasswordRequest } from "@/types/api";

type PasswordFormRefs = {
  readonly [Field in PasswordFormField]: RefObject<HTMLInputElement | null>;
};

type UsePasswordFormOptions = {
  onSubmit: (request: ChangePasswordRequest) => Promise<void>;
};

export type PasswordFormState = DialogFormState<PasswordFormField> & {
  readonly refs: PasswordFormRefs;
  // True from a successful change until the next edit or submit.
  readonly isChanged: boolean;
};

export function usePasswordForm({
  onSubmit,
}: UsePasswordFormOptions): PasswordFormState {
  const currentPasswordRef = useRef<HTMLInputElement>(null);
  const newPasswordRef = useRef<HTMLInputElement>(null);
  const newPasswordConfirmationRef = useRef<HTMLInputElement>(null);
  const refs: PasswordFormRefs = {
    currentPassword: currentPasswordRef,
    newPassword: newPasswordRef,
    newPasswordConfirmation: newPasswordConfirmationRef,
  };
  const [isChanged, setIsChanged] = useState(false);

  async function submit(request: ChangePasswordRequest) {
    setIsChanged(false);
    await onSubmit(request);
    setIsChanged(true);
    // The submit button was disabled while the request ran, so the focus is lost: put it back at the top of the form.
    currentPasswordRef.current?.focus();
  }

  const form = useDialogForm({
    initialValues: INITIAL_PASSWORD_FORM_VALUES,
    fields: PASSWORD_FORM_FIELDS,
    refs,
    parse: parsePasswordForm,
    mapServerErrors: mapPasswordServerErrors,
    onSubmit: submit,
    resetOnSuccess: true,
  });

  function setField(field: PasswordFormField, value: string) {
    setIsChanged(false);
    form.setField(field, value);
  }

  return { ...form, setField, refs, isChanged };
}
