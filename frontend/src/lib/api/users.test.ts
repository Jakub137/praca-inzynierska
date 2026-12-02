import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { updateProfile } from "@/lib/api/users";
import type { UpdateProfileRequest } from "@/types/api";

const BASE_URL = "http://localhost:8080/api/v1";
const fetchMock = vi.fn<typeof fetch>();
const REQUEST: UpdateProfileRequest = {
  firstName: "Jan",
  lastName: "Nowak",
  defaultCurrency: "EUR",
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
});
