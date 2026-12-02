"use client";

import { type RefObject, useId, useState } from "react";
import { ProfileTab } from "@/components/settings/ProfileTab";
import { SettingsTabList } from "@/components/settings/SettingsTabList";
import { Button } from "@/components/ui/Button";
import { Modal } from "@/components/ui/Modal";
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

const SAVING_LABEL = "Zapisywanie…";
const COMING_SOON_MESSAGE = "Ta sekcja będzie dostępna wkrótce.";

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
  const formId = `${idPrefix}-profile-form`;
  const [activeTab, setActiveTab] =
    useState<SettingsTabId>(DEFAULT_SETTINGS_TAB);
  const saveProfile = useUpdateProfile({ onUpdated: onClose });
  // Kept here, not in the tab: the footer button needs the state and typed values survive tab switches.
  const form = useProfileForm({ user, onSubmit: saveProfile });

  const footer =
    activeTab === "profile" ? (
      <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
        <Button variant="secondary" onClick={onClose}>
          Anuluj
        </Button>
        <Button type="submit" form={formId} disabled={form.isSubmitting}>
          {form.isSubmitting ? SAVING_LABEL : "Zapisz zmiany"}
        </Button>
      </div>
    ) : (
      <div className="flex justify-end">
        <Button variant="secondary" onClick={onClose}>
          Zamknij
        </Button>
      </div>
    );

  return (
    <Modal
      open
      onClose={onClose}
      title="Ustawienia konta"
      description="Zarządzaj profilem, hasłem i preferencjami konta"
      initialFocusRef={form.refs.firstName}
      returnFocusRef={returnFocusRef}
      footer={footer}
    >
      <SettingsTabList
        idPrefix={idPrefix}
        activeTab={activeTab}
        onSelect={setActiveTab}
      />
      <div className="mt-4">
        {SETTINGS_TABS.map((tab) => {
          const isProfile = tab.id === "profile";
          return (
            <div
              key={tab.id}
              role="tabpanel"
              id={getTabPanelId(idPrefix, tab.id)}
              aria-labelledby={getTabButtonId(idPrefix, tab.id)}
              hidden={tab.id !== activeTab}
              tabIndex={isProfile ? undefined : 0}
              className={`rounded-lg ${FOCUS_RING}`}
            >
              {isProfile ? (
                <ProfileTab user={user} form={form} formId={formId} />
              ) : (
                <p className="text-sm text-muted">{COMING_SOON_MESSAGE}</p>
              )}
            </div>
          );
        })}
      </div>
    </Modal>
  );
}
