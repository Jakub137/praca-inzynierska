package pl.saldo.report.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.report.domain.InvalidReportQueryException;
import pl.saldo.report.usecase.CsvReport;
import pl.saldo.report.usecase.ExportMonthlyPdfUseCase;
import pl.saldo.report.usecase.ExportTransactionsCsvUseCase;
import pl.saldo.report.usecase.MonthlyReportQuery;
import pl.saldo.report.usecase.PdfReport;
import pl.saldo.report.usecase.TransactionsCsvReportQuery;
import pl.saldo.shared.config.ClockConfiguration;
import pl.saldo.shared.error.ApiFieldError;
import pl.saldo.shared.security.JwtService;
import pl.saldo.shared.security.SecurityConfiguration;
import pl.saldo.shared.security.UserPrincipal;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@WebMvcTest(controllers = ReportController.class, properties = "app.cors.allowed-origin=http://localhost:3000")
@Import({ ClockConfiguration.class, SecurityConfiguration.class })
class ReportControllerTest {

	private static final String CSV_URI = "/api/v1/reports/transactions/csv";
	private static final String FILE_NAME = "saldo_transakcje_2026-11-01_2026-11-30.csv";
	private static final String BODY = "Date;Type\r\n";
	private static final String TOKEN = "jwt-value";
	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
	private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
	private static final String PDF_URI = "/api/v1/reports/monthly/pdf";
	private static final String PDF_FILE_NAME = "raport_2026-10.pdf";
	private static final byte[] PDF_BYTES = "%PDF-test".getBytes(StandardCharsets.US_ASCII);

	@Autowired
	private MockMvcTester mvc;

	@MockitoBean
	private ExportTransactionsCsvUseCase exportTransactionsCsvUseCase;

	@MockitoBean
	private ExportMonthlyPdfUseCase exportMonthlyPdfUseCase;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserRepository userRepository;

