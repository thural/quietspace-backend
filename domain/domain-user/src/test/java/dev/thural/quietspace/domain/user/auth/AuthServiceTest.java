package dev.thural.quietspace.domain.user.auth;

import dev.thural.quietspace.domain.user.profile.ProfileSettings;

import dev.thural.quietspace.core.shared.enums.Role;
import dev.thural.quietspace.core.eventing.TransactionalEventPublisher;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import dev.thural.quietspace.core.shared.exception.UserNotFoundException;
import dev.thural.quietspace.core.security.port.JwtTokenService;
import dev.thural.quietspace.domain.user.token.Token;
import dev.thural.quietspace.domain.user.token.TokenRepository;
import dev.thural.quietspace.domain.user.token.TokenService;
import dev.thural.quietspace.core.security.SecurityAuditService;
import dev.thural.quietspace.domain.user.User;
import dev.thural.quietspace.domain.user.UserRepository;
import dev.thural.quietspace.domain.user.UserService;
import dev.thural.quietspace.domain.user.auth.dto.AuthRequest;
import dev.thural.quietspace.domain.user.auth.dto.AuthResponse;
import dev.thural.quietspace.domain.user.auth.dto.RegistrationRequest;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserService userService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtTokenService jwtTokenService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private TokenRepository tokenRepository;
    @Mock
    private TokenService tokenService;
    @Mock
    private TransactionalEventPublisher eventPublisher;
    @Mock
    private SecurityAuditService auditService;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private MeterRegistry meterRegistry;

    @InjectMocks
    private AuthService authService;

    private RegistrationRequest registrationRequest;
    private AuthRequest authRequest;
    private User user;
    private UUID userId;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        user = User.builder()
                .id(userId)
                .username("testuser")
                .firstname("Test")
                .lastname("User")
                .email("test@example.com")
                .password("encodedPassword")
                .role(Role.USER)
                .accountLocked(false)
                .enabled(false)
                .build();

        registrationRequest = RegistrationRequest.builder()
                .username("testuser")
                .firstname("Test")
                .lastname("User")
                .email("test@example.com")
                .password("rawPassword")
                .build();

        authRequest = AuthRequest.builder()
                .email("test@example.com")
                .password("rawPassword")
                .build();

        ReflectionTestUtils.setField(authService, "activationUrl", "http://localhost:8080/activate");
    }

    @Test
    void register_givenValidRequest_shouldSaveUserAndSendEmail() {
        when(passwordEncoder.encode("rawPassword")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        authService.register(registrationRequest);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();

        assertThat(savedUser.getUsername()).isEqualTo("testuser");
        assertThat(savedUser.getFirstname()).isEqualTo("Test");
        assertThat(savedUser.getLastname()).isEqualTo("User");
        assertThat(savedUser.getEmail()).isEqualTo("test@example.com");
        assertThat(savedUser.getPassword()).isEqualTo("encodedPassword");
        assertThat(savedUser.getRole()).isEqualTo(Role.USER);
        assertThat(savedUser.isAccountLocked()).isFalse();
        assertThat(savedUser.isEnabled()).isFalse();
        assertThat(savedUser.getProfileSettings()).isNotNull();

        verify(eventPublisher).publish(anyString(), any(), any(UserRegisteredEvent.class));
    }

    @Test
    void register_whenPublisherFails_shouldPropagate() {
        when(passwordEncoder.encode(anyString())).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenReturn(user);
        doThrow(new RuntimeException("Broker error")).when(eventPublisher).publish(anyString(), any(), any(UserRegisteredEvent.class));

        assertThatThrownBy(() -> authService.register(registrationRequest))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Broker error");
    }

    @Test
    void authenticate_givenValidCredentials_shouldReturnAuthResponseWithTokens() {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(user);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtTokenService.generateToken(any(), any(User.class))).thenReturn("access-token");
        when(jwtTokenService.generateRefreshToken(any(), any(User.class))).thenReturn("refresh-token");

        AuthResponse response = authService.authenticate(authRequest);

        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getRefreshToken()).isEqualTo("refresh-token");
        assertThat(response.getUserId()).isEqualTo(userId.toString());
        assertThat(response.getMessage()).contains("successful");
    }

    @Test
    void authenticate_givenBadCredentials_shouldThrow() {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> authService.authenticate(authRequest))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void activateAccount_givenValidToken_shouldReturnActivated() {
        Token validToken = Token.builder()
                .token("valid-code")
                .expireDate(OffsetDateTime.now().plusMinutes(15))
                .userId(userId)
                .build();
        when(tokenRepository.findByToken("valid-code")).thenReturn(Optional.of(validToken));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ActivationResult result = authService.activateAccount("valid-code");

        assertThat(result).isEqualTo(new Activated());
        assertThat(user.isEnabled()).isTrue();
        assertThat(validToken.getValidateDate()).isNotNull();
    }

    @Test
    void activateAccount_givenAlreadyActivatedAccount_shouldReturnAlreadyActivated() {
        user.setEnabled(true);
        Token validToken = Token.builder()
                .token("used-code")
                .expireDate(OffsetDateTime.now().plusMinutes(15))
                .userId(userId)
                .build();
        when(tokenRepository.findByToken("used-code")).thenReturn(Optional.of(validToken));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ActivationResult result = authService.activateAccount("used-code");

        assertThat(result).isEqualTo(new AlreadyActivated());
        assertThat(validToken.getValidateDate()).isNull();
    }

    @Test
    void activateAccount_givenExpiredToken_shouldResendEmailAndReturnExpired() {
        Token expiredToken = Token.builder()
                .token("expired-code")
                .expireDate(OffsetDateTime.now().minusMinutes(5))
                .userId(userId)
                .build();
        when(tokenRepository.findByToken("expired-code")).thenReturn(Optional.of(expiredToken));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ActivationResult result = authService.activateAccount("expired-code");

        assertThat(result).isEqualTo(new Expired());
        assertThat(user.isEnabled()).isFalse();
        verify(eventPublisher).publish(anyString(), any(), any(UserRegisteredEvent.class));
    }

    @Test
    void activateAccount_givenNonExistentToken_shouldReturnInvalidToken() {
        when(tokenRepository.findByToken("bad-code")).thenReturn(Optional.empty());

        ActivationResult result = authService.activateAccount("bad-code");

        assertThat(result).isEqualTo(new InvalidToken());
    }

    @Test
    void signout_givenValidHeader_shouldBlacklistAndClearContext() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("testuser", null, Collections.emptyList()));
        when(tokenRepository.existsByToken(anyString())).thenReturn(false);
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));
        when(userService.getSignedUser()).thenReturn(user);

        authService.signout("Bearer some.jwt.token");

        verify(tokenRepository).save(any(Token.class));
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void signout_givenNullHeader_shouldDoNothing() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("testuser", null, Collections.emptyList()));

        authService.signout(null);

        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void signout_givenNonBearerHeader_shouldDoNothing() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("testuser", null, Collections.emptyList()));

        authService.signout("Basic some.token");

        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void refreshToken_givenValidToken_shouldReturnTokenRefreshed() {
        when(jwtTokenService.extractUsername("valid-refresh-token")).thenReturn("testuser");
        when(jwtTokenService.isTokenValid("valid-refresh-token", user)).thenReturn(true);
        when(jwtTokenService.generateToken(any(), any(User.class))).thenReturn("new-access-token");
        when(jwtTokenService.generateRefreshToken(any(), any(User.class))).thenReturn("new-refresh-token");
        when(jwtTokenService.extractJti(anyString())).thenReturn("jti-123");
        when(tokenRepository.existsByToken("valid-refresh-token")).thenReturn(false);
        when(tokenRepository.findByJti("jti-123")).thenReturn(Optional.empty());
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));

        TokenRefreshResult result = authService.refreshToken("Bearer valid-refresh-token");

        assertThat(result).isInstanceOfSatisfying(TokenRefreshed.class, refreshed -> {
            assertThat(refreshed.accessToken()).isEqualTo("new-access-token");
            assertThat(refreshed.refreshToken()).isEqualTo("new-refresh-token");
            assertThat(refreshed.refreshTokenId()).isEqualTo("jti-123");
            assertThat(refreshed.userId()).isEqualTo(userId.toString());
        });
    }

    @Test
    void refreshToken_givenBlacklistedToken_shouldReturnRefreshRejectedBlacklisted() {
        when(tokenRepository.existsByToken("blacklisted-token")).thenReturn(true);

        TokenRefreshResult result = authService.refreshToken("Bearer blacklisted-token");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.BLACKLISTED));
    }

    @Test
    void refreshToken_givenNonBearerHeader_shouldReturnRefreshRejectedMissingHeader() {
        TokenRefreshResult result = authService.refreshToken("InvalidHeader");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.MISSING_HEADER));
    }

    @Test
    void refreshToken_givenNullHeader_shouldReturnRefreshRejectedMissingHeader() {
        TokenRefreshResult result = authService.refreshToken(null);

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.MISSING_HEADER));
    }

    @Test
    void refreshToken_givenBlankToken_shouldReturnRefreshRejectedInvalid() {
        TokenRefreshResult result = authService.refreshToken("Bearer ");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.INVALID));
    }

    @Test
    void refreshToken_givenUnparseableToken_shouldReturnRefreshRejectedInvalid() {
        when(tokenRepository.existsByToken("bad-token")).thenReturn(false);
        when(jwtTokenService.extractUsername("bad-token")).thenThrow(new RuntimeException("malformed"));
        when(jwtTokenService.isTokenExpired("bad-token")).thenReturn(false);

        TokenRefreshResult result = authService.refreshToken("Bearer bad-token");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.INVALID));
        verify(auditService).logEvent(eq("TOKEN_REFRESH_FAILED"), anyString(), anyString());
    }

    @Test
    void refreshToken_givenExpiredToken_shouldReturnRefreshRejectedExpired() {
        when(tokenRepository.existsByToken("expired-token")).thenReturn(false);
        when(jwtTokenService.extractUsername("expired-token")).thenReturn("testuser");
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));
        when(jwtTokenService.isTokenValid("expired-token", user)).thenReturn(false);
        when(jwtTokenService.isTokenExpired("expired-token")).thenReturn(true);

        TokenRefreshResult result = authService.refreshToken("Bearer expired-token");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.EXPIRED));
        verify(auditService).logEvent(eq("TOKEN_REFRESH_FAILED"), eq("testuser"), anyString());
    }

    @Test
    void refreshToken_givenReusedToken_shouldReturnRefreshRejectedReplayDetected() {
        Token usedToken = Token.builder()
                .token("used-token")
                .jti("jti-used")
                .used(true)
                .build();
        when(tokenRepository.existsByToken("used-token")).thenReturn(false);
        when(jwtTokenService.extractUsername("used-token")).thenReturn("testuser");
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));
        when(jwtTokenService.isTokenValid("used-token", user)).thenReturn(true);
        when(jwtTokenService.extractJti("used-token")).thenReturn("jti-used");
        when(tokenRepository.findByJti("jti-used")).thenReturn(Optional.of(usedToken));

        TokenRefreshResult result = authService.refreshToken("Bearer used-token");

        assertThat(result).isEqualTo(new RefreshRejected(RejectionReason.REPLAY_DETECTED));
        verify(auditService).logEvent(eq("TOKEN_REPLAY_DETECTED"), eq("testuser"), anyString());
        verify(jwtTokenService, never()).generateToken(any(), any(User.class));
    }

    @Test
    void addToBlacklist_givenNewToken_shouldSave() {
        when(tokenRepository.existsByToken("some.jwt")).thenReturn(false);
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));

        authService.addToBlacklist("Bearer some.jwt", "testuser");

        verify(tokenRepository).save(any(Token.class));
    }

    @Test
    void addToBlacklist_givenAlreadyBlacklisted_shouldNotSave() {
        when(tokenRepository.existsByToken("some.jwt")).thenReturn(true);
        when(userRepository.findUserByUsername("testuser")).thenReturn(Optional.of(user));

        authService.addToBlacklist("Bearer some.jwt", "testuser");

        verify(tokenRepository, never()).save(any(Token.class));
    }

    @Test
    void resendActivationToken_givenEnabledAccount_shouldReturnAlreadyActivated() {
        user.setEnabled(true);
        when(userRepository.findUserEntityByEmail("test@example.com")).thenReturn(Optional.of(user));

        ActivationResult result = authService.resendActivationToken("test@example.com");

        assertThat(result).isEqualTo(new AlreadyActivated());
    }

    @Test
    void resendActivationToken_givenDisabledAccount_shouldResendEmail() {
        when(userRepository.findUserEntityByEmail("test@example.com")).thenReturn(Optional.of(user));

        ActivationResult result = authService.resendActivationToken("test@example.com");

        assertThat(result).isEqualTo(new ActivationResent());
        verify(eventPublisher).publish(anyString(), any(), any(UserRegisteredEvent.class));
    }

    @Test
    void resendActivationToken_givenUnknownEmail_shouldThrow() {
        when(userRepository.findUserEntityByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resendActivationToken("unknown@example.com"))
                .isInstanceOf(UserNotFoundException.class);
    }
}
