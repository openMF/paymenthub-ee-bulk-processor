package org.mifos.processor.bulk.utility;

import java.math.BigDecimal;
import java.util.List;
import org.mifos.processor.bulk.schema.Transaction;

/**
 * Transaction amounts as {@link BigDecimal}. Amounts in a batch file are decimal strings such as {@code "10.50"}; they
 * were parsed with {@code Long.parseLong}, {@code Integer.parseInt} or {@code Double.parseDouble}, so a decimal amount
 * failed a batch, was left out of a total, or was summed inexactly.
 */
public final class Amounts {

    private Amounts() {}

    /**
     * The transaction's amount.
     *
     * @throws IllegalArgumentException
     *             naming the row, if the amount is missing or not a number
     */
    public static BigDecimal of(Transaction transaction) {
        String raw = transaction.getAmount();
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(describe(transaction) + " has no amount");
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(describe(transaction) + ": amount '" + raw + "' is not a number", e);
        }
    }

    /**
     * The exact sum of the transactions' amounts.
     *
     * @throws IllegalArgumentException
     *             naming the first row whose amount is missing or not a number
     */
    public static BigDecimal sum(List<Transaction> transactions) {
        BigDecimal total = BigDecimal.ZERO;
        for (Transaction transaction : transactions) {
            total = total.add(of(transaction));
        }
        return total;
    }

    private static String describe(Transaction transaction) {
        return "transaction row " + transaction.getId()
                + (transaction.getRequestId() == null ? "" : " (request " + transaction.getRequestId() + ")");
    }
}
