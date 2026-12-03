import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  resolveTheme,
  startThemeSync,
  storeTheme,
  THEME_INIT_SCRIPT,
  THEME_STORAGE_KEY,
} from "@/lib/preferences/theme";
import type { Theme } from "@/types/api";

type SchemeListener = () => void;

function stubMatchMedia(initialDark: boolean) {
  let matches = initialDark;
  const listeners = new Set<SchemeListener>();
  vi.stubGlobal("matchMedia", () => ({
    get matches() {
      return matches;
    },
    addEventListener: (_event: string, listener: SchemeListener) => {
      listeners.add(listener);
    },
    removeEventListener: (_event: string, listener: SchemeListener) => {
      listeners.delete(listener);
    },
  }));
  return {
    setDark(next: boolean) {
      matches = next;
      listeners.forEach((listener) => listener());
    },
    listenerCount: () => listeners.size,
  };
}

function currentTheme(): string | undefined {
  return document.documentElement.dataset.theme;
}

describe("theme", () => {
  beforeEach(() => {
    window.localStorage.clear();
    delete document.documentElement.dataset.theme;
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it.each<[Theme, boolean, string]>([
    ["LIGHT", false, "light"],
    ["LIGHT", true, "light"],
    ["DARK", false, "dark"],
    ["DARK", true, "dark"],
    ["SYSTEM", false, "light"],
    ["SYSTEM", true, "dark"],
  ])(
    "resolves %s with prefersDark=%s to %s",
    (theme, prefersDark, expected) => {
      expect(resolveTheme(theme, prefersDark)).toBe(expected);
    },
  );

  it("stores the theme under the storage key", () => {
    storeTheme("DARK");

    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe("DARK");
  });

  it("does not throw when the storage is blocked", () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("blocked");
    });

    expect(() => storeTheme("DARK")).not.toThrow();
  });

  it("sets the attribute on <html> and does not listen for a fixed theme", () => {
    const scheme = stubMatchMedia(true);

    startThemeSync("LIGHT");

    expect(currentTheme()).toBe("light");
    expect(scheme.listenerCount()).toBe(0);
  });

  it("follows the device scheme for SYSTEM until the cleanup runs", () => {
    const scheme = stubMatchMedia(false);

    const stop = startThemeSync("SYSTEM");
    expect(currentTheme()).toBe("light");
    scheme.setDark(true);
    expect(currentTheme()).toBe("dark");
    stop();

    expect(scheme.listenerCount()).toBe(0);
    scheme.setDark(false);
    expect(currentTheme()).toBe("dark");
  });

  describe("THEME_INIT_SCRIPT", () => {
    function runScript() {
      new Function(THEME_INIT_SCRIPT)();
    }

    it.each<[string | null, boolean, string]>([
      ["DARK", false, "dark"],
      ["LIGHT", true, "light"],
      ["SYSTEM", true, "dark"],
      ["SYSTEM", false, "light"],
      ["nonsense", true, "light"],
      [null, true, "light"],
    ])(
      "with stored %s and dark device=%s sets %s",
      (stored, dark, expected) => {
        stubMatchMedia(dark);
        if (stored !== null) {
          window.localStorage.setItem(THEME_STORAGE_KEY, stored);
        }

        runScript();

        expect(currentTheme()).toBe(expected);
      },
    );

    it("does not throw and sets nothing when the storage is blocked", () => {
      stubMatchMedia(false);
      vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
        throw new Error("blocked");
      });

      expect(runScript).not.toThrow();
      expect(currentTheme()).toBeUndefined();
    });
  });
});
