import { type RefObject, useRef } from "react";
import { type DialogFormState, useDialogForm } from "@/hooks/useDialogForm";
import {
  mapProfileServerErrors,
  PROFILE_FORM_FIELDS,
  type ProfileFormField,
  parseProfileForm,
  toProfileFormValues,
} from "@/lib/profile/profileForm";
import type { AuthUserResponse, UpdateProfileRequest } from "@/types/api";

type ProfileFormRefs = {
  readonly firstName: RefObject<HTMLInputElement | null>;
  readonly lastName: RefObject<HTMLInputElement | null>;
  readonly defaultCurrency: RefObject<HTMLSelectElement | null>;
};

type UseProfileFormOptions = {
  // The values the form starts with (read once, when the dialog is opened).
  user: AuthUserResponse;
  onSubmit: (request: UpdateProfileRequest) => Promise<void>;
};

export type ProfileFormState = DialogFormState<ProfileFormField> & {
  readonly refs: ProfileFormRefs;
};

export function useProfileForm({
  user,
  onSubmit,
}: UseProfileFormOptions): ProfileFormState {
  const firstNameRef = useRef<HTMLInputElement>(null);
  const lastNameRef = useRef<HTMLInputElement>(null);
  const defaultCurrencyRef = useRef<HTMLSelectElement>(null);
  const refs: ProfileFormRefs = {
    firstName: firstNameRef,
    lastName: lastNameRef,
    defaultCurrency: defaultCurrencyRef,
  };
  const form = useDialogForm({
    initialValues: toProfileFormValues(user),
    fields: PROFILE_FORM_FIELDS,
    refs,
    parse: parseProfileForm,
    mapServerErrors: mapProfileServerErrors,
    onSubmit,
  });

  return { ...form, refs };
}
