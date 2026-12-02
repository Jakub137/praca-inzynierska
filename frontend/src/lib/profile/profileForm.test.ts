import { describe, expect, it } from "vitest";
import {
  mapProfileServerErrors,
  parseProfileForm,
  toProfileFormValues,
} from "@/lib/profile/profileForm";
import { TEST_USER } from "@/test-utils/authContextValue";

const VALID_VALUES = {
  firstName: "Jan",
  lastName: "Nowak",
  defaultCurrency: "EUR",
};

describe("toProfileFormValues", () => {
  it("copies the names and the currency of the user", () => {
    expect(toProfileFormValues(TEST_USER)).toEqual({
      firstName: "Jakub",
      lastName: "Janiec",
      defaultCurrency: "PLN",
    });
  });
});

describe("parseProfileForm", () => {
  it("trims the names and keeps the chosen currency", () => {
    const result = parseProfileForm({
      ...VALID_VALUES,
      firstName: "  Jan  ",
      lastName: " Nowak ",
    });

    expect(result).toEqual({
      status: "valid",
      request: { firstName: "Jan", lastName: "Nowak", defaultCurrency: "EUR" },
    });
  });

  it("reports a blank first name and a blank last name", () => {
    const result = parseProfileForm({
      ...VALID_VALUES,
      firstName: "   ",
      lastName: "",
    });

    expect(result).toEqual({
      status: "invalid",
      errors: {
        firstName: "Imię jest wymagane",
        lastName: "Nazwisko jest wymagane",
      },
    });
  });

  it("accepts names of 60 characters and rejects 61", () => {
    const sixty = "a".repeat(60);
    const sixtyOne = "a".repeat(61);

    expect(
      parseProfileForm({
        ...VALID_VALUES,
        firstName: sixty,
        lastName: sixty,
      }).status,
    ).toBe("valid");
    expect(
      parseProfileForm({
        ...VALID_VALUES,
        firstName: sixtyOne,
        lastName: sixtyOne,
      }),
    ).toEqual({
      status: "invalid",
      errors: {
        firstName: "Imię może mieć maksymalnie 60 znaków",
        lastName: "Nazwisko może mieć maksymalnie 60 znaków",
      },
    });
  });

  it.each(["", "XYZ"])("rejects the currency %j", (defaultCurrency) => {
    const result = parseProfileForm({ ...VALID_VALUES, defaultCurrency });

    expect(result).toEqual({
      status: "invalid",
      errors: { defaultCurrency: "Waluta domyślna jest wymagana" },
    });
  });
});

describe("mapProfileServerErrors", () => {
  it("keeps the messages of the profile fields only", () => {
    const result = mapProfileServerErrors([
      { field: "email", message: "Inne pole" },
      { field: "lastName", message: "Nazwisko jest wymagane" },
    ]);

    expect(result).toEqual({ lastName: "Nazwisko jest wymagane" });
  });

  it("returns no messages without field errors", () => {
    expect(mapProfileServerErrors(undefined)).toEqual({});
  });
});
