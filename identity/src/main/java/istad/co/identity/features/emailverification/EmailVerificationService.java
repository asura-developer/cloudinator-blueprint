package istad.co.identity.features.emailverification;

import istad.co.identity.domain.EmailVerificationToken;
import istad.co.identity.domain.NotificationType;
import istad.co.identity.domain.User;
import istad.co.identity.domain.status.UserStatus;
import istad.co.identity.event.UserVerifiedEvent;
import istad.co.identity.features.client.NotificationClient;
import istad.co.identity.features.client.dto.NotificationRequest;
import istad.co.identity.features.emailverification.dto.EmailVerifyRequest;
import istad.co.identity.features.event.UserEventProducer;
import istad.co.identity.features.user.UserRepository;
import istad.co.identity.util.RandomUtil;
import istad.co.identity.util.exception.BadRequestException;
import istad.co.identity.util.exception.NotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailVerificationService {

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final UserEventProducer userEventProducer;
    private final NotificationClient notificationClient;

    @Transactional
    public void generateAndSendToken(User user) {
        // Delete existing tokens
        tokenRepository.deleteByUser(user);

        // Generate new token
        String token = RandomUtil.generate6Digits();
        LocalDateTime expiration = LocalDateTime.now().plusMinutes(15);

        EmailVerificationToken verificationToken = new EmailVerificationToken();
        verificationToken.setToken(token);
        verificationToken.setExpiration(expiration);
        verificationToken.setUser(user);
        tokenRepository.save(verificationToken);

        // Send verification email
        try {
            notificationClient.sendNotification(
                    NotificationRequest.builder()
                            .userId(user.getId())
                            .email(user.getEmail())
                            .type(NotificationType.EMAIL)
                            .template("email-verification")
                            .data(Map.of(
                                    "token", token,
                                    "username", user.getUsername(),
                                    "expirationMinutes", "15"
                            ))
                            .build()
            );
            log.info("Verification email sent to: {}", user.getEmail());
        } catch (Exception e) {
            log.error("Failed to send verification email", e);
            throw new BadRequestException("Failed to send verification email");
        }
    }

    @Transactional
    public void verify(EmailVerifyRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new NotFoundException("User not found"));

        EmailVerificationToken token = tokenRepository.getByToken(request.token())
                .orElseThrow(() -> new BadRequestException("Invalid verification token"));

        if (!token.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Token does not belong to this user");
        }

        if (token.isExpired()) {
            throw new BadRequestException("Verification token has expired");
        }

        if (token.getVerified()) {
            throw new BadRequestException("Token already used");
        }

        // Verify user
        user.setEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        token.setVerified(true);

        userRepository.save(user);
        tokenRepository.save(token);

        // Publish event
        userEventProducer.publishUserVerified(
                UserVerifiedEvent.builder()
                        .userId(user.getId())
                        .email(user.getEmail())
                        .timestamp(LocalDateTime.now())
                        .build()
        );

        log.info("User verified: {}", user.getUsername());
    }

    @Transactional
    public void resendToken(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));

        if (user.getEmailVerified()) {
            throw new BadRequestException("Email already verified");
        }

        generateAndSendToken(user);
    }
}
