package dev.thural.quietspace.domain.user.auth.controller;

import tools.jackson.databind.ObjectMapper;
import dev.thural.quietspace.domain.user.auth.Activated;
import dev.thural.quietspace.domain.user.auth.ActivationResent;
import dev.thural.quietspace.domain.user.auth.AlreadyActivated;
import dev.thural.quietspace.domain.user.auth.AuthService;
import dev.thural.quietspace.domain.user.auth.Expired;
import dev.thural.quietspace.domain.user.auth.InvalidToken;
import dev.thural.quietspace.domain.user.auth.RefreshRejected;
import dev.thural.quietspace.domain.user.auth.RejectionReason;
import dev.thural.quietspace.domain.user.auth.TokenRefreshed;
import dev.thural.quietspace.domain.user.auth.dto.AuthRequest;
import dev.thural.quietspace.domain.user.auth.dto.AuthResponse;
import dev.thural.quietspace.domain.user.auth.dto.RegistrationRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    MockMvc mockMvc;

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void register_givenValidRequest_shouldReturn200() throws Exception {
        RegistrationRequest request = RegistrationRequest.builder()
                .username("testuser")
                .firstname("Test")
                .lastname("User")
                .email("test@example.com")
                .password("password123")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void register_givenMissingFields_shouldReturn400() throws Exception {
        RegistrationRequest request = RegistrationRequest.builder()
                .username("")
                .firstname("")
                .lastname("")
                .email("")
                .password("short")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_givenInvalidEmail_shouldReturn400() throws Exception {
        RegistrationRequest request = RegistrationRequest.builder()
                .username("testuser")
                .firstname("Test")
                .lastname("User")
                .email("not-an-email")
                .password("password123")
                .build();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void authenticate_givenValidCredentials_shouldReturn200WithBody() throws Exception {
        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("access-token")
                .refreshToken("refresh-token")
                .userId("user-id")
                .message("authentication was successful")
                .build();
        when(authService.authenticate(any(AuthRequest.class))).thenReturn(authResponse);

        AuthRequest request = AuthRequest.builder()
                .email("test@example.com")
                .password("password123")
                .build();

        mockMvc.perform(post("/api/v1/auth/authenticate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-token"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-token"))
                .andExpect(jsonPath("$.userId").value("user-id"))
                .andExpect(jsonPath("$.message").value("authentication was successful"));
    }

    @Test
    void activateAccount_givenValidToken_shouldReturn200() throws Exception {
        when(authService.activateAccount("valid-code")).thenReturn(new Activated());

        mockMvc.perform(post("/api/v1/auth/activate-account")
                        .param("token", "valid-code"))
                .andExpect(status().isOk());
    }

    @Test
    void activateAccount_givenInvalidToken_shouldReturn400() throws Exception {
        when(authService.activateAccount("bad-code")).thenReturn(new InvalidToken());

        mockMvc.perform(post("/api/v1/auth/activate-account")
                        .param("token", "bad-code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("invalid token, please try again"));
    }

    @Test
    void activateAccount_givenExpiredToken_shouldReturn400() throws Exception {
        when(authService.activateAccount("expired-code")).thenReturn(new Expired());

        mockMvc.perform(post("/api/v1/auth/activate-account")
                        .param("token", "expired-code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "activation token has expired... a new token has been sent"));
    }

    @Test
    void activateAccount_givenMissingToken_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/activate-account"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void signout_givenAuthHeader_shouldReturn200() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signout")
                        .header("Authorization", "Bearer some.jwt.token"))
                .andExpect(status().isOk());
    }

    @Test
    void refreshToken_givenAuthHeader_shouldReturn200WithBody() throws Exception {
        when(authService.refreshToken("Bearer some.refresh.token"))
                .thenReturn(new TokenRefreshed(
                        "new-access-token", "new-refresh-token", "new-jti", "user-id"));

        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .header("Authorization", "Bearer some.refresh.token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-token"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh-token"))
                .andExpect(jsonPath("$.refreshTokenId").value("new-jti"))
                .andExpect(jsonPath("$.userId").value("user-id"))
                .andExpect(jsonPath("$.message").value("token was refreshed"));
    }

    @Test
    void resendActivationEmail_givenValidEmail_shouldReturn200() throws Exception {
        when(authService.resendActivationToken("test@example.com"))
                .thenReturn(new ActivationResent());

        mockMvc.perform(post("/api/v1/auth/resend-code")
                        .param("email", "test@example.com"))
                .andExpect(status().isOk());
    }

    @Test
    void resendActivationEmail_givenAlreadyActivatedAccount_shouldReturn400() throws Exception {
        when(authService.resendActivationToken("test@example.com"))
                .thenReturn(new AlreadyActivated());

        mockMvc.perform(post("/api/v1/auth/resend-code")
                        .param("email", "test@example.com"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "invalid request: account has already been activated"));
    }

    @Test
    void resendActivationEmail_givenMissingEmail_shouldReturn400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/resend-code"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refreshToken_givenRejectedOutcome_shouldReturn401WithGenericMessage() throws Exception {
        when(authService.refreshToken("Bearer rejected.token"))
                .thenReturn(new RefreshRejected(RejectionReason.BLACKLISTED));

        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .header("Authorization", "Bearer rejected.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("token refresh failed"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void refreshToken_givenMissingHeader_shouldReturn401() throws Exception {
        when(authService.refreshToken(null))
                .thenReturn(new RefreshRejected(RejectionReason.MISSING_HEADER));

        mockMvc.perform(post("/api/v1/auth/refresh-token"))
                .andExpect(status().isUnauthorized());
    }
}
