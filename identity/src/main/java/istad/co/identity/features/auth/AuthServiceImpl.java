package istad.co.identity.features.auth;

import istad.co.identity.domain.Authority;
import istad.co.identity.domain.NotificationType;
import istad.co.identity.domain.User;
import istad.co.identity.domain.UserAuthority;
import istad.co.identity.domain.status.UserStatus;
import istad.co.identity.event.UserLoggedInEvent;
import istad.co.identity.event.UserRegisteredEvent;
import istad.co.identity.features.auth.dto.ChangePasswordRequest;

import istad.co.identity.features.auth.dto.LoginRequest;
import istad.co.identity.features.auth.dto.RegisterRequest;
import istad.co.identity.features.authority.AuthorityRepository;
import istad.co.identity.features.client.NotificationClient;
import istad.co.identity.features.client.dto.NotificationRequest;
import istad.co.identity.features.emailverification.EmailVerificationService;
import istad.co.identity.features.emailverification.EmailVerificationTokenService;
import istad.co.identity.features.event.UserEventProducer;
import istad.co.identity.features.user.UserRepository;
import istad.co.identity.features.user.UserService;
import istad.co.identity.features.user.dto.UserCreateRequest;
import istad.co.identity.features.user.dto.UserResponse;
import istad.co.identity.mapper.UserMapper;
import istad.co.identity.util.exception.BadRequestException;
import istad.co.identity.util.exception.ConflictException;
import istad.co.identity.util.exception.NotFoundException;
import istad.co.identity.util.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;


@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AuthServiceImpl implements AuthService{

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuthorityRepository authorityRepository;
    private final EmailVerificationService emailVerificationService;
    private final UserEventProducer userEventProducer;
    private final NotificationClient notificationClient;

    public UserResponse register(RegisterRequest request) {
        log.info("Registering user: {}", request.username());

        // Validations
        validatePasswords(request.password(), request.confirmedPassword());
        validateTermsAcceptance(request.acceptTerms());
        checkUserExists(request.username(), request.email());

        // Create user
        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .firstName(request.firstName())
                .lastName(request.lastName())
                .timezone(request.timezone())
                .profileImage("default.png")
                .status(UserStatus.PENDING_VERIFICATION)
                .emailVerified(false)
                .isEnabled(true)
                .build();

        user = userRepository.save(user);

        // Assign default USER authority
        assignDefaultAuthority(user);

        // Generate email verification token
        emailVerificationService.generateAndSendToken(user);

        // Publish event
        userEventProducer.publishUserRegistered(
                UserRegisteredEvent.builder()
                        .userId(user.getId())
                        .uuid(user.getUuid())
                        .email(user.getEmail())
                        .username(user.getUsername())
                        .timestamp(LocalDateTime.now())
                        .build()
        );

        // Send welcome notification (async via Kafka - notification service will consume)
        try {
            notificationClient.sendNotification(
                    NotificationRequest.builder()
                            .userId(user.getId())
                            .email(user.getEmail())
                            .type(NotificationType.EMAIL)
                            .template("welcome-email")
                            .data(Map.of(
                                    "username", user.getUsername(),
                                    "firstName", user.getFirstName() != null ? user.getFirstName() : user.getUsername()
                            ))
                            .build()
            );
        } catch (Exception e) {
            log.error("Failed to send welcome notification", e);
            // Don't fail registration if notification fails
        }

        return userMapper.toUserResponse(user);
    }

    @Override
    public UserResponse findMe(Authentication authentication) {
        String username = authentication.getName();
        User user = userRepository.findByUsernameAndIsEnabledTrue(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return userMapper.toUserResponse(user);
    }

    @Override
    public void changePassword(Authentication authentication, ChangePasswordRequest changePasswordRequest) {
        validatePasswords(changePasswordRequest.password(), changePasswordRequest.confirmedPassword());

        User user = userRepository.findByUsernameAndIsEnabledTrue(authentication.getName())
                .orElseThrow(() -> new NotFoundException("User not found"));

        if (!passwordEncoder.matches(changePasswordRequest.oldPassword(), user.getPassword())) {
            throw new BadRequestException("Old password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(changePasswordRequest.password()));
        userRepository.save(user);

        log.info("Password changed for user: {}", authentication.getName());
    }

    @Override
    public void isNotAuthenticated(Authentication authentication) {

        if (authentication != null && authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User is already authenticated");
        }

    }

    @Transactional(readOnly = true)
    public UserResponse login(LoginRequest request) {
        log.info("User login attempt: {}", request.username());

        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new UnauthorizedException("Invalid credentials");
        }

        if (!user.getIsEnabled()) {
            throw new UnauthorizedException("Account is disabled");
        }

        // Update last login
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        // Publish login event
        userEventProducer.publishUserLoggedIn(
                UserLoggedInEvent.builder()
                        .userId(user.getId())
                        .username(user.getUsername())
                        .ipAddress(user.getIpAddress())
                        .timestamp(LocalDateTime.now())
                        .build()
        );

        return userMapper.toUserResponse(user);
    }

    public void changePassword(String username, ChangePasswordRequest request) {
        validatePasswords(request.password(), request.confirmedPassword());

        User user = userRepository.findByUsernameAndIsEnabledTrue(username)
                .orElseThrow(() -> new NotFoundException("User not found"));

        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            throw new BadRequestException("Old password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(request.password()));
        userRepository.save(user);

        log.info("Password changed for user: {}", username);
    }

    @Transactional(readOnly = true)
    public UserResponse findByUsername(String username) {
        User user = userRepository.findByUsernameAndIsEnabledTrue(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
        return userMapper.toUserResponse(user);
    }

    // Helper methods
    private void validatePasswords(String password, String confirmedPassword) {
        if (!password.equals(confirmedPassword)) {
            throw new BadRequestException("Passwords do not match");
        }
    }

    private void validateTermsAcceptance(Boolean acceptTerms) {
        if (acceptTerms == null || !acceptTerms) {
            throw new BadRequestException("Terms and conditions must be accepted");
        }
    }

    private void checkUserExists(String username, String email) {
        if (userRepository.existsByUsername(username)) {
            throw new ConflictException("Username already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email already exists");
        }
    }

    private void assignDefaultAuthority(User user) {
        Authority userAuthority = authorityRepository.findByName("USER")
                .orElseThrow(() -> new IllegalStateException("USER authority not found"));

        UserAuthority userAuth = new UserAuthority();
        userAuth.setUser(user);
        userAuth.setAuthority(userAuthority);
        user.getUserAuthorities().add(userAuth);
    }


}
