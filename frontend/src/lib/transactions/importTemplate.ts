export const IMPORT_TEMPLATE_FILE_NAME = "saldo-szablon-importu.csv";

// Escape, not the literal character: an invisible BOM is easily lost when copying.
// With the BOM a spreadsheet reads Polish letters correctly; the backend removes it.
const BYTE_ORDER_MARK = "\uFEFF";

// The header must match TransactionCsvParser; the categories are the default ones.
const TEMPLATE_LINES = [
  "Date;Type;Category;Description;Original Amount;Currency",
  "2026-11-02;INCOME;Wynagrodzenie;Wypłata;5000,00;PLN",
  "2026-11-05;EXPENSE;Rozrywka;Bilety do kina;48,00;PLN",
  "2026-11-12;EXPENSE;Transport;Bilet lotniczy;100,00;EUR",
];

export const IMPORT_TEMPLATE = `${BYTE_ORDER_MARK}${TEMPLATE_LINES.join("\r\n")}\r\n`;
