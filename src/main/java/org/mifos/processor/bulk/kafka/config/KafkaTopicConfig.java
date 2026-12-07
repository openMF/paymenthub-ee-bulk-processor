package org.mifos.processor.bulk.kafka.config;

import java.util.HashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.mifos.processor.bulk.properties.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaTopicConfig {

    private final String bootstrapAddress;

    private final String gsmaTopicName;

    private final String slcbTopicName;

    /** From {@link KafkaProperties} (PHEE-547: these were {@code @Value} fields). */
    public KafkaTopicConfig(KafkaProperties kafka) {
        this.bootstrapAddress = kafka.bootstrapAddress();
        this.gsmaTopicName = kafka.topic().gsma().name();
        this.slcbTopicName = kafka.topic().slcb().name();
    }

    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapAddress);
        return new KafkaAdmin(configs);
    }

    @Bean
    public NewTopic gsmaTopic() {
        return new NewTopic(gsmaTopicName, 1, (short) 1);
    }

    @Bean
    public NewTopic slcbTopic() {
        return new NewTopic(slcbTopicName, 1, (short) 1);
    }
}
