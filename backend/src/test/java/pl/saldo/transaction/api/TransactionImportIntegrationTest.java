package pl.saldo.transaction.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.category.infrastructure.CategoryRepository;
import pl.saldo.currency.domain.ExchangeRateProvider;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.report.usecase.CsvReportGenerator;
import pl.saldo.shared.security.JwtService;
import pl.saldo.transaction.domain.TransactionEntity;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

// Deliberately NOT @Transactional: the rollback of the import can only be observed when it really commits or not.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TransactionImportIntegrationTest {

	private static final String IMPORT_URI = "/api/v1/transactions/import";
	private static final LocalDate DATE = LocalDate.of(2026, 11, 10);
	private static final String EUR_RATE = "4.3217";
	private static final String HEADER = "Date;Type;Category;Description;Original Amount;Currency\r\n";

	@MockitoBean(name = "exchangeRateProvider")
	ExchangeRateProvider exchangeRateProvider;

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private TransactionRepository transactionRepository;

	@Autowired
	private CsvReportGenerator csvReportGenerator;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private Clock clock;

	private final List<UUID> createdUserIds = new ArrayList<>();

	@BeforeEach
	void stubRates() {
		when(exchangeRateProvider.getRate(SupportedCurrency.PLN, DATE)).thenReturn(BigDecimal.ONE);
		when(exchangeRateProvider.getRate(SupportedCurrency.EUR, DATE)).thenReturn(new BigDecimal(EUR_RATE));
	}

	@AfterEach
	void cleanUp() {
		jdbcTemplate.execute("DROP TRIGGER IF EXISTS trg_fail_on_boom ON transactions");
		jdbcTemplate.execute("DROP FUNCTION IF EXISTS fail_on_boom()");
		createdUserIds.forEach(id -> jdbcTemplate.update("DELETE FROM users WHERE id = ?", id));
	}

	@Test
	void shouldImportFileProducedByExportWithoutAnyDifference() throws IOException {
		UserEntity user = createUser();
		CategoryEntity own = categoryRepository.saveAndFlush(
				new CategoryEntity(user.getId(), "-Hobby", "tag", TransactionType.EXPENSE));
		CategoryEntity salary = systemCategory("Wynagrodzenie");
		save(user, own, "123.45", SupportedCurrency.EUR, EUR_RATE, "533.51", "=SUMA(A1)", TransactionType.EXPENSE);
		save(user, own, "10.00", SupportedCurrency.PLN, "1.0000", "10.00", "Zażółć; \"gęślą\"",
				TransactionType.EXPENSE);
		save(user, salary, "5000.00", SupportedCurrency.PLN, "1.0000", "5000.00", null, TransactionType.INCOME);
		List<String> before = storedRows(user);
		ByteArrayOutputStream export = new ByteArrayOutputStream();
		csvReportGenerator.write(export, user.getId(), DATE, DATE.plusDays(1));
		jdbcTemplate.update("DELETE FROM transactions WHERE user_id = ?", user.getId());

		MvcTestResult result = importCsv(user, export.toByteArray());

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.importedCount").isEqualTo(3);
		assertThat(storedRows(user)).containsExactlyElementsOf(before);
	}

	@Test
	void shouldNotUseCategoryOfAnotherUser() {
		UserEntity user = createUser();
		UserEntity other = createUser();
		categoryRepository.saveAndFlush(
				new CategoryEntity(other.getId(), "Cudza", "tag", TransactionType.EXPENSE));

		MvcTestResult result = importCsv(user, csv("2026-11-10;EXPENSE;Cudza;;1,00;PLN\r\n"));

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(storedRows(user)).singleElement().asString().contains("|Inne wydatki|");
	}

	@Test
	void shouldReturn400AndSaveNothingWhenOneRowIsInvalid() {
		UserEntity user = createUser();

		MvcTestResult result = importCsv(user, csv(
				"2026-11-10;EXPENSE;Transport;;1,00;PLN\r\n2026-11-10;EXPENSE;Transport;;abc;PLN\r\n"));

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.rowErrors[0].row").isEqualTo(3);
		assertThat(storedRows(user)).isEmpty();
	}

	@Test
	void shouldRollBackWholeImportWhenSavingFailsInTheMiddle() {
		UserEntity user = createUser();
		// A database trigger forces a real failure on the second insert, after the first one has been sent.
		jdbcTemplate.execute("""
				CREATE FUNCTION fail_on_boom() RETURNS trigger LANGUAGE plpgsql AS $$
				BEGIN
					IF NEW.description = 'BOOM' THEN RAISE EXCEPTION 'forced failure'; END IF;
					RETURN NEW;
				END $$""");
		jdbcTemplate.execute("CREATE TRIGGER trg_fail_on_boom BEFORE INSERT ON transactions "
				+ "FOR EACH ROW EXECUTE FUNCTION fail_on_boom()");

		MvcTestResult result = importCsv(user, csv("2026-11-10;EXPENSE;Transport;A;1,00;PLN\r\n"
				+ "2026-11-10;EXPENSE;Transport;BOOM;2,00;PLN\r\n"
				+ "2026-11-10;EXPENSE;Transport;C;3,00;PLN\r\n"));

		assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(storedRows(user)).isEmpty();
	}

	@Test
	void shouldReturn401WithoutToken() {
		MvcTestResult result = mvc.post().uri(IMPORT_URI)
				.multipart()
				.file(new MockMultipartFile("file", "a.csv", "text/csv", csv("")))
				.exchange();

		assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
	}

	private MvcTestResult importCsv(UserEntity user, byte[] content) {
		return mvc.post().uri(IMPORT_URI)
				.multipart()
				.file(new MockMultipartFile("file", "transakcje.csv", "text/csv", content))
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user))
				.exchange();
	}

	private static byte[] csv(String rows) {
		return (HEADER + rows).getBytes(StandardCharsets.UTF_8);
	}

	private List<String> storedRows(UserEntity user) {
		return jdbcTemplate.queryForList("""
				SELECT concat_ws('|', t.transaction_date, t.type, c.name, coalesce(t.description, '<null>'),
					t.amount, t.currency, t.exchange_rate, t.amount_pln)
				FROM transactions t JOIN categories c ON c.id = t.category_id
				WHERE t.user_id = ? ORDER BY t.amount""", String.class, user.getId());
	}

	private UserEntity createUser() {
		UserEntity user = userRepository.saveAndFlush(new UserEntity(
				"user-" + UUID.randomUUID() + "@example.com", "unused-hash", "Jan", "Kowalski",
				SupportedCurrency.PLN, Instant.now(clock)));
		createdUserIds.add(user.getId());
		return user;
	}

	private CategoryEntity systemCategory(String name) {
		return categoryRepository.findAll().stream()
				.filter(category -> category.getUserId() == null && category.getName().equals(name))
				.findFirst()
				.orElseThrow();
	}

	private void save(UserEntity user, CategoryEntity category, String amount, SupportedCurrency currency, String rate,
			String amountPln, String description, TransactionType type) {
		transactionRepository.saveAndFlush(new TransactionEntity(user.getId(), category, new BigDecimal(amount),
				currency, new BigDecimal(amountPln), new BigDecimal(rate), DATE, description, type,
				Instant.now(clock)));
	}

}
