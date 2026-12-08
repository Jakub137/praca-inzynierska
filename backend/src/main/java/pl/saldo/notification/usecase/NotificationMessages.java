package pl.saldo.notification.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;

import pl.saldo.budget.api.BudgetUsageResponse;
import pl.saldo.budget.domain.BudgetStatus;
import pl.saldo.currency.domain.SupportedCurrency;
import pl.saldo.shared.text.MoneyTextFormat;

final class NotificationMessages {

	static final String EXCEEDED_TITLE = "Przekroczony limit";
	static final String WARNING_TITLE = "Limit bliski wyczerpania";
	static final String OVERDUE_TITLE = "Płatność po terminie";
	static final String UPCOMING_TITLE = "Nadchodząca płatność";

	private static final BigDecimal MAX_WARNING_PERCENT = BigDecimal.valueOf(99);

	private NotificationMessages() {
	}

	// A limit used exactly in full is EXCEEDED with nothing above it, so it reads as "100%" (as in T-096).
	static String limit(BudgetUsageResponse usage) {
		BigDecimal overage = usage.spentAmount().subtract(usage.limitAmount());
		if (overage.signum() > 0) {
			return "Limit w kategorii %s przekroczony o %s"
					.formatted(usage.categoryName(), MoneyTextFormat.pln(overage));
		}
		return "Wykorzystano %s%% limitu w kategorii %s".formatted(wholePercent(usage), usage.categoryName());
	}

	static String payment(String name, BigDecimal amount, SupportedCurrency currency, long daysUntilDue) {
		return "%s – płatność %s: %s".formatted(name, when(daysUntilDue), money(amount, currency));
	}

	// Truncated, and capped for warnings: the percentage arrives rounded, so 99.999% comes as 100.00.
	private static String wholePercent(BudgetUsageResponse usage) {
		BigDecimal whole = usage.percentage().setScale(0, RoundingMode.DOWN);
		if (usage.status() == BudgetStatus.WARNING) {
			return whole.min(MAX_WARNING_PERCENT).toPlainString();
		}
		return whole.toPlainString();
	}

	private static String when(long daysUntilDue) {
		if (daysUntilDue == -1) {
			return "zaległa od 1 dnia";
		}
		if (daysUntilDue < 0) {
			return "zaległa od " + -daysUntilDue + " dni";
		}
		if (daysUntilDue == 0) {
			return "dzisiaj";
		}
		if (daysUntilDue == 1) {
			return "jutro";
		}
		return "za " + daysUntilDue + " dni";
	}

	// Recurring payments are not converted to PLN, so a foreign amount keeps its currency code.
	private static String money(BigDecimal amount, SupportedCurrency currency) {
		if (currency == SupportedCurrency.PLN) {
			return MoneyTextFormat.pln(amount);
		}
		return MoneyTextFormat.withSymbol(amount, currency.name());
	}

}
