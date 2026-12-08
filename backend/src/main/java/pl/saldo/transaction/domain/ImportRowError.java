package pl.saldo.transaction.domain;

// row is the number shown by a spreadsheet: the header is row 1.
public record ImportRowError(int row, String field, String message) {
}
