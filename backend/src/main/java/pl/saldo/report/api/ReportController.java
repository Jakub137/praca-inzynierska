package pl.saldo.report.api;

import java.nio.charset.StandardCharsets;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import pl.saldo.report.usecase.CsvReport;
import pl.saldo.report.usecase.ExportMonthlyPdfUseCase;
import pl.saldo.report.usecase.ExportTransactionsCsvUseCase;
import pl.saldo.report.usecase.MonthlyReportQuery;
import pl.saldo.report.usecase.PdfReport;
import pl.saldo.report.usecase.TransactionsCsvReportQuery;
import pl.saldo.shared.security.UserPrincipal;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "Raporty finansowe do pobrania")
public class ReportController {

	private static final MediaType TEXT_CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

	private final ExportTransactionsCsvUseCase exportTransactionsCsvUseCase;
	private final ExportMonthlyPdfUseCase exportMonthlyPdfUseCase;

	public ReportController(ExportTransactionsCsvUseCase exportTransactionsCsvUseCase,
			ExportMonthlyPdfUseCase exportMonthlyPdfUseCase) {
		this.exportTransactionsCsvUseCase = exportTransactionsCsvUseCase;
		this.exportMonthlyPdfUseCase = exportMonthlyPdfUseCase;
	}

	@GetMapping("/transactions/csv")
	@Operation(
			summary = "Eksport transakcji do CSV",
			description = "Zwraca plik CSV (UTF-8 z BOM, separator średnik, kwoty i kurs z przecinkiem dziesiętnym) ze "
					+ "wszystkimi transakcjami zalogowanego użytkownika z okresu od dateFrom do dateTo (obie daty "
					+ "włącznie), od najstarszej. Podaje się obie daty albo żadną; bez dat okresem jest cały bieżący "
					+ "miesiąc kalendarzowy (strefa Europe/Warsaw). Kolumny: Date, Type, Category, Description, "
					+ "Original Amount, Currency, Exchange Rate, Amount PLN. Plik jest przesyłany strumieniem, więc błąd "
					+ "po rozpoczęciu zapisu kończy się przerwanym połączeniem, a nie kodem HTTP.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Plik CSV (Content-Disposition: attachment; nazwa zawiera okres)",
					content = @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary"))),
			@ApiResponse(
					responseCode = "400",
					description = "Podana tylko jedna data, zły format, data spoza zakresu 1900-01-01 – 2100-12-31 "
							+ "albo dateFrom po dateTo (fieldErrors)",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<StreamingResponseBody> getTransactionsCsv(
			@AuthenticationPrincipal UserPrincipal principal,
			@Parameter(
					description = "Początek okresu (włącznie), RRRR-MM-DD; wymagany razem z dateTo",
					schema = @Schema(type = "string", format = "date"))
			@RequestParam(required = false) String dateFrom,
			@Parameter(
					description = "Koniec okresu (włącznie), RRRR-MM-DD; wymagany razem z dateFrom",
					schema = @Schema(type = "string", format = "date"))
			@RequestParam(required = false) String dateTo) {
		CsvReport report = exportTransactionsCsvUseCase.execute(
				principal.id(), new TransactionsCsvReportQuery(dateFrom, dateTo));
		StreamingResponseBody body = report.content()::writeTo;
		return ResponseEntity.ok()
				.contentType(TEXT_CSV)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(report.fileName()).build().toString())
				.body(body);
	}

	@GetMapping("/monthly/pdf")
	@Operation(
			summary = "Raport miesięczny w PDF",
			description = "Zwraca plik PDF „Zestawienie Finansowe Saldo” zalogowanego użytkownika za jeden miesiąc "
					+ "kalendarzowy: okres, imię i nazwisko, podsumowanie (przychody, wydatki, bilans, stopa "
					+ "oszczędności) i wydatki według kategorii. Miesiąc podaje się jako RRRR-MM (od 1900-01 do "
					+ "2100-12); bez parametru raport dotyczy bieżącego miesiąca (strefa Europe/Warsaw). Kwoty są w PLN. "
					+ "Stopa oszczędności to bilans podzielony przez przychody; bez przychodów raport pokazuje "
					+ "„brak przychodów”.")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Plik PDF (Content-Disposition: attachment; nazwa raport_RRRR-MM.pdf)",
					content = @Content(mediaType = "application/pdf", schema = @Schema(type = "string", format = "binary"))),
			@ApiResponse(
					responseCode = "400",
					description = "Zły format miesiąca albo miesiąc spoza zakresu 1900-01 – 2100-12 (fieldErrors)",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Brak tokena, token nieprawidłowy lub wygasły",
					content = @Content(
							mediaType = "application/problem+json",
							schema = @Schema(implementation = ProblemDetail.class)))
	})
	public ResponseEntity<byte[]> getMonthlyPdf(
			@AuthenticationPrincipal UserPrincipal principal,
			@Parameter(
					description = "Miesiąc raportu, RRRR-MM; bez parametru: bieżący miesiąc",
					schema = @Schema(type = "string", example = "2026-10"))
			@RequestParam(required = false) String month) {
		PdfReport report = exportMonthlyPdfUseCase.execute(principal.id(), new MonthlyReportQuery(month));
		return ResponseEntity.ok()
				.contentType(MediaType.APPLICATION_PDF)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(report.fileName()).build().toString())
				.body(report.content());
	}

}