	@Test
	void shouldReturn200WithCsvHeadersAndStreamedBody() throws UnsupportedEncodingException {
		authenticate();
		givenReport(new TransactionsCsvReportQuery(null, null));

		MvcTestResult result = getWithToken(CSV_URI);

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getContentType()).isEqualTo("text/csv;charset=UTF-8");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"" + FILE_NAME + "\"");
		assertThat(response.getContentAsString()).isEqualTo(BODY);
	}

	@Test
	void shouldPassMissingDatesAsNull() {
		authenticate();
		givenReport(new TransactionsCsvReportQuery(null, null));

		MvcTestResult result = getWithToken(CSV_URI);

		assertThat(result).hasStatus(HttpStatus.OK);
		then(exportTransactionsCsvUseCase).should().execute(USER_ID, new TransactionsCsvReportQuery(null, null));
	}

	@Test
	void shouldPassGivenDatesToUseCase() {
		authenticate();
		givenReport(new TransactionsCsvReportQuery("2026-11-01", "2026-11-30"));

		MvcTestResult result = getWithToken(CSV_URI + "?dateFrom=2026-11-01&dateTo=2026-11-30");

		assertThat(result).hasStatus(HttpStatus.OK);
		then(exportTransactionsCsvUseCase).should()
				.execute(USER_ID, new TransactionsCsvReportQuery("2026-11-01", "2026-11-30"));
	}

	// The frontend client sends Accept: application/json by default; the file must still be returned.
	@Test
	void shouldReturn200WhenClientAcceptsOnlyJson() {
		authenticate();
		givenReport(new TransactionsCsvReportQuery(null, null));

		MvcTestResult result = mvc.get().uri(CSV_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.accept(MediaType.APPLICATION_JSON)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
	}

	@Test
	void shouldReturn400WithFieldErrorsForInvalidDates() {
		authenticate();
		given(exportTransactionsCsvUseCase.execute(USER_ID, new TransactionsCsvReportQuery("2026-01-01", null)))
				.willThrow(new InvalidReportQueryException(
						List.of(new ApiFieldError("dateTo", "Podaj obie daty albo nie podawaj żadnej"))));

		MvcTestResult result = getWithToken(CSV_URI + "?dateFrom=2026-01-01");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("dateTo");
	}

	@Test
	void shouldReturn401WithoutTokenAndNotCallUseCase() {
		MvcTestResult result = mvc.get().uri(CSV_URI).exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(exportTransactionsCsvUseCase).shouldHaveNoInteractions();
	}

	// Without this header a browser hides the file name from the frontend (cross-origin request).
	@Test
	void shouldExposeContentDispositionHeaderToAllowedOrigin() {
		authenticate();
		givenReport(new TransactionsCsvReportQuery(null, null));

		MvcTestResult result = mvc.get().uri(CSV_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.header(HttpHeaders.ORIGIN, "http://localhost:3000")
				.exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result.getMvcResult().getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS))
				.isEqualTo(HttpHeaders.CONTENT_DISPOSITION);
	}

	@Test
	void shouldReturn200WithPdfHeadersAndBody() {
		authenticate();
		givenPdf(new MonthlyReportQuery("2026-10"));

		MvcTestResult result = getWithToken(PDF_URI + "?month=2026-10");

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getContentType()).isEqualTo("application/pdf");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"" + PDF_FILE_NAME + "\"");
		assertThat(response.getContentAsByteArray()).isEqualTo(PDF_BYTES);
	}

	@Test
	void shouldPassMissingMonthAsNull() {
		authenticate();
		givenPdf(new MonthlyReportQuery(null));

		MvcTestResult result = getWithToken(PDF_URI);

		assertThat(result).hasStatus(HttpStatus.OK);
		then(exportMonthlyPdfUseCase).should().execute(USER_ID, new MonthlyReportQuery(null));
	}

	@Test
	void shouldPassGivenMonthToUseCase() {
		authenticate();
		givenPdf(new MonthlyReportQuery("2026-10"));

		MvcTestResult result = getWithToken(PDF_URI + "?month=2026-10");

		assertThat(result).hasStatus(HttpStatus.OK);
		then(exportMonthlyPdfUseCase).should().execute(USER_ID, new MonthlyReportQuery("2026-10"));
	}

	// The frontend client sends Accept: application/json by default; the file must still be returned.
	@Test
	void shouldReturn200ForPdfWhenClientAcceptsOnlyJson() {
		authenticate();
		givenPdf(new MonthlyReportQuery(null));

		MvcTestResult result = mvc.get().uri(PDF_URI)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.accept(MediaType.APPLICATION_JSON)
				.exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
	}

	@Test
	void shouldReturn400WithFieldErrorsForInvalidMonth() {
		authenticate();
		given(exportMonthlyPdfUseCase.execute(USER_ID, new MonthlyReportQuery("abc")))
				.willThrow(new InvalidReportQueryException(
						List.of(new ApiFieldError("month", "Miesiąc musi być w formacie RRRR-MM"))));

		MvcTestResult result = getWithToken(PDF_URI + "?month=abc");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("month");
	}

	@Test
	void shouldReturn401ForPdfWithoutTokenAndNotCallUseCase() {
		MvcTestResult result = mvc.get().uri(PDF_URI).exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		then(exportMonthlyPdfUseCase).shouldHaveNoInteractions();
	}

	private void givenReport(TransactionsCsvReportQuery query) {
		given(exportTransactionsCsvUseCase.execute(USER_ID, query)).willReturn(
				new CsvReport(FILE_NAME, out -> out.write(BODY.getBytes(StandardCharsets.UTF_8))));
	}

	private void givenPdf(MonthlyReportQuery query) {
		given(exportMonthlyPdfUseCase.execute(USER_ID, query)).willReturn(new PdfReport(PDF_FILE_NAME, PDF_BYTES));
	}

	private MvcTestResult getWithToken(String uri) {
		return mvc.get().uri(uri)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.exchange();
	}

	private void authenticate() {
		UserEntity entity = new UserEntity(
				"jan.kowalski@example.com", "stored-hash", "Jan", "Kowalski", SupportedCurrency.PLN, NOW);
		ReflectionTestUtils.setField(entity, "id", USER_ID);
		given(jwtService.extractUserId(TOKEN)).willReturn(USER_ID);
		given(userRepository.findById(USER_ID)).willReturn(Optional.of(entity));
		given(jwtService.isTokenValid(eq(TOKEN), any(UserPrincipal.class))).willReturn(true);
	}

}
