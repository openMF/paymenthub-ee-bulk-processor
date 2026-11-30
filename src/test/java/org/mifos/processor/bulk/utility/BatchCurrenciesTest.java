package org.mifos.processor.bulk.utility;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** PHEE-529: a batch file holds one currency. */
class BatchCurrenciesTest {

    private static final String HEADER = "id,request_id,payment_mode,payee_identifier_type,payee_identifier,amount,currency,note\n";

    @TempDir
    Path dir;

    @Test
    void oneCurrencyIsAccepted() throws IOException {
        File file = csv(HEADER + "0,r0,closedloop,MSISDN,0495822412,10.50,USD,x\n1,r1,closedloop,MSISDN,0495822413,16.25,usd ,y\n");

        assertEquals(Set.of("USD"), BatchCurrencies.in(file));
        assertNull(BatchCurrencies.mixedCurrencyError(file));
    }

    @Test
    void twoCurrenciesAreRejectedWithBothNamed() throws IOException {
        File file = csv(HEADER + "0,r0,closedloop,MSISDN,0495822412,10,USD,x\n1,r1,closedloop,MSISDN,0495822413,1000,KES,y\n");

        assertEquals("The file has amounts in more than one currency (KES, USD). A batch must be in one currency: "
                + "send one file per currency.", BatchCurrencies.mixedCurrencyError(file));
    }

    /** A note with a comma in it is quoted; splitting the line on commas would read the wrong column. */
    @Test
    void aQuotedCommaDoesNotShiftTheCurrencyColumn() throws IOException {
        File file = csv(HEADER + "0,r0,closedloop,MSISDN,0495822412,10,USD,\"rent, May\"\n1,r1,closedloop,MSISDN,0495822413,5,USD,x\n");

        assertNull(BatchCurrencies.mixedCurrencyError(file));
    }

    @Test
    void rowsWithoutACurrencyAreNotACurrency() throws IOException {
        File file = csv(HEADER + "0,r0,closedloop,MSISDN,0495822412,10,,x\n1,r1,closedloop,MSISDN,0495822413,5,USD,y\n");

        assertEquals(Set.of("USD"), BatchCurrencies.in(file));
    }

    private File csv(String content) throws IOException {
        Path path = dir.resolve("batch.csv");
        Files.writeString(path, content);
        return path.toFile();
    }
}
