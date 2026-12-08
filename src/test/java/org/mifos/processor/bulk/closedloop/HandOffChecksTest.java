package org.mifos.processor.bulk.closedloop;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mifos.processor.bulk.config.Program;
import org.mifos.processor.bulk.schema.RejectedPayee;
import org.mifos.processor.bulk.schema.Transaction;

/** PHEE-486 (design changes 6 and 13): payee accounts and programme funds are checked before a CLOSEDLOOP hand-off. */
class HandOffChecksTest {

    /** Accounts at one bank, by payee identifier, and the programme account's balance. */
    static final class Bank implements BankAccounts {

        final Map<String, AccountCheck> accounts = new HashMap<>();
        Optional<BigDecimal> balance = Optional.of(new BigDecimal("1000"));
        final List<String> calls = new ArrayList<>();

        @Override
        public AccountCheck status(String bank, String identifierType, String identifier) {
            calls.add(bank + " status " + identifier);
            return accounts.getOrDefault(identifier,
                    AccountCheck.of("savingsAccountStatusType.active", "SavingsAccountSubStatusEnum.none"));
        }

        @Override
        public Optional<BigDecimal> availableBalance(String bank, String identifierType, String identifier) {
            calls.add(bank + " balance " + identifier);
            return balance;
        }
    }

    private final Bank bank = new Bank();
    private final Program programme = new Program("SocialWelfare", "Social Welfare", "MSISDN", "0413509790", new HashMap<>());
    private final Program.Account account = new Program.Account("MSISDN", "0423810475");

    private static Transaction row(String requestId, String payee, String amount) {
        Transaction transaction = new Transaction();
        transaction.setRequestId(requestId);
        transaction.setPayeeIdentifierType("MSISDN");
        transaction.setPayeeIdentifier(payee);
        transaction.setAmount(amount);
        transaction.setCurrency("USD");
        return transaction;
    }

    private static List<String> ids(List<?> rows) {
        return rows.stream().map(r -> r instanceof Transaction t ? t.getRequestId() : ((RejectedPayee) r).instructionID()).toList();
    }

    @Test
    void payableRowsWithFundsAreAllHandedOff() {
        HandOffChecks.Result result = HandOffChecks.check(List.of(row("r1", "p1", "10"), row("r2", "p2", "16")), "redbank", programme,
                account, bank);

        assertThat(ids(result.payable())).containsExactly("r1", "r2");
        assertThat(result.rejected()).isEmpty();
        assertThat(bank.calls).contains("redbank balance 0423810475");
    }

    @Test
    void aPayeeWithoutAnAccountOrWithAClosedOrBlockedOneIsRejectedWithItsReason() {
        bank.accounts.put("p2", AccountCheck.NOT_FOUND);
        bank.accounts.put("p3", AccountCheck.of("savingsAccountStatusType.closed", null));
        bank.accounts.put("p4", AccountCheck.of("savingsAccountStatusType.active", "SavingsAccountSubStatusEnum.blockCredit"));
        bank.accounts.put("p5", AccountCheck.of("savingsAccountStatusType.submitted.and.pending.approval", null));

        HandOffChecks.Result result = HandOffChecks.check(
                List.of(row("r1", "p1", "10"), row("r2", "p2", "1"), row("r3", "p3", "1"), row("r4", "p4", "1"), row("r5", "p5", "1")),
                "redbank", programme, account, bank);

        assertThat(ids(result.payable())).containsExactly("r1");
        assertThat(result.rejected()).extracting(RejectedPayee::reasonCode).containsExactly("AC01", "AC04", "AC06", "AC06");
        assertThat(result.rejected().get(0).failureReason()).isEqualTo("The payee has no account at redbank");
        assertThat(result.rejected().get(0).status()).isEqualTo("RJCT");
        assertThat(result.rejected().get(0).amount()).isEqualTo("1");
    }

    @Test
    void anAccountServiceThatDoesntAnswerLetsTheRowGoAhead_itsPostingChecksIt() {
        bank.accounts.put("p1", AccountCheck.UNAVAILABLE);

        HandOffChecks.Result result = HandOffChecks.check(List.of(row("r1", "p1", "10")), "redbank", programme, account, bank);

        assertThat(ids(result.payable())).containsExactly("r1");
    }

    @Test
    void tooLittleInTheProgrammeAccountRejectsTheWholeCreditingBatch_countingOnlyPayableRows() {
        bank.accounts.put("p3", AccountCheck.NOT_FOUND);
        bank.balance = Optional.of(new BigDecimal("25.99"));

        HandOffChecks.Result enough = HandOffChecks.check(List.of(row("r1", "p1", "10"), row("r2", "p2", "15.99"), row("r3", "p3", "500")),
                "redbank", programme, account, bank);
        assertThat(ids(enough.payable())).containsExactly("r1", "r2");

        HandOffChecks.Result shortOf = HandOffChecks.check(List.of(row("r1", "p1", "10"), row("r2", "p2", "16")), "redbank", programme,
                account, bank);
        assertThat(shortOf.payable()).isEmpty();
        assertThat(shortOf.rejected()).extracting(RejectedPayee::reasonCode).containsExactly("AM04", "AM04");
        assertThat(shortOf.rejected().get(0).failureReason())
                .isEqualTo("Insufficient funds in the programme account at redbank: 25.99 available, 26 needed");
    }

    @Test
    void aBalanceThatCantBeReadRejectsTheCreditingBatch() {
        bank.balance = Optional.empty();

        HandOffChecks.Result result = HandOffChecks.check(List.of(row("r1", "p1", "10")), "redbank", programme, account, bank);

        assertThat(result.payable()).isEmpty();
        assertThat(result.rejected().get(0).failureReason()).isEqualTo("The programme account's balance at redbank couldn't be read");
    }

    @Test
    void aProgrammeWithNoAccountAtTheBankRejectsEveryRow_withoutAskingTheBank() {
        HandOffChecks.Result result = HandOffChecks.check(List.of(row("r1", "p1", "10")), "bluebank", programme, null, bank);

        assertThat(result.rejected()).extracting(RejectedPayee::reasonCode).containsExactly("AG01");
        assertThat(result.rejected().get(0).failureReason()).isEqualTo("The programme SocialWelfare has no account at bluebank");
        assertThat(bank.calls).isEmpty();
    }

    @Test
    void aBatchThatIsntAProgrammesHasItsAccountsCheckedButNoFunds() {
        HandOffChecks.Result result = HandOffChecks.check(List.of(row("r1", "p1", "10")), "redbank", null, null, bank);

        assertThat(ids(result.payable())).containsExactly("r1");
        assertThat(bank.calls).containsExactly("redbank status p1");
    }

    @Test
    void aRejectionFiledUnderItsSubBatchSaysSo_andOneThatIsntLeavesTheFieldOut() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        RejectedPayee rejected = new RejectedPayee("r1", "p1", "RJCT", "AM04", "short", "10", "USD");

        assertThat(mapper.writeValueAsString(rejected)).doesNotContain("subBatchId");
        assertThat(mapper.writeValueAsString(rejected.inSubBatch("sub-1"))).contains("\"subBatchId\":\"sub-1\"");
        assertThat(org.mifos.processor.bulk.camel.routes.InitSubBatchRoute
                .withRejected(List.of(Map.of("instructionID", "r0", "reasonCode", "AC03")), List.of(rejected.inSubBatch("sub-1")), mapper))
                .extracting(RejectedPayee::instructionID, RejectedPayee::subBatchId)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("r0", null), org.assertj.core.groups.Tuple.tuple("r1", "sub-1"));
    }
}
