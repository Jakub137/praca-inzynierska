export const SETTINGS_TABS = [
  { id: "profile", label: "Mój profil" },
  { id: "security", label: "Bezpieczeństwo" },
  { id: "preferences", label: "Preferencje" },
] as const;

export type SettingsTabId = (typeof SETTINGS_TABS)[number]["id"];

export const DEFAULT_SETTINGS_TAB: SettingsTabId = "profile";

const TAB_IDS: readonly SettingsTabId[] = SETTINGS_TABS.map((tab) => tab.id);

export function getTabButtonId(idPrefix: string, tab: SettingsTabId): string {
  return `${idPrefix}-tab-${tab}`;
}

export function getTabPanelId(idPrefix: string, tab: SettingsTabId): string {
  return `${idPrefix}-panel-${tab}`;
}

// The tab a key moves to (arrows wrap around); undefined for any other key.
export function getTabIdForKey(
  current: SettingsTabId,
  key: string,
): SettingsTabId | undefined {
  const index = TAB_IDS.indexOf(current);
  const lastIndex = TAB_IDS.length - 1;
  switch (key) {
    case "ArrowRight":
      return TAB_IDS[index === lastIndex ? 0 : index + 1];
    case "ArrowLeft":
      return TAB_IDS[index === 0 ? lastIndex : index - 1];
    case "Home":
      return TAB_IDS[0];
    case "End":
      return TAB_IDS[lastIndex];
    default:
      return undefined;
  }
}
