package dev.thural.quietspace.domain.user.auth;

import dev.thural.quietspace.core.shared.enums.StatusType;
import dev.thural.quietspace.core.eventing.TransactionalEventPublisher;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import dev.thural.quietspace.core.shared.exception.CustomErrorException;
import dev.thural.quietspace.core.shared.exception.UserNotFoundException;
import dev.thural.quietspace.core.security.port.JwtTokenService;
import dev.thural.quietspace.domain.user.token.Token;
import dev.thural.quietspace.domain.user.token.TokenRepository;
import dev.thural.quietspace.domain.user.token.TokenService;
import dev.thural.quietspace.core.security.SecurityAuditService;
import dev.thural.quietspace.domain.user.profile.ProfileSettings;
import dev.thural.quietspace.domain.user.User;
import dev.thural.quietspace.domain.user.UserRepository;
import dev.thural.quietspace.domain.user.UserService;
import dev.thural.quietspace.domain.user.auth.dto.AuthRequest;
import dev.thural.quietspace.domain.user.auth.dto.AuthResponse;
import dev.thural.quietspace.domain.user.auth.dto.RegistrationRequest;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

import static dev.thural.quietspace.core.shared.enums.Role.USER;
import static dev.thural.quietspace.core.shared.enums.StatusType.OFFLINE;
import static dev.thural.quietspace.core.shared.enums.StatusType.ONLINE;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final AuthenticationManager authenticationManager;
    private final TokenRepository tokenRepository;
    private final TokenService tokenService;
    private final SecurityAuditService auditService;
    private final MeterRegistry meterRegistry;
    private final TransactionalEventPublisher eventPublisher;

    @Value("${spring.application.mailing.frontend.activation-url}")
    private String activationUrl;

    @Value("${spring.application.security.jwt.refresh-token.expiration:604800000}")
    private long refreshTokenExpiration;

    public void register(RegistrationRequest request) {
        log.info("registering new user with email: {}", request.getEmail());
        auditService.logRegistration(request.getEmail());

        if (userRepository.existsByEmail(request.getEmail()) || userRepository.existsByUsername(request.getUsername())) {
            auditService.logEvent("REGISTRATION_FAILED", request.getEmail(), "email or username already taken");
            throw new CustomErrorException(HttpStatus.BAD_REQUEST, "email or username is already taken");
        }

        User user = User.builder()
                .username(request.getUsername())
                .firstname(request.getFirstname())
                .lastname(request.getLastname())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .accountLocked(false)
                .enabled(false)
                .role(USER)
                .build();

        ProfileSettings settings = new ProfileSettings(user);
        user.setProfileSettings(settings);

        User savedUser = userRepository.save(user);

        // Generate activation code and save token in same transaction
        String activationCode = generateAndSaveActivationToken(savedUser);

        // Publish domain event for async notification handling
        eventPublisher.publish("User", savedUser.getId(), new UserRegisteredEvent(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getEmail(),
                activationCode
        ));

        auditService.logRegistration(savedUser.getEmail());
    }

    @Transactional
    public AuthResponse authenticate(AuthRequest request) {
        log.info("authenticating user by email: {}", request.getEmail());
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getEmail(),
                            request.getPassword()
                    )
            );

            var claims = new HashMap<String, Object>();
            User user = ((User) auth.getPrincipal());
            if (user == null) throw new IllegalStateException("authenticated principal cannot be null");
            claims.put("fullName", user.getFullName());

            String jwtAccessToken = jwtTokenService.generateToken(claims, user);
            String jwtRefreshToken = jwtTokenService.generateRefreshToken(claims, user);
            log.info("jwt token generated successfully for user: {}", user.getUsername());
            auditService.logLoginSuccess(user.getEmail());
            meterRegistry.counter("auth.login.success").increment();
            // NOTE: refresh records store the JTI in the token column (blacklist
            // records store the full JWT), matching pre-refactor semantics so the
            // existsByToken blacklist check in refreshToken() keeps working.
            tokenService.saveRefreshToken(user.getId(), user.getEmail(),
                    jwtTokenService.extractJti(jwtRefreshToken),
                    jwtTokenService.extractJti(jwtRefreshToken),
                    refreshTokenExpiration);

            setOnlineStatus(user.getEmail(), ONLINE);

            return AuthResponse.builder()
                    .message("authentication was successful")
                    .userId(user.getId().toString())
                    .accessToken(jwtAccessToken)
                    .refreshToken(jwtRefreshToken)
                    .refreshTokenId(jwtTokenService.extractJti(jwtRefreshToken))
                    .build();
        } catch (UsernameNotFoundException e) {
            auditService.logLoginFailure(request.getEmail());
            meterRegistry.counter("auth.login.failure").increment();
            throw new org.springframework.security.authentication.BadCredentialsException("Invalid credentials");
        }
    }

    @Transactional
    public ActivationResult activateAccount(String token) {
        Token existingToken = tokenRepository.findByToken(token).orElse(null);
        if (existingToken == null) {
            return new InvalidToken();
        }

        User user = userRepository.findById(existingToken.getUserId())
                .orElseThrow(UserNotFoundException::new);
        if (user.isEnabled()) {
            return new AlreadyActivated();
        }

        if (OffsetDateTime.now().isAfter(existingToken.getExpireDate())) {
            sendValidationEmail(user);
            return new Expired();
        }

        user.setEnabled(true);
        existingToken.setValidateDate(OffsetDateTime.now());
        auditService.logAccountActivation(user.getEmail());
        return new Activated();
    }

    @Transactional
    public void signout(String authHeader) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        String currentUserName = authentication != null ? authentication.getName() : "unknown";
        auditService.logLogout(currentUserName);
        log.info("user signing out: {}", currentUserName);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            addToBlacklist(authHeader, currentUserName);
            setOnlineStatus(OFFLINE);
            SecurityContextHolder.clearContext();
        }
    }

    private String generateAndSaveActivationToken(User user) {
        String activationCode = generateActivationCode(6);

        Token token = Token.builder()
                .token(activationCode)
                .email(user.getEmail())
                .expireDate(OffsetDateTime.now().plusMinutes(15))
                .userId(user.getId())
                .build();

        tokenRepository.save(token);
        return activationCode;
    }

    public void sendValidationEmail(User user) {
        log.info("sending activation code to email address: {}", user.getEmail());
        String newActivationCode = generateAndSaveActivationToken(user);

        // Publish domain event for async notification handling
        eventPublisher.publish("User", user.getId(), new UserRegisteredEvent(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                newActivationCode
        ));
    }

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private String generateActivationCode(int length) {
        String characters = "0123456789";
        StringBuilder generatedCode = new StringBuilder();

        for (int i = 0; i < length; i++) {
            int randomIndex = SECURE_RANDOM.nextInt(characters.length());
            generatedCode.append(characters.charAt(randomIndex));
        }

        log.info("generated activation code for user");
        return generatedCode.toString();
    }

    public void addToBlacklist(String authHeader, String username) {
        String jwtToken = authHeader.substring(7);
        boolean isBlacklisted = tokenRepository.existsByToken(jwtToken);
        User user = userRepository.findUserByUsername(username)
                .orElseThrow(UserNotFoundException::new);
        if (!isBlacklisted) saveToken(jwtToken, user);
    }

    private void saveToken(String jwtToken, User user) {
        var jti = jwtTokenService.extractJti(jwtToken);
        meterRegistry.counter("auth.token.revoked").increment();
        tokenRepository.save(Token.builder()
                .token(jwtToken)
                .jti(jti)
                .email(user.getEmail())
                .userId(user.getId())
                .build());
    }

    public TokenRefreshResult refreshToken(String authHeader) {
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
            return new RefreshRejected(RejectionReason.MISSING_HEADER);
        }

        String refreshToken = authHeader.substring(7);
        if (!StringUtils.hasText(refreshToken)) {
            return new RefreshRejected(RejectionReason.INVALID);
        }
        if (tokenRepository.existsByToken(refreshToken)) {
            return new RefreshRejected(RejectionReason.BLACKLISTED);
        }

        String username;
        try {
            username = jwtTokenService.extractUsername(refreshToken);
        } catch (RuntimeException e) {
            return rejectInvalidOrExpired(refreshToken, "unknown");
        }
        if (!StringUtils.hasText(username)) {
            return new RefreshRejected(RejectionReason.INVALID);
        }

        var userOptional = userRepository.findUserByUsername(username);
        if (userOptional.isEmpty()) {
            return new RefreshRejected(RejectionReason.INVALID);
        }
        User user = userOptional.get();
        if (!jwtTokenService.isTokenValid(refreshToken, user)) {
            return rejectInvalidOrExpired(refreshToken, username);
        }

        String jti;
        try {
            jti = jwtTokenService.extractJti(refreshToken);
        } catch (RuntimeException e) {
            return rejectInvalidOrExpired(refreshToken, username);
        }
        var storedToken = tokenRepository.findByJti(jti);

        if (storedToken.isPresent()) {
            if (storedToken.get().isUsed()) {
                auditService.logEvent("TOKEN_REPLAY_DETECTED", username, "refresh token replay attack detected");
                return new RefreshRejected(RejectionReason.REPLAY_DETECTED);
            }
            storedToken.get().setUsed(true);
            tokenRepository.save(storedToken.get());
        }

        var claims = new HashMap<String, Object>();
        claims.put("fullName", user.getFullName());
        String newAccessToken = jwtTokenService.generateToken(claims, user);
        String newRefreshToken = jwtTokenService.generateRefreshToken(claims, user);
        tokenService.saveRefreshToken(user.getId(), user.getEmail(),
                jwtTokenService.extractJti(newRefreshToken),
                jwtTokenService.extractJti(newRefreshToken),
                refreshTokenExpiration);

        auditService.logTokenRefresh(username);
        meterRegistry.counter("auth.token.refresh").increment();

        return new TokenRefreshed(
                newAccessToken,
                newRefreshToken,
                jwtTokenService.extractJti(newRefreshToken),
                String.valueOf(user.getId())
        );
    }

    private TokenRefreshResult rejectInvalidOrExpired(String refreshToken, String username) {
        RejectionReason reason;
        try {
            reason = jwtTokenService.isTokenExpired(refreshToken)
                    ? RejectionReason.EXPIRED
                    : RejectionReason.INVALID;
        } catch (RuntimeException e) {
            reason = RejectionReason.INVALID;
        }
        auditService.logEvent("TOKEN_REFRESH_FAILED", username, "invalid or expired refresh token");
        return new RefreshRejected(reason);
    }

    @Transactional
    public ActivationResult resendActivationToken(String email) {
        User foundUser = userRepository
                .findUserEntityByEmail(email).orElseThrow(UserNotFoundException::new);
        if (foundUser.isEnabled()) {
            return new AlreadyActivated();
        }
        sendValidationEmail(foundUser);
        return new ActivationResent();
    }

    private void setOnlineStatus(StatusType type) {
        // TODO: consider user settings after implementation
        User user = userService.getSignedUser();
        user.setStatusType(type);
    }

    private void setOnlineStatus(String email, StatusType type) {
        // TODO: consider user settings after implementation
        userRepository.findUserEntityByEmail(email)
                .ifPresent(user -> user.setStatusType(type));
    }
}