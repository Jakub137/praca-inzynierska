import { act, fireEvent, render, screen } from "@testing-library/react";
import { beforeAll, beforeEach, describe, expect, it, vi } from "vitest";
import { SettingsDialog } from "@/components/settings/SettingsDialog";
import { ApiError } from "@/lib/api/errors";
import { AuthContext } from "@/lib/auth/authContext";
import {
  PreferencesContext,
  type PreferencesContextValue,
} from "@/lib/preferences/preferencesContext";
import { makeAuthValue, TEST_USER } from "@/test-utils/authContextValue";
import { expectNoAxeViolations } from "@/test-utils/axe";
import { installDialogStub } from "@/test-utils/dialog";
import {
  makePreferencesValue,
  TEST_PREFERENCES,
} from "@/test-utils/preferences";

const showToastMock = vi.hoisted(() => vi.fn<(message: string) => void>());

vi.mock("@/hooks/useToast", () => ({
  useToast: () => ({ showToast: showToastMock }),
}));

const PREFERENCES_TAB = "Preferencje";
const BUDGET_ALERTS = "Alerty o limitach budżetu";
const AI_SUGGESTIONS = "Inteligentne sugestie AI";
const WEEKLY_DIGEST = "Podsumowanie tygodniowe e-mailem";
const SAVE = "Zapisz ustawienia";

function renderDialog(
  preferences: PreferencesContextValue = makePreferencesValue(),
) {
  const onClose = vi.fn();
  render(
    <AuthContext.Provider value={makeAuthValue()}>
      <PreferencesContext.Provider value={preferences}>
        <SettingsDialog user={TEST_USER} onClose={onClose} />
      </PreferencesContext.Provider>
    </AuthContext.Provider>,
  );
  fireEvent.click(screen.getByRole("tab", { name: PREFERENCES_TAB }));
  return { onClose };
}

function toggle(name: string): HTMLElement {
  return screen.getByRole("switch", { name });
}

function theme(name: RegExp): HTMLInputElement {
  return screen.getByRole("radio", { name }) as HTMLInputElement;
}

async function save() {
  await act(async () => {
    fireEvent.click(screen.getByRole("button", { name: SAVE }));
  });
}

