import type { ImportRowError } from "@/types/api";

export const IMPORT_TIMEOUT_MESSAGE =
  "Serwer nie odpowiedział w ciągu minuty. Import mógł się zakończyć — sprawdź listę transakcji przed ponowną próbą.";

const PLURAL_RULES = new Intl.PluralRules("pl-PL");

type Forms = {
  readonly one: string;
  readonly few: string;
  readonly many: string;
};

// Accusative: "Zaimportowano 1 transakcję".
const TRANSACTION_FORMS: Forms = {
  one: "transakcję",
  few: "transakcje",
  many: "transakcji",
};

const ERROR_FORMS: Forms = { one: "błąd", few: "błędy", many: "błędów" };

function pickForm(count: number, forms: Forms): string {
  const category = PLURAL_RULES.select(count);
  if (category === "one" || category === "few") {
    return forms[category];
  }
  return forms.many;
}

export function formatImportedMessage(count: number): string {
  return `Zaimportowano ${count} ${pickForm(count, TRANSACTION_FORMS)}`;
}

export function formatRemainingErrors(count: number): string {
  return `i jeszcze ${count} ${pickForm(count, ERROR_FORMS)}`;
}

// An error of the whole file is reported on the header row; there the number would only mislead.
export function formatRowError({
  row,
  field,
  message,
}: ImportRowError): string {
  return row === 1 && field === "file" ? message : `Wiersz ${row}: ${message}`;
}
