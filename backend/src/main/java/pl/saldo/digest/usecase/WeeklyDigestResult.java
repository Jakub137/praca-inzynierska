package pl.saldo.digest.usecase;

// sent: e-mail handed to the mail server; skipped: no expenses last week; failed: error for that single user.
public record WeeklyDigestResult(int sent, int skipped, int failed) {

}
