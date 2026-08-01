package com.econpulse.mapping.infrastructure;

import com.econpulse.mapping.domain.TermNewsSyncStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermNewsSyncStatusRepository extends JpaRepository<TermNewsSyncStatus, Long> {
    Optional<TermNewsSyncStatus> findByEconomicTermId(Long economicTermId);
}
