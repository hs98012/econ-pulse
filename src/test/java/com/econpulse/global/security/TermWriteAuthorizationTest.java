package com.econpulse.global.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.econpulse.global.api.PageResponse;
import com.econpulse.term.api.EconomicTermController;
import com.econpulse.term.api.dto.TermDetailResponse;
import com.econpulse.term.application.EconomicTermDetailFacade;
import com.econpulse.term.application.EconomicTermService;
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
@WebMvcTest(EconomicTermController.class)
class TermWriteAuthorizationTest {

    private static final String BODY = """
            {"name":"기준금리","definition":"정의","aliases":[]}
            """;

    private final MockMvc mockMvc;

    @MockitoBean
    private EconomicTermService economicTermService;

    @MockitoBean
    private EconomicTermDetailFacade detailFacade;

    @Autowired
    TermWriteAuthorizationTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void anonymousCanReadTermList() throws Exception {
        when(economicTermService.find(null, 0, 20)).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/v1/terms"))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousTermCreateReturns401WithCommonErrorBody() throws Exception {
        mockMvc.perform(post("/api/v1/terms")
                        .header("X-Request-Id", "auth-request-1234")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("X-Request-Id", "auth-request-1234"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(economicTermService);
    }

    @Test
    void userRoleTermCreateReturns403() throws Exception {
        mockMvc.perform(post("/api/v1/terms")
                        .with(withRole("USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        verifyNoInteractions(economicTermService);
    }

    @Test
    void userRoleTermDeleteReturns403() throws Exception {
        mockMvc.perform(delete("/api/v1/terms/1").with(withRole("USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(economicTermService);
    }

    @Test
    void adminRoleTermCreateReturns201() throws Exception {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        when(economicTermService.create(any()))
                .thenReturn(new TermDetailResponse(1L, "기준금리", "정의", List.of(), 0, now, now));

        mockMvc.perform(post("/api/v1/terms")
                        .with(withRole("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void invalidBearerTokenReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/terms")
                        .header("Authorization", "Bearer not-a-jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isUnauthorized());
    }

    private static RequestPostProcessor withRole(String role) {
        return jwt().jwt(token -> token.subject("1").claim("role", role))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
