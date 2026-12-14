package com.kratee.copilot.usage;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class UsageService {

    private static final Logger log = LoggerFactory.getLogger(UsageService.class);
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private final UsageLogRepository repository;
    private final BigDecimal inputPricePerMillion;
    private final BigDecimal outputPricePerMillion;

    public UsageService(UsageLogRepository repository,
                        @Value("${app.pricing.input-per-million}") BigDecimal inputPricePerMillion,
                        @Value("${app.pricing.output-per-million}") BigDecimal outputPricePerMillion) {
        this.repository = repository;
        this.inputPricePerMillion = inputPricePerMillion;
        this.outputPricePerMillion = outputPricePerMillion;
    }

    @Async
    public void record(Long ownerId, String callType, String model,
                       int inputTokens, int outputTokens) {
        try {
            BigDecimal cost = inputPricePerMillion.multiply(BigDecimal.valueOf(inputTokens))
                    .add(outputPricePerMillion.multiply(BigDecimal.valueOf(outputTokens)))
                    .divide(MILLION, 6, RoundingMode.HALF_UP);
            repository.save(new UsageLog(ownerId, callType, model, inputTokens, outputTokens, cost));
        } catch (Exception e) {
            log.warn("Could not save usage log for owner {}", ownerId, e);
        }
    }
}