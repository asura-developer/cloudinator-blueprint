package istad.co.identity.features.emailverification;

import istad.co.identity.base.BasedMessage;
import istad.co.identity.features.emailverification.dto.EmailVerifyRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/email-verification")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    @PostMapping("/verify")
    public ResponseEntity<BasedMessage> verify(@Valid @RequestBody EmailVerifyRequest request) {
        emailVerificationService.verify(request);
        return ResponseEntity.ok(new BasedMessage("Email verified successfully"));
    }

    @PostMapping("/resend")
    public ResponseEntity<BasedMessage> resend(@RequestParam String username) {
        emailVerificationService.resendToken(username);
        return ResponseEntity.ok(new BasedMessage("Verification code sent"));
    }
}
