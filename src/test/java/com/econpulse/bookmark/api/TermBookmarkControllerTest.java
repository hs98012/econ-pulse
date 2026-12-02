package com.econpulse.bookmark.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.econpulse.bookmark.application.BookmarkNotFoundException;
import com.econpulse.bookmark.application.BookmarkResult;
import com.econpulse.bookmark.application.DuplicateBookmarkException;
import com.econpulse.bookmark.application.TermBookmarkService;
import com.econpulse.global.api.PageResponse;
import com.econpulse.global.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@Import(SecurityConfig.class)
@WebMvcTest(TermBookmarkController.class)
class TermBookmarkControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");
    private static final BookmarkResult BOOKMARK =
            new BookmarkResult(10L, 1L, "기준금리", "정의", true, "메모", NOW, NOW);

    private final MockMvc mockMvc;

    @MockitoBean
    private TermBookmarkService termBookmarkService;

    @Autowired
    TermBookmarkControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void anonymousCannotAccessBookmarks() throws Exception {
        mockMvc.perform(get("/api/v1/me/bookmarks"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(termBookmarkService);
    }

    @Test
    void createUsesUserIdFromTokenNotFromBody() throws Exception {
        when(termBookmarkService.create(7L, 1L, "메모")).thenReturn(BOOKMARK);

        mockMvc.perform(post("/api/v1/me/bookmarks")
                        .with(user(7L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"termId":1,"memo":"메모"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/me/bookmarks/10"))
                .andExpect(jsonPath("$.termName").value("기준금리"));

        verify(termBookmarkService).create(7L, 1L, "메모");
    }

    @Test
    void unknownBodyFieldSuchAsUserIdIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/me/bookmarks")
                        .with(user(7L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"termId":1,"userId":99}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(termBookmarkService);
    }

    @Test
    void duplicateBookmarkReturns409() throws Exception {
        when(termBookmarkService.create(7L, 1L, null)).thenThrow(new DuplicateBookmarkException());

        mockMvc.perform(post("/api/v1/me/bookmarks")
                        .with(user(7L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"termId":1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_BOOKMARK"));
    }

    @Test
    void listReturnsPage() throws Exception {
        when(termBookmarkService.find(7L, 0, 20)).thenReturn(new PageResponse<>(List.of(BOOKMARK), 0, 20, 1, 1));

        mockMvc.perform(get("/api/v1/me/bookmarks").with(user(7L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void invalidPageSizeReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/me/bookmarks").param("size", "101").with(user(7L)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otherUsersBookmarkLooksNotFound() throws Exception {
        when(termBookmarkService.get(7L, 99L)).thenThrow(new BookmarkNotFoundException());

        mockMvc.perform(get("/api/v1/me/bookmarks/99").with(user(7L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOKMARK_NOT_FOUND"));
    }

    @Test
    void updateMemo() throws Exception {
        when(termBookmarkService.updateMemo(7L, 10L, "새 메모")).thenReturn(BOOKMARK);

        mockMvc.perform(put("/api/v1/me/bookmarks/10")
                        .with(user(7L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memo":"새 메모"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void tooLongMemoReturns400() throws Exception {
        mockMvc.perform(put("/api/v1/me/bookmarks/10")
                        .with(user(7L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memo\":\"" + "가".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(termBookmarkService);
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/v1/me/bookmarks/10").with(user(7L)))
                .andExpect(status().isNoContent());

        verify(termBookmarkService).delete(7L, 10L);
    }

    private static RequestPostProcessor user(Long userId) {
        return jwt().jwt(token -> token.subject(String.valueOf(userId)).claim("role", "USER"))
                .authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }
}
