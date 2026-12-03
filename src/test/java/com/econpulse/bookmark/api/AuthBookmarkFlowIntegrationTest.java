package com.econpulse.bookmark.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.econpulse.bookmark.infrastructure.TermBookmarkRepository;
import com.econpulse.support.AbstractIntegrationTest;
import com.econpulse.term.domain.EconomicTerm;
import com.econpulse.term.infrastructure.EconomicTermRepository;
import com.econpulse.user.infrastructure.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuthBookmarkFlowIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TermBookmarkRepository termBookmarkRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EconomicTermRepository economicTermRepository;

    @BeforeEach
    void setUp() {
        termBookmarkRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void signupLoginAndOwnBookmarkCrudWithRealJwt() throws Exception {
        Long termId = economicTermRepository.save(
                new EconomicTerm("북마크용어", "북마크용어", "정의", List.of())
        ).getId();
        String alice = signupAndLogin("alice@example.com");
        String bob = signupAndLogin("bob@example.com");

        String created = mockMvc.perform(post("/api/v1/me/bookmarks")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termId\":" + termId + ",\"memo\":\"  첫 메모 \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memo").value("첫 메모"))
                .andReturn().getResponse().getContentAsString();
        long bookmarkId = objectMapper.readTree(created).get("id").asLong();

        mockMvc.perform(post("/api/v1/me/bookmarks")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termId\":" + termId + "}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/me/bookmarks/" + bookmarkId).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/me/bookmarks/" + bookmarkId).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/me/bookmarks/" + bookmarkId)
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memo\":\"수정\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memo").value("수정"));

        mockMvc.perform(get("/api/v1/me/bookmarks").header("Authorization", "Bearer " + alice))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/me/bookmarks").header("Authorization", "Bearer " + bob))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(post("/api/v1/terms")
                        .header("Authorization", "Bearer " + alice)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"사용자용어\",\"definition\":\"정의\",\"aliases\":[]}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/me/bookmarks/" + bookmarkId).header("Authorization", "Bearer " + alice))
                .andExpect(status().isNoContent());
    }

    @Test
    void duplicateEmailIsCaseInsensitive() throws Exception {
        signup("carol@example.com");

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody("CAROL@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"));
    }

    private String signupAndLogin(String email) throws Exception {
        signup(email);
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accessToken").asText();
    }

    private void signup(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody(email)))
                .andExpect(status().isCreated());
    }

    private static String signupBody(String email) {
        return "{\"email\":\"" + email + "\",\"password\":\"password123\",\"nickname\":\"테스터\"}";
    }
}
