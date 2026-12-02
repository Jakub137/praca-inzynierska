"use client";

import type { KeyboardEvent } from "react";
import { FOCUS_RING } from "@/lib/focusRing";
import {
  getTabButtonId,
  getTabIdForKey,
  getTabPanelId,
  SETTINGS_TABS,
  type SettingsTabId,
} from "@/lib/settings/settingsTabs";

const ACTIVE_TAB_CLASSES = "border-brand bg-brand/10";
const INACTIVE_TAB_CLASSES = "border-transparent hover:bg-slate-100";

type SettingsTabListProps = {
  // Prefix of the element ids, shared with the panels.
  idPrefix: string;
  activeTab: SettingsTabId;
  onSelect: (tab: SettingsTabId) => void;
};

export function SettingsTabList({
  idPrefix,
  activeTab,
  onSelect,
}: SettingsTabListProps) {
  // Arrows, Home and End select the tab and move the focus to it (automatic activation).
  function handleKeyDown(
    event: KeyboardEvent<HTMLButtonElement>,
    tab: SettingsTabId,
  ) {
    const next = getTabIdForKey(tab, event.key);
    if (next === undefined) {
      return;
    }
    event.preventDefault();
    onSelect(next);
    document.getElementById(getTabButtonId(idPrefix, next))?.focus();
  }

  return (
    <div
      role="tablist"
      aria-label="Sekcje ustawień"
      className="flex flex-wrap gap-1 border-b border-line"
    >
      {SETTINGS_TABS.map((tab) => {
        const isActive = tab.id === activeTab;
        return (
          <button
            key={tab.id}
            id={getTabButtonId(idPrefix, tab.id)}
            type="button"
            role="tab"
            aria-selected={isActive}
            aria-controls={getTabPanelId(idPrefix, tab.id)}
            tabIndex={isActive ? 0 : -1}
            onClick={() => onSelect(tab.id)}
            onKeyDown={(event) => handleKeyDown(event, tab.id)}
            className={`min-h-11 rounded-t-lg border-b-2 px-4 text-sm font-medium text-ink ${FOCUS_RING} ${isActive ? ACTIVE_TAB_CLASSES : INACTIVE_TAB_CLASSES}`}
          >
            {tab.label}
          </button>
        );
      })}
    </div>
  );
}
