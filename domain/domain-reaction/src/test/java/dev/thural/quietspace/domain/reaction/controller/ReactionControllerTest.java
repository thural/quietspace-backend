package dev.thural.quietspace.domain.reaction.controller;

import tools.jackson.databind.ObjectMapper;
import dev.thural.quietspace.core.security.port.JwtTokenService;
import dev.thural.quietspace.core.security.port.TokenBlacklistPort;
import dev.thural.quietspace.core.shared.enums.ReactionType;
import dev.thural.quietspace.core.shared.exception.CustomParameterConstraintException;
import dev.thural.quietspace.domain.notification.NotificationService;
import dev.thural.quietspace.domain.reaction.ReactionService;
import dev.thural.quietspace.domain.reaction.dto.ReactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc(addFilters = false)
@WebMvcTest(controllers = ReactionController.class)
class ReactionControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    ReactionService reactionService;

    @MockitoBean
    NotificationService notificationService;
    @MockitoBean
    JwtTokenService jwtTokenService;
    @MockitoBean
    TokenBlacklistPort tokenBlacklistPort;
    @MockitoBean
    UserDetailsService userDetailsService;

    @TestConfiguration
    static class TestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new tools.jackson.databind.ObjectMapper();
        }
    }

    @Test
    void getReactionsByUser_shouldReturnPage() throws Exception {
        when(reactionService.getReactionsByUserIdAndContentType(any(), any(), anyInt(), anyInt()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/reactions/user")
                        .param("userId", UUID.randomUUID().toString())
                        .param("contentType", "POST")
                        .param("page-number", "1")
                        .param("page-size", "10"))
                .andExpect(status().isOk());
    }

    @Test
    void getReactionsByContent_shouldReturnPage() throws Exception {
        when(reactionService.getReactionsByContentIdAndContentType(any(), any(), anyInt(), anyInt()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/reactions/content")
                        .param("contentId", UUID.randomUUID().toString())
                        .param("contentType", "POST")
                        .param("page-number", "1")
                        .param("page-size", "10"))
                .andExpect(status().isOk());
    }

    @Test
    void toggleReaction_shouldReturn200() throws Exception {
        ReactionRequest request = ReactionRequest.builder()
                .userId(UUID.randomUUID())
                .contentId(UUID.randomUUID())
                .contentType("urn:quietspace:post")
                .reactionType(ReactionType.LIKE)
                .build();

        mockMvc.perform(post("/api/v1/reactions/toggle-reaction")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void addReaction() throws Exception {
        doNothing().when(reactionService).addReaction(any());
        doNothing().when(notificationService).processNotificationByReaction(any(), any());

        ReactionRequest request = ReactionRequest.builder()
                .userId(UUID.randomUUID())
                .contentId(UUID.randomUUID())
                .contentType("urn:quietspace:post")
                .reactionType(ReactionType.LIKE)
                .build();

        mockMvc.perform(post("/api/v1/reactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void removeReaction() throws Exception {
        doNothing().when(reactionService).removeReaction(any());

        mockMvc.perform(delete("/api/v1/reactions/{reactionId}", UUID.randomUUID()))
                .andExpect(status().isNoContent());
    }

    @Test
    void getReactionsByPostId() throws Exception {
        when(reactionService.getReactionsByContentIdAndContentType(any(), any(), anyInt(), anyInt()))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/v1/reactions/post/{postId}", UUID.randomUUID())
                        .param("page-number", "1")
                        .param("page-size", "10"))
                .andExpect(status().isOk());
    }

    @Test
    void countByContentIdAndReactionType_shouldReturnCount() throws Exception {
        when(reactionService.countByContentIdAndReactionType(any(), any())).thenReturn(5);

        mockMvc.perform(get("/api/v1/reactions/count")
                        .param("contentId", UUID.randomUUID().toString())
                        .param("type", "LIKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(5));
    }

    @Test
    void countByContentIdAndReactionType_givenLowercaseType_shouldParseEnum() throws Exception {
        UUID contentId = UUID.randomUUID();
        when(reactionService.countByContentIdAndReactionType(eq(contentId), eq(ReactionType.DISLIKE)))
                .thenReturn(2);

        mockMvc.perform(get("/api/v1/reactions/count")
                        .param("contentId", contentId.toString())
                        .param("type", "dislike"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(2));

        verify(reactionService).countByContentIdAndReactionType(contentId, ReactionType.DISLIKE);
    }

    @Test
    void countByContentIdAndReactionType_givenUnsupportedType_shouldThrowConstraintException() {
        var controller = new ReactionController(reactionService, notificationService);

        assertThatThrownBy(() -> controller.countByContentIdAndReactionType(UUID.randomUUID(), "celebrate"))
                .isInstanceOf(CustomParameterConstraintException.class)
                .hasMessageContaining("unsupported reaction type");
    }
}
