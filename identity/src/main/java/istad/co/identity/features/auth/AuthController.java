package istad.co.identity.features.auth;

import istad.co.identity.base.BasedMessage;
import istad.co.identity.base.BasedResponse;
import istad.co.identity.features.auth.dto.ChangePasswordRequest;
import istad.co.identity.features.auth.dto.LoginRequest;
import istad.co.identity.features.auth.dto.RegisterRequest;
import istad.co.identity.features.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<BasedResponse<UserResponse>> register(
            @Valid @RequestBody RegisterRequest request) {
        UserResponse response = authService.register(request);
        return ResponseEntity.ok(new BasedResponse<UserResponse>()
                .setPayload(response));
    }

    @PostMapping("/login")
    public ResponseEntity<BasedResponse<UserResponse>> login(
            @Valid @RequestBody LoginRequest request) {
        log.info("Login request: {}", request);
        UserResponse response = authService.login(request);
        System.out.println("Login successful for user: " + response);
        return ResponseEntity.ok(new BasedResponse<UserResponse>()
                .setPayload(response));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BasedResponse<UserResponse>> getCurrentUser(
            Authentication authentication) {
        UserResponse response = authService.findByUsername(authentication.getName());
        return ResponseEntity.ok(new BasedResponse<UserResponse>()
                .setPayload(response));
    }

    @PutMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BasedMessage> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(authentication, request);
        return ResponseEntity.ok(new BasedMessage("Password changed successfully"));
    }
}


