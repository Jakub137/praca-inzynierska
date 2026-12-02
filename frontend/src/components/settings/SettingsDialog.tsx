"use client";

import { type ReactNode, type RefObject, useId, useState } from "react";
import { PasswordTab } from "@/components/settings/PasswordTab";
import { ProfileTab } from "@/components/settings/ProfileTab";
import { SettingsFormFooter } from "@/components/settings/SettingsFormFooter";
import { SettingsTabList } from "@/components/settings/SettingsTabList";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
import { useChangePassword } from "@/hooks/useChangePassword";
import { usePasswordForm } from "@/hooks/usePasswordForm";
import { useProfileForm } from "@/hooks/useProfileForm";
import { useUpdateProfile } from "@/hooks/useUpdateProfile";
import { FOCUS_RING } from "@/lib/focusRing";
import {
  DEFAULT_SETTINGS_TAB,
  getTabButtonId,
  getTabPanelId,
  SETTINGS_TABS,
  type SettingsTabId,
} from "@/lib/settings/settingsTabs";
import type { AuthUserResponse } from "@/types/api";

const COMING_SOON_MESSAGE = "Ta sekcja będzie dostępna wkrótce.";
// A panel without focusable content is a tab stop itself (WAI-ARIA tabs pattern).
const PANELS_WITHOUT_FIELDS: readonly SettingsTabId[] = ["preferences"];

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
  const [activeTab, setActiveTab] =
    useState<SettingsTabId>(DEFAULT_SETTINGS_TAB);
  const saveProfile = useUpdateProfile({ onUpdated: onClose });
  const changePassword = useChangePassword();
  // Kept here, not in the tabs: the footer buttons need the state and typed values survive tab switches.
  // Closing the dialog unmounts this component, so the typed passwords do not outlive it.
  const profileForm = useProfileForm({ user, onSubmit: saveProfile });
  const passwordForm = usePasswordForm({ onSubmit: changePassword });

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
      <div className="flex justify-end">
        <Button variant="secondary" onClick={onClose}>
          Zamknij
        </Button>
      </div>
    ),
  };

  const panels: Readonly<Record<SettingsTabId, ReactNode>> = {
    profile: (
      <ProfileTab user={user} form={profileForm} formId={profileFormId} />
    ),
    security: <PasswordTab form={passwordForm} formId={passwordFormId} />,
    preferences: <p className="text-sm text-muted">{COMING_SOON_MESSAGE}</p>,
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
            tabIndex={PANELS_WITHOUT_FIELDS.includes(tab.id) ? 0 : undefined}
            className={`rounded-lg ${FOCUS_RING}`}
          >
            {panels[tab.id]}
          </div>
        ))}
      </div>
    </Modal>
  );
}
