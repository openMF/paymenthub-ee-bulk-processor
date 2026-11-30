package org.mifos.processor.bulk.zeebe;

import org.mifos.processor.bulk.properties.BpmnFlowsProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class BpmnConfig {

    public String slcbBpmn;

    /**
     * From {@link BpmnFlowsProperties} (PHEE-547: these were {@code @Value} fields). Named after the class, so a
     * subclass's can't override it.
     */
    @Autowired
    void useBpmnFlowsPropertiesForBpmnConfig(BpmnFlowsProperties bpmn) {
        this.slcbBpmn = bpmn.slcb();
    }
}
