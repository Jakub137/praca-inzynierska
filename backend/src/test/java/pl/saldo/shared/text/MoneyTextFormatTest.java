package pl.saldo.shared.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class MoneyTextFormatTest {

	@Test
	void shouldFormatMoneyWithPolishSeparatorsAndNoBreakSpaces() {
		assertThat(MoneyTextFormat.pln(new BigDecimal("1234.50"))).isEqualTo("1\u00A0234,50\u00A0zł");
	}

	@Test
	void shouldFormatNegativeMoney() {
		assertThat(MoneyTextFormat.pln(new BigDecimal("-100.00"))).isEqualTo("-100,00\u00A0zł");
	}

	@Test
	void shouldFormatZeroWithTwoDecimals() {
		assertThat(MoneyTextFormat.pln(new BigDecimal("0.00"))).isEqualTo("0,00\u00A0zł");
	}

	@Test
	void shouldFormatForeignCurrencyWithItsCode() {
		assertThat(MoneyTextFormat.withSymbol(new BigDecimal("10"), "EUR")).isEqualTo("10,00\u00A0EUR");
	}

}
