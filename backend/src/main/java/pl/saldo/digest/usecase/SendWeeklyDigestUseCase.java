package pl.saldo.digest.usecase;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import pl.saldo.shared.config.BusinessTime;
import pl.saldo.shared.mail.HtmlEmailSender;
import pl.saldo.shared.text.MoneyTextFormat;
import pl.saldo.transaction.infrastructure.CategoryExpenseTotal;
import pl.saldo.transaction.infrastructure.TransactionRepository;
import pl.saldo.user.domain.UserEntity;
import pl.saldo.user.infrastructure.UserRepository;

@Service
public class SendWeeklyDigestUseCase {

	private static final Logger log = LoggerFactory.getLogger(SendWeeklyDigestUseCase.class);
	private static final String TEMPLATE = "email/weekly-digest";
	private static final String SUBJECT_PREFIX = "Saldo: podsumowanie tygodnia ";
	private static final int TOP_CATEGORIES = 3;
	private static final int AMOUNT_SCALE = 2;
	private static final Comparator<CategoryExpenseTotal> LARGEST_FIRST = Comparator
			.comparing(CategoryExpenseTotal::total, Comparator.reverseOrder())
			.thenComparing(CategoryExpenseTotal::categoryName)
			.thenComparing(CategoryExpenseTotal::categoryId);

	private final UserRepository userRepository;
	private final TransactionRepository transactionRepository;
	private final HtmlEmailSender emailSender;
	private final Clock clock;

	public SendWeeklyDigestUseCase(UserRepository userRepository, TransactionRepository transactionRepository,
			HtmlEmailSender emailSender, Clock clock) {
		this.userRepository = userRepository;
		this.transactionRepository = transactionRepository;
		this.emailSender = emailSender;
		this.clock = clock;
	}

	// Not transactional on purpose: no database transaction stays open while the SMTP server is slow.
	public WeeklyDigestResult execute() {
		WeeklyDigestPeriod period = WeeklyDigestPeriod.previousWeek(LocalDate.now(clock.withZone(BusinessTime.ZONE)));
		int sent = 0;
		int skipped = 0;
		int failed = 0;
		for (UserEntity user : userRepository.findByWeeklyEmailDigestEnabledTrueOrderByIdAsc()) {
			try {
				if (sendTo(user, period)) {
					sent++;
					continue;
				}
				skipped++;
			}
			catch (RuntimeException exception) {
				failed++;
				// Only the id and the exception type: mail exceptions can carry the recipient's address.
				log.error("Weekly digest failed for user {}: {}", user.getId(), exception.getClass().getSimpleName());
			}
		}
		log.info("Weekly digest for {}: sent={}, skipped={}, failed={}",
				DigestTextFormat.period(period), sent, skipped, failed);
		return new WeeklyDigestResult(sent, skipped, failed);
	}

	// Returns false when the user spent nothing in the period (no e-mail is sent).
	private boolean sendTo(UserEntity user, WeeklyDigestPeriod period) {
		List<CategoryExpenseTotal> totals =
				transactionRepository.sumAllExpensesByCategory(user.getId(), period.start(), period.endExclusive());
		if (totals.isEmpty()) {
			return false;
		}
		emailSender.send(user.getEmail(), SUBJECT_PREFIX + DigestTextFormat.period(period), TEMPLATE,
				templateVariables(user, period, totals));
		return true;
	}

	private static Map<String, Object> templateVariables(
			UserEntity user, WeeklyDigestPeriod period, List<CategoryExpenseTotal> totals) {
		// Expenses are the sum of the listed categories, so the total always matches the table (as in T-081).
		BigDecimal expenses = totals.stream()
				.map(CategoryExpenseTotal::total)
				.reduce(BigDecimal.ZERO, BigDecimal::add)
				.setScale(AMOUNT_SCALE, RoundingMode.UNNECESSARY);
		List<DigestCategoryLine> topCategories = totals.stream()
				.sorted(LARGEST_FIRST)
				.limit(TOP_CATEGORIES)
				.map(total -> new DigestCategoryLine(total.categoryName(), MoneyTextFormat.pln(total.total())))
				.toList();
		return Map.of(
				"firstName", user.getFirstName(),
				"period", DigestTextFormat.period(period),
				"totalExpenses", MoneyTextFormat.pln(expenses),
				"categories", topCategories);
	}

}
