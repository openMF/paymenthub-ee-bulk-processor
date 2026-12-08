package org.mifos.processor.bulk.connectors.service;

import java.io.IOException;
import java.util.Map;
import org.mifos.connector.common.identityaccountmapper.dto.AccountMapperRequestDTO;
import org.mifos.processor.bulk.connectors.api.AccountLookupApi;
import org.mifos.processor.bulk.utility.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import retrofit2.Call;
import retrofit2.Retrofit;

@Service
public class AccountLookupService {

    @Autowired
    RetrofitService retrofitService;

    public Logger logger = LoggerFactory.getLogger(this.getClass());

    public void accountLookupCall(String baseUrl, String fullUrl, AccountMapperRequestDTO requestBody, Map<String, Object> headers)
            throws IOException {
        Retrofit retrofit = retrofitService.createRetrofit(baseUrl);

        AccountLookupApi accountLookupApi = retrofit.create(AccountLookupApi.class);

        Call<Object> call = accountLookupApi.batchAccountLookup(fullUrl, requestBody, Headers.convertHeaders(headers));

        try {
            retrofit2.Response<Object> response = call.execute();
            if (!response.isSuccessful()) {
                // only logged before, so the worker completed as if the lookup had started and the batch waited for a
                // callback that never came (PHEE-511): the route fails, and the worker sets partyLookupFailed
                throw new IllegalStateException("account-mapper answered " + response.code() + " to the batch account lookup");
            }
            logger.debug("Batch account lookup accepted: HTTP {}", response.code());
        } catch (IOException e) {
            logger.error("Batch account lookup call failed: {}", e.getClass().getName());
            throw e;
        }
    }
}
