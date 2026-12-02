package pl.saldo.report.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.config.BusinessTime;
import pl.saldo.shared.security.JwtService;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Transactional
class ExportMonthlyPdfIntegrationTest {

	private static final String PDF_URI = "/api/v1/reports/monthly/pdf";
	private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-20T10:00:00Z"), ZoneOffset.UTC);
	// Seeded system categories (V2_1), shared by all users.
	private static final long SYSTEM_EXPENSE_CATEGORY_ID = 2L;
	private static final long SYSTEM_INCOME_CATEGORY_ID = 9L;

	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;
	private final TransactionRepository transactionRepository;
	private final MockMvcTester mvc;
	private final JwtService jwtService;
	private final Clock clock;

	@Autowired
	ExportMonthlyPdfIntegrationTest(UserRepository userRepository, CategoryRepository categoryRepository,
			TransactionRepository transactionRepository, MockMvcTester mvc, JwtService jwtService, Clock clock) {
		this.userRepository = userRepository;
		this.categoryRepository = categoryRepository;
		this.transactionRepository = transactionRepository;
		this.mvc = mvc;
		this.jwtService = jwtService;
		this.clock = clock;
	}

	@Test
	void shouldRenderOwnMonthTotalsCategoriesAndOwnerName() throws IOException {
		CategoryEntity systemExpense = categoryRepository.findById(SYSTEM_EXPENSE_CATEGORY_ID).orElseThrow();
		CategoryEntity systemIncome = categoryRepository.findById(SYSTEM_INCOME_CATEGORY_ID).orElseThrow();
		UserEntity owner = saveUser();
		UserEntity other = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		saveTransaction(owner, systemIncome, TransactionType.INCOME, "5000.00", LocalDate.of(2026, 10, 5));
		saveTransaction(owner, food, TransactionType.EXPENSE, "1200.00", LocalDate.of(2026, 10, 10));
		saveTransaction(owner, systemExpense, TransactionType.EXPENSE, "300.00", LocalDate.of(2026, 10, 31));
		// Neighbouring days of the month and another user's rows (also in a shared system category) must not count.
		saveTransaction(owner, food, TransactionType.EXPENSE, "777.00", LocalDate.of(2026, 9, 30));
		saveTransaction(owner, food, TransactionType.EXPENSE, "888.00", LocalDate.of(2026, 11, 1));
		saveTransaction(other, systemExpense, TransactionType.EXPENSE, "9999.00", LocalDate.of(2026, 10, 10));
		saveTransaction(other, systemIncome, TransactionType.INCOME, "4242.00", LocalDate.of(2026, 10, 10));

		MvcTestResult result = getPdf(owner, "?month=2026-10");

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getContentType()).isEqualTo("application/pdf");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"raport_2026-10.pdf\"");
		String text = extractText(response.getContentAsByteArray());
		assertThat(text).contains("Zestawienie Finansowe Saldo", "Okres: 01.10.2026 - 31.10.2026",
				"Wygenerowano dla: Jan Kowalski", "5 000,00 zł", "1 500,00 zł", "3 500,00 zł", "70,00%",
				"Żywność", "1 200,00 zł", "80,00%", "Rozrywka", "300,00 zł", "20,00%");
		assertThat(text).doesNotContain("777,00", "888,00", "9 999,00", "4 242,00");
	}

	@Test
	void shouldUseCurrentMonthWhenNoMonthIsGiven() throws IOException {
		// The real Clock bean: the transaction is dated today in Warsaw, so the result does not depend on the run date.
		LocalDate today = LocalDate.now(clock.withZone(BusinessTime.ZONE));
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		saveTransaction(owner, food, TransactionType.EXPENSE, "250.00", today);

		MvcTestResult result = getPdf(owner, "");

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"raport_" + YearMonth.from(today) + ".pdf\"");
		assertThat(extractText(response.getContentAsByteArray())).contains("250,00 zł", "brak przychodów");
	}

	@Test
	void shouldRenderEmptyMonth() throws IOException {
		MvcTestResult result = getPdf(saveUser(), "?month=2026-01");

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(extractText(result.getMvcResult().getResponse().getContentAsByteArray()))
				.contains("Brak wydatków w tym okresie.", "brak przychodów", "0,00 zł");
	}

	@ParameterizedTest
	@ValueSource(strings = { "?month=abc", "?month=2026-13", "?month=1899-12", "?month=2101-01", "?month=" })
	void shouldReturn400WithFieldErrorsThroughHttp(String queryString) {
		MvcTestResult result = getPdf(saveUser(), queryString);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo("month");
	}

	@Test
	void shouldReturn401WithoutToken() {
		MvcTestResult result = mvc.get().uri(PDF_URI + "?month=2026-10").exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult getPdf(UserEntity user, String queryString) {
		return mvc.get().uri(PDF_URI + queryString)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user))
				.exchange();
	}

	// All pages joined; no-break spaces become plain spaces so the assertions do not depend on the extractor.
	private static String extractText(byte[] pdf) throws IOException {
		PdfReader reader = new PdfReader(pdf);
		try {
			PdfTextExtractor extractor = new PdfTextExtractor(reader);
			StringBuilder text = new StringBuilder();
			for (int page = 1; page <= reader.getNumberOfPages(); page++) {
				text.append(extractor.getTextFromPage(page)).append('\n');
			}
			return text.toString().replaceAll("[ \u00A0]+", " ");
		}
		finally {
			reader.close();
		}
	}

	private UserEntity saveUser() {
		return userRepository.saveAndFlush(new UserEntity(
				"owner-" + UUID.randomUUID() + "@example.com", "stored-hash", "Jan", "Kowalski",
				SupportedCurrency.PLN, Instant.now(FIXED_CLOCK)));
	}

	private CategoryEntity saveCategory(UserEntity user, String name) {
		return categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), name, null, TransactionType.EXPENSE));
	}

	private void saveTransaction(UserEntity user, CategoryEntity category, TransactionType type, String amountPln,
			LocalDate date) {
		transactionRepository.saveAndFlush(new TransactionEntity(user.getId(), category, new BigDecimal(amountPln),
				SupportedCurrency.PLN, new BigDecimal(amountPln), new BigDecimal("1.0000"), date, null, type,
				Instant.now(FIXED_CLOCK)));
	}

}
