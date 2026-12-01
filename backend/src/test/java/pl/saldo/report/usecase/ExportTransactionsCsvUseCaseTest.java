package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import pl.saldo.report.domain.InvalidReportQueryException;

@ExtendWith(MockitoExtension.class)
class ExportTransactionsCsvUseCaseTest {

	private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

	@Mock
	private CsvReportGenerator csvReportGenerator;

	@Test
	void shouldBuildFileNameFromGivenRange() {
		CsvReport report = useCase("2026-11-20T10:00:00Z")
				.execute(USER_ID, new TransactionsCsvReportQuery("2026-11-01", "2026-11-30"));

		assertThat(report.fileName()).isEqualTo("saldo_transakcje_2026-11-01_2026-11-30.csv");
	}

	// 23:30 UTC on 30 November is already 1 December in Warsaw.
	@Test
	void shouldUseCurrentMonthInWarsawTimeZoneWhenNoDatesAreGiven() {
		CsvReport report = useCase("2026-11-30T23:30:00Z")
				.execute(USER_ID, new TransactionsCsvReportQuery(null, null));

		assertThat(report.fileName()).isEqualTo("saldo_transakcje_2026-12-01_2026-12-31.csv");
	}

	@Test
	void shouldTouchGeneratorOnlyWhenContentIsWrittenAndPassHalfOpenRange() throws IOException {
		CsvReport report = useCase("2026-11-20T10:00:00Z")
				.execute(USER_ID, new TransactionsCsvReportQuery("2026-10-01", "2026-10-31"));
		then(csvReportGenerator).shouldHaveNoInteractions();
		ByteArrayOutputStream out = new ByteArrayOutputStream();

		report.content().writeTo(out);

		then(csvReportGenerator).should().write(out, USER_ID, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1));
	}

	@Test
	void shouldRejectInvalidRangeBeforeAnythingIsStreamed() {
		assertThatThrownBy(() -> useCase("2026-11-20T10:00:00Z")
				.execute(USER_ID, new TransactionsCsvReportQuery("2026-01-01", null)))
				.isInstanceOf(InvalidReportQueryException.class);

		then(csvReportGenerator).shouldHaveNoInteractions();
	}

	private ExportTransactionsCsvUseCase useCase(String instant) {
		return new ExportTransactionsCsvUseCase(csvReportGenerator,
				Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
	}

}
