package pl.saldo.report.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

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

// Not @Transactional: the file is written on another thread, which cannot see rows that are not committed.
// Everything the tests save is removed in cleanUp().
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ExportTransactionsCsvIntegrationTest {

	private static final String CSV_URI = "/api/v1/reports/transactions/csv";
	// Escape, not the literal character: an invisible BOM is easily lost when copying.
	private static final String BOM = "\uFEFF";
	private static final String HEADER =
			"Date;Type;Category;Description;Original Amount;Currency;Exchange Rate;Amount PLN\r\n";
	private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-20T10:00:00Z"), ZoneOffset.UTC);
	// Seeded system category "Rozrywka" (V2_1), shared by all users.
	private static final long SYSTEM_EXPENSE_CATEGORY_ID = 2L;
	// One more than the generator's page size (500), so the file needs two pages.
	private static final int ROWS_OVER_ONE_PAGE = 501;

	private final UserRepository userRepository;
	private final CategoryRepository categoryRepository;
	private final TransactionRepository transactionRepository;
	private final MockMvcTester mvc;
	private final JwtService jwtService;
	private final Clock clock;

	private final List<UserEntity> savedUsers = new ArrayList<>();
	private final List<CategoryEntity> savedCategories = new ArrayList<>();
	private final List<UUID> savedTransactionIds = new ArrayList<>();

	@Autowired
	ExportTransactionsCsvIntegrationTest(UserRepository userRepository, CategoryRepository categoryRepository,
			TransactionRepository transactionRepository, MockMvcTester mvc, JwtService jwtService, Clock clock) {
		this.userRepository = userRepository;
		this.categoryRepository = categoryRepository;
		this.transactionRepository = transactionRepository;
		this.mvc = mvc;
		this.jwtService = jwtService;
		this.clock = clock;
	}

	@AfterEach
	void cleanUp() {
		transactionRepository.deleteAllByIdInBatch(savedTransactionIds);
		categoryRepository.deleteAllInBatch(savedCategories);
		userRepository.deleteAllInBatch(savedUsers);
	}

	// Full file and 200: the ASYNC dispatch after streaming must not fail authorization (step 12, part 2).
	@Test
	void shouldStreamOwnTransactionsOldestFirstAsExcelFriendlyCsv() throws IOException {
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		saveTransaction(owner, food, SupportedCurrency.EUR, "100.00", "421.50", "4.2150",
				LocalDate.of(2026, 11, 10), "=1+1");
		saveTransaction(owner, food, SupportedCurrency.PLN, "12.05", "12.05", "1.0000",
				LocalDate.of(2026, 11, 2), null);

		MvcTestResult result = getCsv(owner, "?dateFrom=2026-11-01&dateTo=2026-11-30");

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getContentType()).isEqualTo("text/csv;charset=UTF-8");
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION))
				.isEqualTo("attachment; filename=\"saldo_transakcje_2026-11-01_2026-11-30.csv\"");
		assertThat(body(response)).isEqualTo(BOM + HEADER
				+ "2026-11-02;EXPENSE;Żywność;;12,05;PLN;1,0000;12,05\r\n"
				+ "2026-11-10;EXPENSE;Żywność;'=1+1;100,00;EUR;4,2150;421,50\r\n");
	}

	@Test
	void shouldExcludeOtherUsersRowsInSharedSystemCategory() throws IOException {
		CategoryEntity systemCategory = categoryRepository.findById(SYSTEM_EXPENSE_CATEGORY_ID).orElseThrow();
		UserEntity owner = saveUser();
		UserEntity other = saveUser();
		saveTransaction(owner, systemCategory, SupportedCurrency.PLN, "100.00", "100.00", "1.0000",
				LocalDate.of(2026, 11, 10), "mine");
		saveTransaction(other, systemCategory, SupportedCurrency.PLN, "5000.00", "5000.00", "1.0000",
				LocalDate.of(2026, 11, 10), "foreign");

		String csv = body(getCsv(owner, "?dateFrom=2026-11-01&dateTo=2026-11-30").getMvcResult().getResponse());

		assertThat(csv).contains(";mine;100,00;").doesNotContain("foreign").doesNotContain("5000,00");
		assertThat(rows(csv)).hasSize(1);
	}

	@Test
	void shouldIncludeBothBoundaryDaysAndExcludeNeighbouringDays() throws IOException {
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		for (LocalDate date : List.of(LocalDate.of(2026, 9, 30), LocalDate.of(2026, 10, 1),
				LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 1))) {
			saveTransaction(owner, food, SupportedCurrency.PLN, "1.00", "1.00", "1.0000", date, date.toString());
		}

		String csv = body(getCsv(owner, "?dateFrom=2026-10-01&dateTo=2026-10-31").getMvcResult().getResponse());

		assertThat(rows(csv)).extracting(row -> row.split(";")[0]).containsExactly("2026-10-01", "2026-10-31");
	}

	@Test
	void shouldWriteAllRowsAcrossSeveralPages() throws IOException {
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		List<TransactionEntity> transactions = IntStream.range(0, ROWS_OVER_ONE_PAGE)
				.mapToObj(index -> newTransaction(owner, food, SupportedCurrency.PLN, "1.00", "1.00", "1.0000",
						LocalDate.of(2026, 11, 5), "row-" + index))
				.toList();
		transactionRepository.saveAll(transactions).forEach(saved -> savedTransactionIds.add(saved.getId()));

		String csv = body(getCsv(owner, "?dateFrom=2026-11-01&dateTo=2026-11-30").getMvcResult().getResponse());

		List<String> descriptions = rows(csv).stream().map(row -> row.split(";")[3]).toList();
		assertThat(descriptions).containsExactlyInAnyOrderElementsOf(
				IntStream.range(0, ROWS_OVER_ONE_PAGE).mapToObj(index -> "row-" + index).toList());
	}

	@Test
	void shouldUseCurrentMonthWhenNoDatesAreGiven() throws IOException {
		// The real Clock bean: the transaction is dated today in Warsaw, so the result does not depend on the run date.
		LocalDate today = LocalDate.now(clock.withZone(BusinessTime.ZONE));
		YearMonth month = YearMonth.from(today);
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		saveTransaction(owner, food, SupportedCurrency.PLN, "250.00", "250.00", "1.0000", today, "today");

		MvcTestResult result = getCsv(owner, "");

		assertThat(result).hasStatus(HttpStatus.OK);
		MockHttpServletResponse response = result.getMvcResult().getResponse();
		assertThat(response.getHeader(HttpHeaders.CONTENT_DISPOSITION)).isEqualTo(
				"attachment; filename=\"saldo_transakcje_" + month.atDay(1) + "_" + month.atEndOfMonth() + ".csv\"");
		assertThat(rows(body(response))).hasSize(1);
	}

	// Permitting ASYNC must not open the endpoint: a plain request without a token is still rejected.
	@Test
	void shouldReturn401WithoutTokenAndStreamNothing() {
		UserEntity owner = saveUser();
		CategoryEntity food = saveCategory(owner, "Żywność");
		saveTransaction(owner, food, SupportedCurrency.PLN, "12.05", "12.05", "1.0000",
				LocalDate.of(2026, 11, 2), "secret");

		MvcTestResult result = mvc.get().uri(CSV_URI + "?dateFrom=2026-11-01&dateTo=2026-11-30").exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
		assertThat(result).bodyText().doesNotContain("secret").doesNotContain("Date;Type");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"?dateFrom=2026-01-01                   | dateTo",
			"?dateFrom=abc&dateTo=2026-01-31        | dateFrom",
			"?dateFrom=2026-02-01&dateTo=2026-01-31 | dateFrom"
	})
	void shouldReturn400WithFieldErrorsThroughHttp(String queryString, String field) {
		MvcTestResult result = getCsv(saveUser(), queryString);

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Błąd walidacji");
		assertThat(result).bodyJson().extractingPath("$.fieldErrors[0].field").isEqualTo(field);
	}

	private MvcTestResult getCsv(UserEntity user, String queryString) {
		return mvc.get().uri(CSV_URI + queryString)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user))
				.exchange();
	}

	private static String body(MockHttpServletResponse response) throws IOException {
		return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
	}

	// Data rows only: without the BOM and the header line.
	private static List<String> rows(String csv) {
		assertThat(csv).startsWith(BOM + HEADER);
		String dataPart = csv.substring((BOM + HEADER).length());
		return dataPart.isEmpty() ? List.of() : List.of(dataPart.split("\r\n"));
	}

	private UserEntity saveUser() {
		UserEntity user = userRepository.saveAndFlush(new UserEntity(
				"owner-" + UUID.randomUUID() + "@example.com", "stored-hash", "Jan", "Kowalski",
				SupportedCurrency.PLN, Instant.now(FIXED_CLOCK)));
		savedUsers.add(user);
		return user;
	}

	private CategoryEntity saveCategory(UserEntity user, String name) {
		CategoryEntity category = categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), name, null, TransactionType.EXPENSE));
		savedCategories.add(category);
		return category;
	}

	private void saveTransaction(UserEntity user, CategoryEntity category, SupportedCurrency currency, String amount,
			String amountPln, String rate, LocalDate date, String description) {
		TransactionEntity saved = transactionRepository.saveAndFlush(
				newTransaction(user, category, currency, amount, amountPln, rate, date, description));
		savedTransactionIds.add(saved.getId());
	}

	private static TransactionEntity newTransaction(UserEntity user, CategoryEntity category, SupportedCurrency currency,
			String amount, String amountPln, String rate, LocalDate date, String description) {
		return new TransactionEntity(user.getId(), category, new BigDecimal(amount), currency,
				new BigDecimal(amountPln), new BigDecimal(rate), date, description, TransactionType.EXPENSE,
				Instant.now(FIXED_CLOCK));
	}

}
