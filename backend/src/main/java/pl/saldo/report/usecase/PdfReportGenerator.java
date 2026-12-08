package pl.saldo.report.usecase;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import org.librepdf.openpdf.fonts.Liberation;
import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import pl.saldo.shared.text.MoneyTextFormat;

@Service
public class PdfReportGenerator {

	private static final String TITLE = "Zestawienie Finansowe Saldo";
	private static final String NO_INCOME_TEXT = "brak przychodów";
	private static final String NO_EXPENSES_TEXT = "Brak wydatków w tym okresie.";
	private static final int TITLE_SIZE = 20;
	private static final int HEADING_SIZE = 13;
	private static final int BODY_SIZE = 10;
	private static final float SPACING = 12f;
	private static final float CELL_PADDING = 5f;
	private static final float FULL_WIDTH_PERCENT = 100f;
	private static final float[] SUMMARY_WIDTHS = { 3f, 2f };
	private static final float[] CATEGORY_WIDTHS = { 5f, 3f, 2f };

	// Liberation Sans is loaded from the classpath (Identity-H), so Polish characters do not depend on the machine.
	private record Styles(Font title, Font heading, Font body, Font bold) {

	}

	public byte[] generate(MonthlyReportData data) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document document = new Document(PageSize.A4);
		try {
			PdfWriter.getInstance(document, out);
			document.addTitle(TITLE);
			document.open();
			addContent(document, data, createStyles());
			document.close();
		}
		catch (DocumentException | IOException ex) {
			throw new IllegalStateException("Generating the PDF report failed", ex);
		}
		return out.toByteArray();
	}

	private static Styles createStyles() throws IOException {
		return new Styles(
				Liberation.SANS_BOLD.create(TITLE_SIZE),
				Liberation.SANS_BOLD.create(HEADING_SIZE),
				Liberation.SANS.create(BODY_SIZE),
				Liberation.SANS_BOLD.create(BODY_SIZE));
	}

	private static void addContent(Document document, MonthlyReportData data, Styles styles)
			throws DocumentException {
		document.add(new Paragraph(TITLE, styles.title()));
		document.add(new Paragraph("Okres: " + ReportTextFormat.period(data.month()), styles.body()));
		document.add(new Paragraph("Wygenerowano dla: " + data.ownerName(), styles.body()));
		document.add(heading("Podsumowanie", styles));
		document.add(summaryTable(data, styles));
		document.add(heading("Wydatki według kategorii", styles));
		if (data.categories().isEmpty()) {
			document.add(new Paragraph(NO_EXPENSES_TEXT, styles.body()));
			return;
		}
		document.add(categoryTable(data, styles));
	}

	private static Paragraph heading(String text, Styles styles) {
		Paragraph heading = new Paragraph(text, styles.heading());
		heading.setSpacingBefore(SPACING);
		heading.setSpacingAfter(SPACING / 2);
		return heading;
	}

	private static PdfPTable summaryTable(MonthlyReportData data, Styles styles) throws DocumentException {
		PdfPTable table = newTable(SUMMARY_WIDTHS);
		addSummaryRow(table, "Przychody", MoneyTextFormat.pln(data.income()), styles);
		addSummaryRow(table, "Wydatki", MoneyTextFormat.pln(data.expenses()), styles);
		addSummaryRow(table, "Bilans", MoneyTextFormat.pln(data.balance()), styles);
		addSummaryRow(table, "Stopa oszczędności", savingsRateText(data), styles);
		return table;
	}

	private static String savingsRateText(MonthlyReportData data) {
		return data.savingsRate() == null ? NO_INCOME_TEXT : ReportTextFormat.percent(data.savingsRate());
	}

	private static void addSummaryRow(PdfPTable table, String label, String value, Styles styles) {
		table.addCell(cell(label, styles.body(), Element.ALIGN_LEFT));
		table.addCell(cell(value, styles.bold(), Element.ALIGN_RIGHT));
	}

	private static PdfPTable categoryTable(MonthlyReportData data, Styles styles) throws DocumentException {
		PdfPTable table = newTable(CATEGORY_WIDTHS);
		table.addCell(cell("Kategoria", styles.bold(), Element.ALIGN_LEFT));
		table.addCell(cell("Kwota", styles.bold(), Element.ALIGN_RIGHT));
		table.addCell(cell("Udział", styles.bold(), Element.ALIGN_RIGHT));
		// The header row is repeated on every page the table spans.
		table.setHeaderRows(1);
		for (MonthlyReportData.CategoryLine line : data.categories()) {
			table.addCell(cell(line.name(), styles.body(), Element.ALIGN_LEFT));
			table.addCell(cell(MoneyTextFormat.pln(line.amount()), styles.body(), Element.ALIGN_RIGHT));
			table.addCell(cell(ReportTextFormat.percent(line.share()), styles.body(), Element.ALIGN_RIGHT));
		}
		return table;
	}

	private static PdfPTable newTable(float[] relativeWidths) throws DocumentException {
		PdfPTable table = new PdfPTable(relativeWidths.length);
		table.setWidthPercentage(FULL_WIDTH_PERCENT);
		table.setWidths(relativeWidths);
		return table;
	}

	private static PdfPCell cell(String text, Font font, int alignment) {
		PdfPCell cell = new PdfPCell(new Phrase(text, font));
		cell.setHorizontalAlignment(alignment);
		cell.setPadding(CELL_PADDING);
		return cell;
	}

}
