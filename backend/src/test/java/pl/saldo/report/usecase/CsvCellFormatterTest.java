package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class CsvCellFormatterTest {

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"184.5       | 184,50",
			"12.05       | 12,05",
			"0.05        | 0,05",
			"1234567.89  | 1234567,89"
	})
	void shouldFormatMoneyWithDecimalCommaTwoPlacesAndNoThousandsSeparator(String value, String expected) {
		assertThat(CsvCellFormatter.money(new BigDecimal(value))).isEqualTo(expected);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"4.215  | 4,2150",
			"1.0000 | 1,0000"
	})
	void shouldFormatRateWithDecimalCommaAndFourPlaces(String value, String expected) {
		assertThat(CsvCellFormatter.rate(new BigDecimal(value))).isEqualTo(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "=SUM(A1)", "+48 600 100 200", "-1", "@cmd", "\tx", "\rx" })
	void shouldPrefixTextStartingWithFormulaCharacterWithApostrophe(String value) {
		assertThat(CsvCellFormatter.text(value)).isEqualTo("'" + value);
	}

	@ParameterizedTest
	@ValueSource(strings = { "Zakupy", "Żółć gęślą jaźń", "a=b", "5 zł" })
	void shouldKeepOrdinaryTextUnchanged(String value) {
		assertThat(CsvCellFormatter.text(value)).isEqualTo(value);
	}

	@ParameterizedTest
	@NullAndEmptySource
	void shouldReturnEmptyStringForNullOrEmptyText(String value) {
		assertThat(CsvCellFormatter.text(value)).isEmpty();
	}

}
