package pl.saldo.report.usecase;

// The whole document is built in memory: a monthly report is small, and an error can still become a normal 4xx/5xx.
public record PdfReport(String fileName, byte[] content) {

}
