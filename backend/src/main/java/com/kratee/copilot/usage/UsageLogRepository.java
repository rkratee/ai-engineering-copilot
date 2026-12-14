package com.kratee.copilot.usage;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsageLogRepository extends JpaRepository<UsageLog, Long> {

    @Query("select coalesce(sum(u.cost), 0) from UsageLog u "
            + "where u.ownerId = :ownerId and u.createdAt >= :since")
    BigDecimal totalCostSince(@Param("ownerId") Long ownerId, @Param("since") Instant since);
}