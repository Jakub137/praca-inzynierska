package pl.saldo.report.usecase;

import java.io.IOException;
import java.io.OutputStream;

// The content is written later, on the thread that streams the response, so it must not depend on the request.
public record CsvReport(String fileName, Content content) {

	@FunctionalInterface
	public interface Content {

		void writeTo(OutputStream out) throws IOException;

	}

}
