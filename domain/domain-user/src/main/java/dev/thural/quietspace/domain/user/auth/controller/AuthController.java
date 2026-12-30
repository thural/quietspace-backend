package dev.thural.quietspace.domain.user.auth.controller;

import dev.thural.quietspace.core.shared.model.CustomErrorResponse;
import dev.thural.quietspace.domain.user.auth.Activated;
import dev.thural.quietspace.domain.user.auth.ActivationResent;
import dev.thural.quietspace.domain.user.auth.ActivationResult;
import dev.thural.quietspace.domain.user.auth.AlreadyActivated;
import dev.thural.quietspace.domain.user.auth.AuthService;
import dev.thural.quietspace.domain.user.auth.Expired;
import dev.thural.quietspace.domain.user.auth.InvalidToken;
import dev.thural.quietspace.domain.user.auth.RefreshRejected;
import dev.thural.quietspace.domain.user.auth.TokenRefreshed;
import dev.thural.quietspace.domain.user.auth.dto.AuthRequest;
import dev.thural.quietspace.domain.user.auth.dto.AuthResponse;
import dev.thural.quietspace.domain.user.auth.dto.RegistrationRequest;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication")
@SecurityRequirement(name = "bearerAuth")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody @Valid RegistrationRequest request) {
        authService.register(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/authenticate")
    public ResponseEntity<AuthResponse> authenticate(@RequestBody AuthRequest request) {
        return ResponseEntity.ok(authService.authenticate(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody AuthRequest request) {
        return ResponseEntity.ok(authService.authenticate(request));
    }

    @PostMapping("/activate-account")
    public ResponseEntity<CustomErrorResponse> confirm(@RequestParam String token) {
        return switch (authService.activateAccount(token)) {
            case Activated ignored -> ResponseEntity.ok().build();
            case InvalidToken ignored -> activationError("invalid token, please try again");
            case Expired ignored -> activationError(
                    "activation token has expired... a new token has been sent");
            case AlreadyActivated ignored -> activationError(
                    "invalid request: account has already been activated");
            case ActivationResent ignored -> activationError("activation token has been resent");
        };
    }

    @PostMapping("/signout")
    ResponseEntity<Void> signout(@RequestHeader("Authorization") String authHeader) {
        authService.signout(authHeader);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@RequestHeader("Authorization") String authHeader) {
        authService.signout(authHeader);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/refresh-token")
    ResponseEntity<AuthResponse> refreshToken(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return switch (authService.refreshToken(authHeader)) {
            case TokenRefreshed refreshed -> ResponseEntity.ok(AuthResponse.builder()
                    .accessToken(refreshed.accessToken())
                    .refreshToken(refreshed.refreshToken())
                    .refreshTokenId(refreshed.refreshTokenId())
                    .userId(refreshed.userId())
                    .message("token was refreshed")
                    .build());
            case RefreshRejected rejected -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthResponse.builder()
                            .message("token refresh failed")
                            .build());
        };
    }

    @PostMapping("/refresh")
    ResponseEntity<AuthResponse> refresh(
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        return refreshToken(authHeader);
    }

    @PostMapping("/resend-code")
    ResponseEntity<CustomErrorResponse> resendActivationEmail(@RequestParam String email) {
        return switch (authService.resendActivationToken(email)) {
            case ActivationResent ignored -> ResponseEntity.ok().build();
            case AlreadyActivated ignored -> activationError(
                    "invalid request: account has already been activated");
            case Activated ignored -> ResponseEntity.ok().build();
            case Expired ignored -> activationError(
                    "activation token has expired... a new token has been sent");
            case InvalidToken ignored -> activationError("invalid token, please try again");
        };
    }

    private ResponseEntity<CustomErrorResponse> activationError(String message) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(CustomErrorResponse.builder()
                        .status(HttpStatus.BAD_REQUEST.name())
                        .message(message)
                        .timestamp(new Date())
                        .build());
    }

}
