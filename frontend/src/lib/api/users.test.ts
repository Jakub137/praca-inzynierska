import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  changePassword,
  getPreferences,
  updatePreferences,
  updateProfile,
} from "@/lib/api/users";
import type {
  ChangePasswordRequest,
  PreferencesResponse,
  UpdateProfileRequest,
} from "@/types/api";

const BASE_URL = "http://localhost:8080/api/v1";
const fetchMock = vi.fn<typeof fetch>();
const REQUEST: UpdateProfileRequest = {
  firstName: "Jan",
  lastName: "Nowak",
  defaultCurrency: "EUR",
};
const PASSWORD_REQUEST: ChangePasswordRequest = {
  currentPassword: " Stare1!haslo ",
  newPassword: " Nowe2@haslo ",
};
const PREFERENCES: PreferencesResponse = {
  budgetAlertsEnabled: true,
  aiSuggestionsEnabled: false,
  weeklyEmailDigestEnabled: true,
  theme: "SYSTEM",
};

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

describe("users API", () => {
  beforeEach(() => {
    vi.stubEnv("NEXT_PUBLIC_API_URL", BASE_URL);
    vi.stubGlobal("fetch", fetchMock);
  });

  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllEnvs();
    vi.unstubAllGlobals();
  });

  it("puts the profile as JSON with the Bearer token", async () => {
    const user = {
      id: "1",
      email: "jan@example.com",
      firstName: "Jan",
      lastName: "Nowak",
      defaultCurrency: "EUR",
      createdAt: "2026-11-01T10:00:00Z",
    };
    fetchMock.mockResolvedValue(jsonResponse(user, 200));

    const result = await updateProfile("abc", REQUEST);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/users/profile`);
    expect(init?.method).toBe("PUT");
    expect(init?.body).toBe(JSON.stringify(REQUEST));
    expect(init?.headers).toEqual({
      Accept: "application/json",
      "Content-Type": "application/json",
      Authorization: "Bearer abc",
    });
    expect(result).toEqual(user);
  });

  it("rejects with the status and the field errors when the API answers 400", async () => {
    const problem = {
      status: 400,
      fieldErrors: [{ field: "firstName", message: "Imię jest wymagane" }],
    };
    fetchMock.mockResolvedValue(jsonResponse(problem, 400));

    await expect(updateProfile("abc", REQUEST)).rejects.toMatchObject({
      status: 400,
      problem,
    });
  });

  it("puts the passwords untouched as JSON with the Bearer token and resolves without a body on 204", async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));

    const result = await changePassword("abc", PASSWORD_REQUEST);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/users/password`);
    expect(init?.method).toBe("PUT");
    expect(init?.body).toBe(JSON.stringify(PASSWORD_REQUEST));
    expect(init?.headers).toEqual({
      Accept: "application/json",
      "Content-Type": "application/json",
      Authorization: "Bearer abc",
    });
    expect(result).toBeUndefined();
  });

  it("rejects with the status and the field errors when the password change answers 400", async () => {
    const problem = {
      status: 400,
      fieldErrors: [
        {
          field: "currentPassword",
          message: "Obecne hasło jest nieprawidłowe",
        },
      ],
    };
    fetchMock.mockResolvedValue(jsonResponse(problem, 400));

    await expect(changePassword("abc", PASSWORD_REQUEST)).rejects.toMatchObject(
      { status: 400, problem },
    );
  });

  it("gets the preferences with the Bearer token and no body", async () => {
    fetchMock.mockResolvedValue(jsonResponse(PREFERENCES, 200));

    const result = await getPreferences("abc");

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/users/preferences`);
    expect(init?.method).toBe("GET");
    expect(init?.body).toBeUndefined();
    expect(init?.headers).toEqual({
      Accept: "application/json",
      Authorization: "Bearer abc",
    });
    expect(result).toEqual(PREFERENCES);
  });

  it("puts all four preferences as JSON and returns the new state", async () => {
    fetchMock.mockResolvedValue(jsonResponse(PREFERENCES, 200));

    const result = await updatePreferences("abc", PREFERENCES);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe(`${BASE_URL}/users/preferences`);
    expect(init?.method).toBe("PUT");
    expect(init?.body).toBe(JSON.stringify(PREFERENCES));
    expect(init?.headers).toEqual({
      Accept: "application/json",
      "Content-Type": "application/json",
      Authorization: "Bearer abc",
    });
    expect(result).toEqual(PREFERENCES);
  });

  it("rejects with the status when saving the preferences fails", async () => {
    fetchMock.mockResolvedValue(jsonResponse({ status: 500 }, 500));

    await expect(updatePreferences("abc", PREFERENCES)).rejects.toMatchObject({
      status: 500,
    });
  });
});
