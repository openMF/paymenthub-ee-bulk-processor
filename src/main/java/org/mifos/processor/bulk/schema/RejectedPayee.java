package org.mifos.processor.bulk.schema;

/**
 * A payee the account lookup couldn't resolve, so it was left out of the payment (PHEE-542). The source is told
 * about each one in the batch callback, in the shape of the GovStack spec's failed account lookups
 * ({@code api/G2P API YAMLs/BulkValidateAccountResponse.yml}: {@code instructionID}, {@code failureReason}), with an
 * ISO 20022 status ({@code RJCT}) and reason code. The spec names no reason codes; {@code AC03} (invalid creditor
 * account) is Payment Hub's choice for a payee the mapper doesn't know.
 *
 * @param instructionID
 *            the row's request ID
 * @param payeeFunctionalID
 *            the payee's identifier in the batch file
 */
public record RejectedPayee(String instructionID, String payeeFunctionalID, String status, String reasonCode, String failureReason) {

    public static final String NOT_REGISTERED = "The payee is not registered in the account mapper";

    public static RejectedPayee notRegistered(Transaction transaction) {
        return new RejectedPayee(transaction.getRequestId(), transaction.getPayeeIdentifier(), "RJCT", "AC03", NOT_REGISTERED);
    }
}
