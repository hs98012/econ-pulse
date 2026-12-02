package com.econpulse.bookmark.api;

import com.econpulse.bookmark.api.dto.BookmarkCreateRequest;
import com.econpulse.bookmark.api.dto.BookmarkResponse;
import com.econpulse.bookmark.api.dto.BookmarkUpdateRequest;
import com.econpulse.bookmark.application.BookmarkResult;
import com.econpulse.bookmark.application.TermBookmarkService;
import com.econpulse.global.api.PageResponse;
import com.econpulse.global.error.BusinessException;
import com.econpulse.global.error.ErrorCode;
import com.econpulse.global.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/me/bookmarks")
public class TermBookmarkController {

    private final TermBookmarkService termBookmarkService;

    public TermBookmarkController(TermBookmarkService termBookmarkService) {
        this.termBookmarkService = termBookmarkService;
    }

    @PostMapping
    public ResponseEntity<BookmarkResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody BookmarkCreateRequest request
    ) {
        BookmarkResponse response = BookmarkResponse.from(
                termBookmarkService.create(CurrentUser.id(jwt), request.termId(), request.memo())
        );
        return ResponseEntity
                .created(URI.create("/api/v1/me/bookmarks/" + response.id()))
                .body(response);
    }

    @GetMapping
    public ResponseEntity<PageResponse<BookmarkResponse>> find(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        PageResponse<BookmarkResponse> response = mapPage(termBookmarkService.find(CurrentUser.id(jwt), page, size));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{bookmarkId}")
    public ResponseEntity<BookmarkResponse> get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Positive Long bookmarkId
    ) {
        return ResponseEntity.ok(BookmarkResponse.from(termBookmarkService.get(CurrentUser.id(jwt), bookmarkId)));
    }

    @PutMapping("/{bookmarkId}")
    public ResponseEntity<BookmarkResponse> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Positive Long bookmarkId,
            @Valid @RequestBody BookmarkUpdateRequest request
    ) {
        return ResponseEntity.ok(BookmarkResponse.from(
                termBookmarkService.updateMemo(CurrentUser.id(jwt), bookmarkId, request.memo())
        ));
    }

    @DeleteMapping("/{bookmarkId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @Positive Long bookmarkId
    ) {
        termBookmarkService.delete(CurrentUser.id(jwt), bookmarkId);
        return ResponseEntity.noContent().build();
    }

    private PageResponse<BookmarkResponse> mapPage(PageResponse<BookmarkResult> page) {
        return new PageResponse<>(
                page.content().stream().map(BookmarkResponse::from).toList(),
                page.page(),
                page.size(),
                page.totalElements(),
                page.totalPages()
        );
    }
}
