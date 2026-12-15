package com.acme.order.contract;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

/** Logs, once the app is up, whether every provider still matches what this service relies on. */
@Component
public class ContractStartupCheck {

    private static final Logger log = LoggerFactory.getLogger(ContractStartupCheck.class);

    private final List<ProviderContract> contracts;

    public ContractStartupCheck(List<ProviderContract> contracts) {
        this.contracts = contracts;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkContracts() {
        for (ProviderContract contract : contracts) {
            List<String> problems = contract.problems();
            if (problems.isEmpty()) {
                log.info("Contract with {} OK", contract.provider());
            } else {
                log.error("CONTRACT BROKEN with {} - /actuator/health is DOWN until fixed:", contract.provider());
                problems.forEach(p -> log.error("  - {}", p));
            }
        }
    }
}
