package pl.saldo.transaction.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

import pl.saldo.TestcontainersConfiguration;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.security.JwtService;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

// MockMvc does not apply multipart limits, so this test sends real HTTP requests to a running server.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class TransactionImportSizeLimitIntegrationTest {

	private static final int ONE_MEGABYTE = 1024 * 1024;
	private static final String BOUNDARY = "saldo-test-boundary";

	@LocalServerPort
	private int port;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private Clock clock;

	private UserEntity user;

	@BeforeEach
	void createUser() {
		user = userRepository.saveAndFlush(new UserEntity("user-" + UUID.randomUUID() + "@example.com",
				"unused-hash", "Jan", "Kowalski", SupportedCurrency.PLN, Instant.now(clock)));
	}

	@AfterEach
	void deleteUser() {
		jdbcTemplate.update("DELETE FROM users WHERE id = ?", user.getId());
	}

	@Test
	void shouldReturn413ForFileOneByteOverLimit() throws IOException, InterruptedException {
		assertTooLarge(upload(ONE_MEGABYTE + 1));
	}

	@Test
	void shouldReturn413InsteadOfResetForMuchLargerFile() throws IOException, InterruptedException {
		assertTooLarge(upload(5 * ONE_MEGABYTE));
	}

	@Test
	void shouldPassFileOfExactlyOneMegabyteToValidation() throws IOException, InterruptedException {
		HttpResponse<String> response = upload(ONE_MEGABYTE);

		assertThat(response.statusCode()).isEqualTo(400);
	}

	private static void assertTooLarge(HttpResponse<String> response) {
		assertThat(response.statusCode()).isEqualTo(413);
		assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
				type -> assertThat(type).startsWith("application/problem+json"));
		assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo("Za duży plik");
		assertThat(JsonPath.<String>read(response.body(), "$.detail")).isEqualTo("Plik jest za duży (maks. 1 MB)");
	}

	private HttpResponse<String> upload(int fileSize) throws IOException, InterruptedException {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		body.write(("--" + BOUNDARY + "\r\n"
				+ "Content-Disposition: form-data; name=\"file\"; filename=\"big.csv\"\r\n"
				+ "Content-Type: text/csv\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
		body.write("a".repeat(fileSize).getBytes(StandardCharsets.US_ASCII));
		body.write(("\r\n--" + BOUNDARY + "--\r\n").getBytes(StandardCharsets.US_ASCII));
		HttpRequest request = HttpRequest.newBuilder(
				URI.create("http://localhost:" + port + "/api/v1/transactions/import"))
				.header("Authorization", "Bearer " + jwtService.generateToken(user))
				.header("Content-Type", "multipart/form-data; boundary=" + BOUNDARY)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
				.build();
		try (HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()) {
			return client.send(request, HttpResponse.BodyHandlers.ofString());
		}
	}

}
