package com.econpulse.bookmark.infrastructure;

import com.econpulse.bookmark.domain.TermBookmark;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermBookmarkRepository extends JpaRepository<TermBookmark, Long> {

    @EntityGraph(attributePaths = "economicTerm")
    Page<TermBookmark> findByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "economicTerm")
    Optional<TermBookmark> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndEconomicTermId(Long userId, Long economicTermId);
}
