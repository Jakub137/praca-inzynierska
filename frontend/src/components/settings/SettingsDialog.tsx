"use client";

import { type ReactNode, type RefObject, useId, useState } from "react";
import { PasswordTab } from "@/components/settings/PasswordTab";
import { PreferencesTab } from "@/components/settings/PreferencesTab";
import { ProfileTab } from "@/components/settings/ProfileTab";
import { SettingsFormFooter } from "@/components/settings/SettingsFormFooter";
import { SettingsTabList } from "@/components/settings/SettingsTabList";
import { Modal } from "@/components/ui/Modal";
import { useChangePassword } from "@/hooks/useChangePassword";
import { usePasswordForm } from "@/hooks/usePasswordForm";
import { usePreferencesForm } from "@/hooks/usePreferencesForm";
import { useProfileForm } from "@/hooks/useProfileForm";
import { useUpdateProfile } from "@/hooks/useUpdateProfile";
import {
  DEFAULT_SETTINGS_TAB,
  getTabButtonId,
  getTabPanelId,
  SETTINGS_TABS,
  type SettingsTabId,
} from "@/lib/settings/settingsTabs";
import type { AuthUserResponse } from "@/types/api";

type SettingsDialogProps = {
  user: AuthUserResponse;
  onClose: () => void;
  returnFocusRef?: RefObject<HTMLElement | null>;
};

export function SettingsDialog({
  user,
  onClose,
  returnFocusRef,
}: SettingsDialogProps) {
  const idPrefix = useId();
  const profileFormId = `${idPrefix}-profile-form`;
  const passwordFormId = `${idPrefix}-password-form`;
  const preferencesFormId = `${idPrefix}-preferences-form`;
  const [activeTab, setActiveTab] =
    useState<SettingsTabId>(DEFAULT_SETTINGS_TAB);
  const saveProfile = useUpdateProfile({ onUpdated: onClose });
  const changePassword = useChangePassword();
  // Kept here, not in the tabs: the footer buttons need the state and typed values survive tab switches.
  // Closing the dialog unmounts this component, so the typed passwords do not outlive it.
  const profileForm = useProfileForm({ user, onSubmit: saveProfile });
  const passwordForm = usePasswordForm({ onSubmit: changePassword });
  const preferencesForm = usePreferencesForm({ onSaved: onClose });

  const footers: Readonly<Record<SettingsTabId, ReactNode>> = {
    profile: (
      <SettingsFormFooter
        formId={profileFormId}
        submitLabel="Zapisz zmiany"
        isSubmitting={profileForm.isSubmitting}
        onCancel={onClose}
      />
    ),
    security: (
      <SettingsFormFooter
        formId={passwordFormId}
        submitLabel="Zmień hasło"
        isSubmitting={passwordForm.isSubmitting}
        onCancel={onClose}
      />
    ),
    preferences: (
      <SettingsFormFooter
        formId={preferencesFormId}
        submitLabel="Zapisz ustawienia"
        isSubmitting={preferencesForm.isSubmitting}
        canSubmit={preferencesForm.values !== undefined}
        onCancel={onClose}
      />
    ),
  };

  const panels: Readonly<Record<SettingsTabId, ReactNode>> = {
    profile: (
      <ProfileTab user={user} form={profileForm} formId={profileFormId} />
    ),
    security: <PasswordTab form={passwordForm} formId={passwordFormId} />,
    preferences: (
      <PreferencesTab form={preferencesForm} formId={preferencesFormId} />
    ),
  };

  return (
    <Modal
      open
      onClose={onClose}
      title="Ustawienia konta"
      description="Zarządzaj profilem, hasłem i preferencjami konta"
      initialFocusRef={profileForm.refs.firstName}
      returnFocusRef={returnFocusRef}
      footer={footers[activeTab]}
    >
      <SettingsTabList
        idPrefix={idPrefix}
        activeTab={activeTab}
        onSelect={setActiveTab}
      />
      <div className="mt-4">
        {SETTINGS_TABS.map((tab) => (
          <div
            key={tab.id}
            role="tabpanel"
            id={getTabPanelId(idPrefix, tab.id)}
            aria-labelledby={getTabButtonId(idPrefix, tab.id)}
            hidden={tab.id !== activeTab}
          >
            {panels[tab.id]}
          </div>
        ))}
      </div>
    </Modal>
  );
}
