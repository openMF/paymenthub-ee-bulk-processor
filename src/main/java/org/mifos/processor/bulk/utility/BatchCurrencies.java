package org.mifos.processor.bulk.utility;

import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The currencies in a batch file. A batch holds one currency: its totals are only meaningful in one, and the operations
 * database stores one per batch (PHEE-529).
 */
public final class BatchCurrencies {

    private static final CsvMapper CSV = new CsvMapper();

    private BatchCurrencies() {}

    /** The distinct values of the file's {@code currency} column, trimmed and upper-cased; blanks are left out. */
    public static Set<String> in(File file) throws IOException {
        Set<String> currencies = new TreeSet<>();
        try (MappingIterator<Map<String, String>> rows = CSV.readerForMapOf(String.class).with(CsvSchema.emptySchema().withHeader())
                .readValues(file)) {
            while (rows.hasNext()) {
                String currency = rows.next().get("currency");
                if (currency != null && !currency.isBlank()) {
                    currencies.add(currency.trim().toUpperCase(java.util.Locale.ROOT));
                }
            }
        }
        return currencies;
    }

    /** The 400 description for a file with more than one currency, or null when it has at most one. */
    public static String mixedCurrencyError(File file) throws IOException {
        Set<String> currencies = in(file);
        if (currencies.size() <= 1) {
            return null;
        }
        return "The file has amounts in more than one currency (" + String.join(", ", currencies)
                + "). A batch must be in one currency: send one file per currency.";
    }
}
