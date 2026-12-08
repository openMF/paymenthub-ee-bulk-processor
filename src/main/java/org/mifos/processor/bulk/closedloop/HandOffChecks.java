package org.mifos.processor.bulk.closedloop;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.mifos.processor.bulk.config.Program;
import org.mifos.processor.bulk.schema.RejectedPayee;
import org.mifos.processor.bulk.schema.Transaction;
import org.mifos.processor.bulk.utility.Amounts;

/**
 * The checks the programme role makes before it hands a CLOSEDLOOP crediting batch to the bank that pays it (PHEE-486,
 * GovStack Payments BB 9.1.2 and 9.1.3 step 2). Each payee's account at that bank must exist, be active and accept
 * credits: a row that fails is rejected with its reason and left out, so the funds check covers only payable rows.
 * Then, for a programme's batch, the programme's account at the bank must hold the payable rows' total; if it doesn't,
 * or the programme has no account there, or its balance can't be read, the whole crediting batch is rejected. A row can
 * still fail when it posts (the account changed in between); it then comes back failed and nothing moves.
 */
public final class HandOffChecks {

    private HandOffChecks() {}

    /** The rows to hand off, and the ones rejected with their reasons. */
    public record Result(List<Transaction> payable, List<RejectedPayee> rejected) {
    }

    /**
     * @param programme
     *            the programme the batch pays for, or null for a batch that isn't a programme's (each row then pays
     *            from its own payer, and no funds check is made)
     * @param programmeAccount
     *            the programme's account at the bank; null when it has none there
     */
    public static Result check(List<Transaction> rows, String bank, Program programme, Program.Account programmeAccount,
            BankAccounts accounts) {
        List<Transaction> payable = new ArrayList<>();
        List<RejectedPayee> rejected = new ArrayList<>();
        if (programme != null && programmeAccount == null) {
            rows.forEach(row -> rejected.add(rejection(row, "AG01", "The programme " + programme.getId() + " has no account at " + bank)));
            return new Result(payable, rejected);
        }
        for (Transaction row : rows) {
            AccountCheck check = accounts.status(bank, row.getPayeeIdentifierType(), row.getPayeeIdentifier());
            switch (check.outcome()) {
                case NOT_FOUND -> rejected.add(rejection(row, "AC01", "The payee has no account at " + bank));
                case CLOSED -> rejected.add(rejection(row, "AC04", "The payee's account at " + bank + " is closed"));
                case NOT_ACTIVE ->
                    rejected.add(rejection(row, "AC06", "The payee's account at " + bank + " isn't active (" + check.status() + ")"));
                case BLOCKED -> rejected.add(rejection(row, "AC06", "The payee's account at " + bank + " is blocked for credits"));
                case CAN_RECEIVE, UNAVAILABLE -> payable.add(row);
            }
        }
        if (programme == null || payable.isEmpty()) {
            return new Result(payable, rejected);
        }
        BigDecimal total = Amounts.sum(payable);
        Optional<BigDecimal> available = accounts.availableBalance(bank, programmeAccount.getIdentifierType(),
                programmeAccount.getIdentifierValue());
        String shortfall = available.isEmpty() ? "The programme account's balance at " + bank + " couldn't be read"
                : available.get().compareTo(total) < 0
                        ? "Insufficient funds in the programme account at " + bank + ": " + available.get().toPlainString() + " available, "
                                + total.toPlainString() + " needed"
                        : null;
        if (shortfall != null) {
            payable.forEach(row -> rejected.add(rejection(row, "AM04", shortfall)));
            return new Result(List.of(), rejected);
        }
        return new Result(payable, rejected);
    }

    private static RejectedPayee rejection(Transaction row, String reasonCode, String reason) {
        return new RejectedPayee(row.getRequestId(), row.getPayeeIdentifier(), "RJCT", reasonCode, reason, row.getAmount(),
                row.getCurrency());
    }
}
