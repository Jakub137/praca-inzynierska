package pl.saldo.report.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

class PdfReportGeneratorTest {

	private static final int MANY_CATEGORIES = 120;

	private final PdfReportGenerator generator = new PdfReportGenerator();

	@Test
	void shouldWriteHeaderAndSummary() throws IOException {
		byte[] pdf = generator.generate(data(
				"Jakub Janiec", List.of(line("Żywność", "1200.00", "80.00"), line("Rozrywka", "300.00", "20.00")),
				new BigDecimal("70.00")));

		assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
		String text = extractText(pdf);
		assertThat(text).contains("Zestawienie Finansowe Saldo", "Okres: 01.11.2026 - 30.11.2026",
				"Wygenerowano dla: Jakub Janiec", "Przychody", "5 000,00 zł", "Wydatki", "1 500,00 zł", "Bilans",
				"3 500,00 zł", "Stopa oszczędności", "70,00%");
	}

	@Test
	void shouldKeepPolishCharactersReadable() throws IOException {
		byte[] pdf = generator.generate(data(
				"Zażółć Gęślą", List.of(line("ąęłńóśźż ĄĘŁŃÓŚŹŻ", "1500.00", "100.00")), new BigDecimal("70.00")));

		assertThat(extractText(pdf)).contains("Zażółć Gęślą", "ąęłńóśźż ĄĘŁŃÓŚŹŻ");
	}

	@Test
	void shouldListCategoriesWithAmountAndShare() throws IOException {
		byte[] pdf = generator.generate(data(
				"Jakub Janiec", List.of(line("Żywność", "1200.00", "80.00"), line("Rozrywka", "300.00", "20.00")),
				new BigDecimal("70.00")));

		assertThat(extractText(pdf)).contains("Wydatki według kategorii", "Kategoria", "Kwota", "Udział",
				"Żywność", "1 200,00 zł", "80,00%", "Rozrywka", "300,00 zł", "20,00%");
	}

	@Test
	void shouldShowNoExpensesMessageWhenThereAreNoCategories() throws IOException {
		byte[] pdf = generator.generate(data("Jakub Janiec", List.of(), new BigDecimal("70.00")));

		assertThat(extractText(pdf)).contains("Brak wydatków w tym okresie.").doesNotContain("Udział");
	}

	@Test
	void shouldShowNoIncomeTextWhenSavingsRateIsUndefined() throws IOException {
		byte[] pdf = generator.generate(data("Jakub Janiec", List.of(), null));

		assertThat(extractText(pdf)).contains("Stopa oszczędności", "brak przychodów");
	}

	@Test
	void shouldSpanSeveralPagesForManyCategories() throws IOException {
		List<MonthlyReportData.CategoryLine> lines = IntStream.range(0, MANY_CATEGORIES)
				.mapToObj(index -> line("Kategoria " + index, "1.00", "0.83"))
				.toList();

		byte[] pdf = generator.generate(data("Jakub Janiec", lines, new BigDecimal("70.00")));

		PdfReader reader = new PdfReader(pdf);
		try {
			assertThat(reader.getNumberOfPages()).isGreaterThan(1);
		}
		finally {
			reader.close();
		}
		assertThat(extractText(pdf)).contains("Kategoria 0", "Kategoria " + (MANY_CATEGORIES - 1));
	}

	private static MonthlyReportData data(
			String ownerName, List<MonthlyReportData.CategoryLine> categories, BigDecimal savingsRate) {
		return new MonthlyReportData(ownerName, YearMonth.of(2026, 11), new BigDecimal("5000.00"),
				new BigDecimal("1500.00"), new BigDecimal("3500.00"), savingsRate, categories);
	}

	private static MonthlyReportData.CategoryLine line(String name, String amount, String share) {
		return new MonthlyReportData.CategoryLine(name, new BigDecimal(amount), new BigDecimal(share));
	}

	// All pages joined. The extractor writes a no-break space as two spaces, so every run of spaces and
	// no-break spaces becomes one space; the exact characters are checked in ReportTextFormatTest.
	private static String extractText(byte[] pdf) throws IOException {
		PdfReader reader = new PdfReader(pdf);
		try {
			PdfTextExtractor extractor = new PdfTextExtractor(reader);
			StringBuilder text = new StringBuilder();
			for (int page = 1; page <= reader.getNumberOfPages(); page++) {
				text.append(extractor.getTextFromPage(page)).append('\n');
			}
			return text.toString().replaceAll("[ \u00A0]+", " ");
		}
		finally {
			reader.close();
		}
	}

}
