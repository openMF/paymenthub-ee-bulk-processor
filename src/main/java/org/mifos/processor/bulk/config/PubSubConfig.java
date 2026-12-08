package org.mifos.processor.bulk.config;

import org.mifos.processor.bulk.properties.PubSubProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PubSubConfig {

    public String roomCode;

    public String roomClass;

    public String eventType;

    /**
     * From {@link PubSubProperties} (PHEE-547: these were {@code @Value} fields). Named after the class, so a
     * subclass's can't override it.
     */
    @Autowired
    void usePubSubPropertiesForPubSubConfig(PubSubProperties pubsub) {
        this.roomCode = pubsub.room().code();
        this.roomClass = pubsub.room().roomClass();
        this.eventType = pubsub.event().type();
    }
}
