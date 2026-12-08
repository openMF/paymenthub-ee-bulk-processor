package org.mifos.processor.cucumber;

import static com.google.common.truth.Truth.assertThat;

import io.cucumber.spring.CucumberContextConfiguration;
import org.apache.camel.ProducerTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@CucumberContextConfiguration
@SpringBootTest
@ActiveProfiles("test")
// the BFF credentials have no defaults (PHEE-515)
@TestPropertySource(properties = { "operations-app.username=test-user", "operations-app.password=test-password" })
public class CucumberContext {

    @Autowired
    private ProducerTemplate producerTemplate;

    @Test
    void contextLoads() {
        assertThat(producerTemplate).isNotNull();
    }

}
