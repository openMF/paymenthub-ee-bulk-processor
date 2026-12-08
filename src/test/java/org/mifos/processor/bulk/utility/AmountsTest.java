package org.mifos.processor.bulk.utility;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mifos.processor.bulk.schema.Transaction;

class AmountsTest {

    @Test
    void decimalAmountsAreSummedExactly() {
        assertThat(Amounts.sum(List.of(row(1, "10.50"), row(2, "16.25")))).isEqualByComparingTo("26.75");
        // the Double sum this replaces gave 0.30000000000000004
        assertThat(Amounts.sum(List.of(row(1, "0.10"), row(2, "0.20")))).isEqualByComparingTo("0.30");
        assertThat(Amounts.sum(List.of(row(1, " 7 ")))).isEqualByComparingTo("7");
        assertThat(Amounts.sum(List.of())).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void aMissingOrNonNumericAmountNamesTheRow() {
        assertThatThrownBy(() -> Amounts.of(row(3, "ten"))).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("row 3")
                .hasMessageContaining("'ten'");
        assertThatThrownBy(() -> Amounts.of(row(4, null))).hasMessageContaining("row 4").hasMessageContaining("no amount");
        assertThatThrownBy(() -> Amounts.sum(List.of(row(1, "1"), row(5, "")))).hasMessageContaining("row 5");
    }

    private static Transaction row(int id, String amount) {
        Transaction transaction = new Transaction();
        transaction.setId(id);
        transaction.setAmount(amount);
        return transaction;
    }
}
