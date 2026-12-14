package com.kratee.copilot.usage;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "usage_logs", indexes = @Index(columnList = "ownerId, createdAt"))
public class UsageLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long ownerId;

    @Column(length = 20)
    private String callType;

    @Column(length = 60)
    private String model;

    private int inputTokens;
    private int outputTokens;

    @Column(precision = 12, scale = 6)
    private BigDecimal cost;

    private Instant createdAt = Instant.now();

    protected UsageLog() {
    }

    public UsageLog(Long ownerId, String callType, String model,
                    int inputTokens, int outputTokens, BigDecimal cost) {
        this.ownerId = ownerId;
        this.callType = callType;
        this.model = model;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.cost = cost;
    }

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public String getCallType() { return callType; }
    public String getModel() { return model; }
    public int getInputTokens() { return inputTokens; }
    public int getOutputTokens() { return outputTokens; }
    public BigDecimal getCost() { return cost; }
    public Instant getCreatedAt() { return createdAt; }
}