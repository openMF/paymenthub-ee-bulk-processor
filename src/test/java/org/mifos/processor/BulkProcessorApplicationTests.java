package org.mifos.processor;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@ActiveProfiles("test")
// the BFF credentials have no defaults (PHEE-515)
@TestPropertySource(properties = { "operations-app.username=test-user", "operations-app.password=test-password" })
class BulkProcessorApplicationTests {

    public Logger logger = LoggerFactory.getLogger(this.getClass());

    @Test
    void contextLoads() {
        logger.debug("{}", UUID.randomUUID());
    }

}
