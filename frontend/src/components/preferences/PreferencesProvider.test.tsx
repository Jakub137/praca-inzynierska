import { act, renderHook, waitFor } from "@testing-library/react";
import type { ReactNode } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { PreferencesProvider } from "@/components/preferences/PreferencesProvider";
import { usePreferences } from "@/hooks/usePreferences";
import { AuthContext, type AuthStatus } from "@/lib/auth/authContext";
import { THEME_STORAGE_KEY } from "@/lib/preferences/theme";
import { makeAuthValue } from "@/test-utils/authContextValue";
import { TEST_PREFERENCES } from "@/test-utils/preferences";
import type {
  PreferencesResponse,
  UpdatePreferencesRequest,
} from "@/types/api";

const getPreferencesMock = vi.hoisted(() =>
  vi.fn<(token: string) => Promise<PreferencesResponse>>(),
);
const updatePreferencesMock = vi.hoisted(() =>
  vi.fn<
    (
      token: string,
      request: UpdatePreferencesRequest,
    ) => Promise<PreferencesResponse>
  >(),
);
const readSessionTokenMock = vi.hoisted(() =>
  vi.fn<() => string | undefined>(),
);

vi.mock("@/lib/api/users", () => ({
  getPreferences: getPreferencesMock,
  updatePreferences: updatePreferencesMock,
}));
vi.mock("@/lib/auth/session", () => ({
  readSessionToken: readSessionTokenMock,
}));

const DARK_PREFERENCES: PreferencesResponse = {
  ...TEST_PREFERENCES,
  aiSuggestionsEnabled: false,
  theme: "DARK",
};

function renderPreferences(status: AuthStatus = "authenticated") {
  function wrapper({ children }: { children: ReactNode }) {
    return (
      <AuthContext.Provider value={makeAuthValue({ status })}>
        <PreferencesProvider>{children}</PreferencesProvider>
      </AuthContext.Provider>
    );
  }
  return renderHook(() => usePreferences(), { wrapper });
}

describe("PreferencesProvider", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.stubGlobal("matchMedia", () => ({
      matches: false,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    }));
    window.localStorage.clear();
    delete document.documentElement.dataset.theme;
    readSessionTokenMock.mockReturnValue("abc");
    getPreferencesMock.mockResolvedValue(TEST_PREFERENCES);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("goes from loading to ready with the preferences of the user", async () => {
    const { result } = renderPreferences();

    expect(result.current.status).toBe("loading");
    expect(result.current.preferences).toBeUndefined();
    await waitFor(() => expect(result.current.status).toBe("ready"));
    expect(result.current.preferences).toEqual(TEST_PREFERENCES);
    expect(getPreferencesMock).toHaveBeenCalledTimes(1);
    expect(getPreferencesMock).toHaveBeenCalledWith("abc");
  });

  it("applies and stores the loaded theme", async () => {
    getPreferencesMock.mockResolvedValue(DARK_PREFERENCES);

    const { result } = renderPreferences();

    await waitFor(() => expect(result.current.status).toBe("ready"));
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe("DARK");
  });

  it("leaves the theme alone while the preferences are not known", () => {
    renderPreferences("loading");

    expect(document.documentElement.dataset.theme).toBeUndefined();
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBeNull();
  });

  it("reports an error when the request fails and loads again after retry", async () => {
    getPreferencesMock.mockRejectedValueOnce(new Error("500"));
    const { result } = renderPreferences();
    await waitFor(() => expect(result.current.status).toBe("error"));
    expect(result.current.preferences).toBeUndefined();

    act(() => {
      result.current.retry();
    });

    await waitFor(() => expect(result.current.status).toBe("ready"));
    expect(getPreferencesMock).toHaveBeenCalledTimes(2);
  });

  it("reports an error without calling the API when there is no token", async () => {
    readSessionTokenMock.mockReturnValue(undefined);

    const { result } = renderPreferences();

    await waitFor(() => expect(result.current.status).toBe("error"));
    expect(getPreferencesMock).not.toHaveBeenCalled();
  });

  it("replaces the preferences and the theme after a save, without a second GET", async () => {
    updatePreferencesMock.mockResolvedValue(DARK_PREFERENCES);
    const { result } = renderPreferences();
    await waitFor(() => expect(result.current.status).toBe("ready"));

    await act(async () => {
      await result.current.save(DARK_PREFERENCES);
    });

    expect(updatePreferencesMock).toHaveBeenCalledWith("abc", DARK_PREFERENCES);
    expect(result.current.preferences).toEqual(DARK_PREFERENCES);
    expect(document.documentElement.dataset.theme).toBe("dark");
    expect(getPreferencesMock).toHaveBeenCalledTimes(1);
  });

  it("rejects and keeps the old preferences when saving fails", async () => {
    updatePreferencesMock.mockRejectedValue(new Error("500"));
    const { result } = renderPreferences();
    await waitFor(() => expect(result.current.status).toBe("ready"));

    await expect(result.current.save(DARK_PREFERENCES)).rejects.toThrow("500");

    expect(result.current.preferences).toEqual(TEST_PREFERENCES);
    expect(document.documentElement.dataset.theme).toBe("light");
  });

  it("rejects a save without calling the API when there is no token", async () => {
    const { result } = renderPreferences();
    await waitFor(() => expect(result.current.status).toBe("ready"));
    readSessionTokenMock.mockReturnValue(undefined);

    await expect(result.current.save(DARK_PREFERENCES)).rejects.toThrow(
      "Missing session token",
    );

    expect(updatePreferencesMock).not.toHaveBeenCalled();
  });

  it.each<AuthStatus>(["loading", "unauthenticated", "error"])(
    "stays loading and does not fetch when the auth status is %s",
    (status) => {
      const { result } = renderPreferences(status);

      expect(result.current.status).toBe("loading");
      expect(getPreferencesMock).not.toHaveBeenCalled();
    },
  );
});
