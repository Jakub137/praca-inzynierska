package pl.saldo.transaction.usecase;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import pl.saldo.category.domain.CategoryEntity;
import pl.saldo.transaction.domain.TransactionType;

// Categories available to one user, looked up by name and type (that pair is unique for a user).
final class ImportCategories {

	// Names of the system categories from the V2.1 seed.
	private static final String OTHER_EXPENSE = "Inne wydatki";
	private static final String OTHER_INCOME = "Inne przychody";

	private record Key(String name, TransactionType type) {

		static Key of(String name, TransactionType type) {
			return new Key(name.toUpperCase(Locale.ROOT), type);
		}

	}

	private final Map<Key, CategoryEntity> categories;

	private ImportCategories(Map<Key, CategoryEntity> categories) {
		this.categories = categories;
	}

	static ImportCategories of(List<CategoryEntity> accessible) {
		return new ImportCategories(accessible.stream().collect(Collectors.toMap(
				category -> Key.of(category.getName(), category.getType()),
				Function.identity(),
				(first, second) -> first)));
	}

	CategoryEntity resolve(String name, TransactionType type) {
		CategoryEntity category = categories.get(Key.of(name, type));
		if (category != null) {
			return category;
		}
		String fallback = type == TransactionType.INCOME ? OTHER_INCOME : OTHER_EXPENSE;
		return Objects.requireNonNull(categories.get(Key.of(fallback, type)), "Missing system category " + fallback);
	}

}
