package org.mifos.processor.bulk.camel.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mifos.processor.bulk.camel.config.CamelProperties.SERVER_FILE_NAME;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.apache.camel.CamelContext;
import org.apache.camel.Exchange;
import org.apache.camel.impl.DefaultCamelContext;
import org.apache.camel.support.DefaultExchange;
import org.junit.jupiter.api.Test;
import org.mifos.processor.bulk.file.FileTransferService;
import org.springframework.test.util.ReflectionTestUtils;

/** PHEE-507: a failed download returned null, which was an NPE that didn't say which file. */
class FileRouteTest {

    @Test
    void aFailedDownloadNamesTheFile() throws Exception {
        FileTransferService storage = mock(FileTransferService.class);
        when(storage.downloadFile(anyString(), anyString())).thenReturn(null);
        FileRoute route = new FileRoute();
        ReflectionTestUtils.setField(route, "fileTransferService", storage);
        ReflectionTestUtils.setField(route, "bucketName", "paymenthub-ee");
        CamelContext camel = new DefaultCamelContext();
        camel.addRoutes(route);
        camel.start();
        try {
            Exchange exchange = new DefaultExchange(camel);
            exchange.setProperty(SERVER_FILE_NAME, "batch-42.csv");

            Exception failure = camel.createProducerTemplate().send("direct:download-file", exchange).getException();

            assertThat(failure).isInstanceOf(IllegalStateException.class).hasMessageContaining("batch-42.csv");
        } finally {
            camel.stop();
        }
    }
}
