package com.econpulse.bookmark.application;

import com.econpulse.bookmark.domain.TermBookmark;
import com.econpulse.bookmark.infrastructure.TermBookmarkRepository;
import com.econpulse.global.api.PageResponse;
import com.econpulse.term.application.TermNotFoundException;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.domain.TermStatus;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사용자별 단어장(용어 북마크 + 메모) CRUD.
 * 모든 조회·수정·삭제는 userId 조건을 함께 걸어 다른 사용자의 북마크에 접근할 수 없게 한다.
 */
@Service
public class TermBookmarkService {

    private final TermBookmarkRepository termBookmarkRepository;
    private final EconomicTermRepository economicTermRepository;

    public TermBookmarkService(
            TermBookmarkRepository termBookmarkRepository,
            EconomicTermRepository economicTermRepository
    ) {
        this.termBookmarkRepository = termBookmarkRepository;
        this.economicTermRepository = economicTermRepository;
    }

    @Transactional
    public BookmarkResult create(Long userId, Long termId, String memo) {
        EconomicTerm term = economicTermRepository.findByIdAndStatus(termId, TermStatus.ACTIVE)
                .orElseThrow(TermNotFoundException::new);
        if (termBookmarkRepository.existsByUserIdAndEconomicTermId(userId, termId)) {
            throw new DuplicateBookmarkException();
        }
        try {
            return BookmarkResult.from(termBookmarkRepository.saveAndFlush(new TermBookmark(userId, term, memo)));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateBookmarkException();
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<BookmarkResult> find(Long userId, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("id").descending());
        return PageResponse.from(termBookmarkRepository.findByUserId(userId, pageable).map(BookmarkResult::from));
    }

    @Transactional(readOnly = true)
    public BookmarkResult get(Long userId, Long bookmarkId) {
        return BookmarkResult.from(getOwned(userId, bookmarkId));
    }

    @Transactional
    public BookmarkResult updateMemo(Long userId, Long bookmarkId, String memo) {
        TermBookmark bookmark = getOwned(userId, bookmarkId);
        bookmark.updateMemo(memo);
        termBookmarkRepository.flush();
        return BookmarkResult.from(bookmark);
    }

    @Transactional
    public void delete(Long userId, Long bookmarkId) {
        termBookmarkRepository.delete(getOwned(userId, bookmarkId));
    }

    private TermBookmark getOwned(Long userId, Long bookmarkId) {
        return termBookmarkRepository.findByIdAndUserId(bookmarkId, userId)
                .orElseThrow(BookmarkNotFoundException::new);
    }
}
