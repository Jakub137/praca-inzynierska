package pl.saldo.report.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pl.saldo.shared.config.BusinessTime;
import pl.saldo.transaction.domain.TransactionType;
import pl.saldo.transaction.infrastructure.CategoryExpenseTotal;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.transaction.infrastructure.TypeTotal;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class ExportMonthlyPdfUseCase {

	private static final String FILE_NAME_PREFIX = "raport_";
	private static final String FILE_NAME_SUFFIX = ".pdf";
	// Internal message only: the client sees the generic Polish 401 text from GlobalExceptionHandler.
	private static final String USER_NOT_FOUND = "Authenticated user no longer exists";
	private static final int AMOUNT_SCALE = 2;
	private static final int PERCENTAGE_SCALE = 2;
	private static final BigDecimal PERCENT_BASE = BigDecimal.valueOf(100);
	private static final Comparator<CategoryExpenseTotal> LARGEST_FIRST = Comparator
			.comparing(CategoryExpenseTotal::total, Comparator.reverseOrder())
			.thenComparing(CategoryExpenseTotal::categoryName)
			.thenComparing(CategoryExpenseTotal::categoryId);

	private final UserRepository userRepository;
	private final TransactionRepository transactionRepository;
	private final PdfReportGenerator pdfReportGenerator;
	private final Clock clock;

	public ExportMonthlyPdfUseCase(UserRepository userRepository, TransactionRepository transactionRepository,
			PdfReportGenerator pdfReportGenerator, Clock clock) {
		this.userRepository = userRepository;
		this.transactionRepository = transactionRepository;
		this.pdfReportGenerator = pdfReportGenerator;
		this.clock = clock;
	}

	// userId comes only from the token. The month is validated first, so a bad request touches nothing.
	@Transactional(readOnly = true)
	public PdfReport execute(UUID userId, MonthlyReportQuery query) {
		YearMonth month = query.resolveMonth(YearMonth.now(clock.withZone(BusinessTime.ZONE)));
		UserEntity user = userRepository.findById(userId)
				.orElseThrow(() -> new InsufficientAuthenticationException(USER_NOT_FOUND));
		LocalDate startDate = month.atDay(1);
		// The repository takes a half-open range, so the end is the first day of the next month.
		LocalDate endDate = month.plusMonths(1).atDay(1);
		List<CategoryExpenseTotal> expenseTotals =
				transactionRepository.sumAllExpensesByCategory(userId, startDate, endDate);
		BigDecimal income = incomeOf(transactionRepository.sumByTypeBetween(userId, startDate, endDate));
		MonthlyReportData data = toReportData(user, month, income, expenseTotals);
		return new PdfReport(fileName(month), pdfReportGenerator.generate(data));
	}

	private static MonthlyReportData toReportData(
			UserEntity user, YearMonth month, BigDecimal income, List<CategoryExpenseTotal> expenseTotals) {
		// Expenses are the sum of the listed categories, so the total always matches the table.
		BigDecimal expenses = scaled(expenseTotals.stream()
				.map(CategoryExpenseTotal::total)
				.reduce(BigDecimal.ZERO, BigDecimal::add));
		BigDecimal balance = income.subtract(expenses);
		List<MonthlyReportData.CategoryLine> categories = expenseTotals.stream()
				.sorted(LARGEST_FIRST)
				.map(total -> toLine(total, expenses))
				.toList();
		return new MonthlyReportData(
				user.getFirstName() + " " + user.getLastName(),
				month, income, expenses, balance, savingsRate(income, balance), categories);
	}

	private static BigDecimal incomeOf(List<TypeTotal> totals) {
		return scaled(totals.stream()
				.filter(total -> total.type() == TransactionType.INCOME)
				.map(TypeTotal::total)
				.findFirst()
				.orElse(BigDecimal.ZERO));
	}

	// Balance as a percentage of income; null when there is no income. A negative rate is valid (overspending).
	private static BigDecimal savingsRate(BigDecimal income, BigDecimal balance) {
		if (income.signum() == 0) {
			return null;
		}
		return balance.multiply(PERCENT_BASE).divide(income, PERCENTAGE_SCALE, RoundingMode.HALF_UP);
	}

	// Called only for existing rows, and every amount_pln is positive (database CHECK), so expenses is not zero.
	private static MonthlyReportData.CategoryLine toLine(CategoryExpenseTotal total, BigDecimal expenses) {
		return new MonthlyReportData.CategoryLine(
				total.categoryName(),
				scaled(total.total()),
				total.total().multiply(PERCENT_BASE).divide(expenses, PERCENTAGE_SCALE, RoundingMode.HALF_UP));
	}

	private static BigDecimal scaled(BigDecimal amount) {
		return amount.setScale(AMOUNT_SCALE, RoundingMode.UNNECESSARY);
	}

	private static String fileName(YearMonth month) {
		return FILE_NAME_PREFIX + month + FILE_NAME_SUFFIX;
	}

}