describe("SettingsDialog Preferences tab", () => {
  it("has no axe violations", async () => {
    renderDialog();

    await expectNoAxeViolations();
  });

  beforeAll(installDialogStub);

  beforeEach(() => {
    showToastMock.mockReset();
  });

  it("shows the three switches with the saved values", () => {
    renderDialog();

    expect(toggle(BUDGET_ALERTS).getAttribute("aria-checked")).toBe("true");
    expect(toggle(AI_SUGGESTIONS).getAttribute("aria-checked")).toBe("true");
    expect(toggle(WEEKLY_DIGEST).getAttribute("aria-checked")).toBe("false");
  });

  it("does not promise the e-mail without the server switch", () => {
    renderDialog();

    const describedBy =
      toggle(WEEKLY_DIGEST).getAttribute("aria-describedby") ?? "";
    expect(document.getElementById(describedBy)?.textContent).toContain(
      "tylko wtedy, gdy włączono ją na serwerze",
    );
  });

  it("shows the three theme cards with the saved one checked", () => {
    renderDialog(
      makePreferencesValue({
        preferences: { ...TEST_PREFERENCES, theme: "SYSTEM" },
      }),
    );

    expect(theme(/Jasny/).checked).toBe(false);
    expect(theme(/Ciemny/).checked).toBe(false);
    expect(theme(/Systemowy/).checked).toBe(true);
  });

  it("offers Anuluj and Zapisz ustawienia", () => {
    renderDialog();

    expect(screen.getByRole("button", { name: "Anuluj" })).toBeTruthy();
    expect(screen.getByRole("button", { name: SAVE })).toBeTruthy();
  });

  it("sends all four preferences with the edits, shows the toast and closes", async () => {
    const preferences = makePreferencesValue();
    const { onClose } = renderDialog(preferences);

    fireEvent.click(toggle(AI_SUGGESTIONS));
    fireEvent.click(toggle(WEEKLY_DIGEST));
    fireEvent.click(theme(/Ciemny/));
    await save();

    expect(preferences.save).toHaveBeenCalledWith({
      budgetAlertsEnabled: true,
      aiSuggestionsEnabled: false,
      weeklyEmailDigestEnabled: true,
      theme: "DARK",
    });
    expect(showToastMock).toHaveBeenCalledWith("Ustawienia zostały zapisane");
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("sends the saved values when nothing was edited", async () => {
    const preferences = makePreferencesValue();
    renderDialog(preferences);

    await save();

    expect(preferences.save).toHaveBeenCalledWith(TEST_PREFERENCES);
  });

  it("closes with Anuluj without saving", () => {
    const preferences = makePreferencesValue();
    const { onClose } = renderDialog(preferences);

    fireEvent.click(toggle(BUDGET_ALERTS));
    fireEvent.click(screen.getByRole("button", { name: "Anuluj" }));

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(preferences.save).not.toHaveBeenCalled();
  });

  it("shows the failure in the dialog, keeps the edits and does not close or toast", async () => {
    const preferences = makePreferencesValue({
      save: vi
        .fn<PreferencesContextValue["save"]>()
        .mockRejectedValue(
          new ApiError(500, { status: 500, detail: "Błąd serwera." }),
        ),
    });
    const { onClose } = renderDialog(preferences);

    fireEvent.click(toggle(BUDGET_ALERTS));
    await save();

    expect(screen.getByRole("alert").textContent).toBe("Błąd serwera.");
    expect(toggle(BUDGET_ALERTS).getAttribute("aria-checked")).toBe("false");
    expect(onClose).not.toHaveBeenCalled();
    expect(showToastMock).not.toHaveBeenCalled();
  });

  it("blocks the controls and a second submit while the request is pending", async () => {
    let resolveSave: () => void = () => {};
    const pending = new Promise<void>((resolve) => {
      resolveSave = resolve;
    });
    const preferences = makePreferencesValue({ save: vi.fn(() => pending) });
    renderDialog(preferences);

    await save();
    const saving = screen.getByRole("button", {
      name: "Zapisywanie…",
    }) as HTMLButtonElement;
    expect(saving.disabled).toBe(true);
    expect((toggle(BUDGET_ALERTS) as HTMLButtonElement).disabled).toBe(true);
    expect(theme(/Jasny/).disabled).toBe(true);
    fireEvent.submit(toggle(BUDGET_ALERTS).closest("form") as Element);
    await act(async () => {
      resolveSave();
    });

    expect(preferences.save).toHaveBeenCalledTimes(1);
  });

  it("shows a loading message and a disabled save button while the preferences load", () => {
    renderDialog(
      makePreferencesValue({ status: "loading", preferences: undefined }),
    );

    expect(screen.getByText("Wczytywanie preferencji…")).toBeTruthy();
    expect(screen.queryByRole("switch")).toBeNull();
    expect(
      (screen.getByRole("button", { name: SAVE }) as HTMLButtonElement)
        .disabled,
    ).toBe(true);
  });

  it("shows a load error with a retry button and a disabled save button", () => {
    const preferences = makePreferencesValue({
      status: "error",
      preferences: undefined,
    });
    renderDialog(preferences);

    expect(screen.getByRole("alert").textContent).toBe(
      "Nie udało się wczytać preferencji.",
    );
    expect(
      (screen.getByRole("button", { name: SAVE }) as HTMLButtonElement)
        .disabled,
    ).toBe(true);
    fireEvent.click(screen.getByRole("button", { name: "Spróbuj ponownie" }));
    expect(preferences.retry).toHaveBeenCalledTimes(1);
  });
});
