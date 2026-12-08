package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.OtpProperties;
import com.srhcodeverse.backend.dto.AuthResponse;
import com.srhcodeverse.backend.dto.OtpRequestResponse;
import com.srhcodeverse.backend.dto.RecoveryCompleteRequest;
import com.srhcodeverse.backend.dto.RegisterRequest;
import com.srhcodeverse.backend.entity.OtpChallenge;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.exception.OtpException;
import com.srhcodeverse.backend.repository.OtpChallengeRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/** MySQL-backed, single-use OTP challenges for registration and password recovery. */
@Service
public class OtpService {

    public static final String PURPOSE_REGISTRATION = "REGISTRATION";
    public static final String PURPOSE_RECOVERY = "PASSWORD_RECOVERY";

    private final OtpProperties properties;
    private final OtpChallengeRepository challengeRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final OtpEmailSender emailSender;
    private final String hmacSecret;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public OtpService(OtpProperties properties, OtpChallengeRepository challengeRepository,
                      UserRepository userRepository, RoleRepository roleRepository,
                      PasswordEncoder passwordEncoder, JwtUtil jwtUtil, OtpEmailSender emailSender,
                      @Value("${otp.hmac-secret:}") String hmacSecret) {
        this.properties = properties;
        this.challengeRepository = challengeRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.emailSender = emailSender;
        this.hmacSecret = hmacSecret;
    }

    @Transactional(noRollbackFor = OtpException.class)
    public OtpRequestResponse requestRegistration(RegisterRequest request) {
        requireConfigured();
        String email = normalize(request.getEmail());
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        if (username.isEmpty() || request.getPassword() == null || request.getPassword().isBlank()) {
            throw new OtpException(OtpException.Kind.INVALID_REQUEST, HttpStatus.BAD_REQUEST,
                    "Username, email and password are required.");
        }
        if (userRepository.existsByUsername(username) || userRepository.existsByEmail(email)) {
            throw new OtpException(OtpException.Kind.CONFLICT, HttpStatus.CONFLICT,
                    "An account with that username or email already exists.");
        }
        return withLock(email, PURPOSE_REGISTRATION, () ->
                issueChallenge(email, PURPOSE_REGISTRATION, username,
                        passwordEncoder.encode(request.getPassword())));
    }

    @Transactional(noRollbackFor = OtpException.class)
    public OtpRequestResponse resendRegistration(String rawEmail) {
        requireConfigured();
        String email = normalize(rawEmail);
        return withLock(email, PURPOSE_REGISTRATION, () -> {
            OtpChallenge active = challengeRepository
                    .findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                            email, PURPOSE_REGISTRATION)
                    .filter(c -> PURPOSE_REGISTRATION.equals(c.getPurpose()))
                    .orElseThrow(() -> new OtpException(OtpException.Kind.INVALID_REQUEST,
                            HttpStatus.BAD_REQUEST, "Start registration again before requesting a new code."));
            return issueChallenge(email, PURPOSE_REGISTRATION, active.getUsername(),
                    active.getPasswordHash());
        });
    }

    @Transactional(noRollbackFor = OtpException.class)
    public AuthResponse verifyRegistration(String rawEmail, String otp) {
        requireConfigured();
        String email = normalize(rawEmail);
        return withLock(email, PURPOSE_REGISTRATION, () -> {
            OtpChallenge challenge = activeChallenge(email, PURPOSE_REGISTRATION);
            verifyCode(challenge, otp);
            challenge.setConsumedAt(Instant.now());
            challengeRepository.save(challenge);

            if (userRepository.existsByUsername(challenge.getUsername())
                    || userRepository.existsByEmail(email)) {
                throw new OtpException(OtpException.Kind.CONFLICT, HttpStatus.CONFLICT,
                        "An account with that username or email already exists.");
            }
            Role role = roleRepository.findByName("STUDENT")
                    .orElseThrow(() -> new IllegalStateException("STUDENT role not seeded"));
            User user = User.builder()
                    .username(challenge.getUsername())
                    .email(email)
                    .passwordHash(challenge.getPasswordHash())
                    .role(role)
                    .build();
            try {
                user = userRepository.save(user);
            } catch (DataIntegrityViolationException ex) {
                throw new OtpException(OtpException.Kind.CONFLICT, HttpStatus.CONFLICT,
                        "An account with that username or email already exists.");
            }
            String token = jwtUtil.generateToken(user.getUsername(), role.getName(), user.getTokenVersion());
            return new AuthResponse(token, user.getUsername(), role.getName());
        });
    }

    @Transactional(noRollbackFor = OtpException.class)
    public OtpRequestResponse initiateRecovery(String rawEmail) {
        requireConfigured();
        String email = normalize(rawEmail);
        // Always return the same response; never reveal whether the account exists.
        withLock(email, PURPOSE_RECOVERY, () -> {
            Optional<User> user = userRepository.findByEmail(email);
            if (user.isPresent() && user.get().getPasswordHash() != null
                    && !user.get().getPasswordHash().isBlank()) {
                issueChallenge(email, PURPOSE_RECOVERY, user.get().getUsername(), null);
            }
            return null;
        });
        return genericRecoveryResponse();
    }

    @Transactional(noRollbackFor = OtpException.class)
    public OtpRequestResponse resendRecovery(String rawEmail) {
        requireConfigured();
        String email = normalize(rawEmail);
        withLock(email, PURPOSE_RECOVERY, () -> {
            OtpChallenge active = challengeRepository
                    .findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(
                            email, PURPOSE_RECOVERY).orElse(null);
            if (active != null) {
                issueChallenge(email, PURPOSE_RECOVERY, active.getUsername(), null);
            }
            return null;
        });
        return genericRecoveryResponse();
    }

    @Transactional(noRollbackFor = OtpException.class)
    public void completeRecovery(RecoveryCompleteRequest request) {
        requireConfigured();
        String email = normalize(request.getEmail());
        if (request.getNewPassword() == null || request.getNewPassword().isBlank()) {
            throw new OtpException(OtpException.Kind.INVALID_REQUEST, HttpStatus.BAD_REQUEST,
                    "A new password is required.");
        }
        withLock(email, PURPOSE_RECOVERY, () -> {
            OtpChallenge challenge = activeChallenge(email, PURPOSE_RECOVERY);
            verifyCode(challenge, request.getOtp());
            challenge.setConsumedAt(Instant.now());
            challengeRepository.save(challenge);

            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new OtpException(OtpException.Kind.INVALID_REQUEST,
                            HttpStatus.BAD_REQUEST, "This recovery request is no longer valid."));
            user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
            user.setTokenVersion(user.getTokenVersion() + 1);
            userRepository.save(user);

            for (OtpChallenge pending : challengeRepository.findByEmailAndConsumedAtIsNull(email)) {
                pending.setConsumedAt(Instant.now());
                challengeRepository.save(pending);
            }
            return null;
        });
    }

    private OtpRequestResponse issueChallenge(String email, String purpose, String username,
                                              String passwordHash) {
        Instant now = Instant.now();
        OtpChallenge active = challengeRepository
                .findFirstByEmailAndPurposeAndConsumedAtIsNullOrderByCreatedAtDesc(email, purpose)
                .orElse(null);

        if (active != null) {
            long cooldownMs = properties.getResendCooldownSeconds() * 1000L;
            if (Duration.between(active.getLastSentAt(), now).toMillis() < cooldownMs) {
                throw new OtpException(OtpException.Kind.RATE_LIMITED, HttpStatus.TOO_MANY_REQUESTS,
                        "Please wait before requesting another code.");
            }
            active.setConsumedAt(now);
            challengeRepository.save(active);
        }

        long sends = active == null ? 1 : active.getSendsCount() + 1L;
        int maxSends = properties.getMaxSendsPerHour();
        if (sends > maxSends) {
            throw new OtpException(OtpException.Kind.RATE_LIMITED, HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification emails were requested. Please try again later.");
        }
        long hourly = challengeRepository.countByEmailAndPurposeAndCreatedAtAfter(
                email, purpose, now.minus(Duration.ofHours(1)));
        if (hourly >= maxSends) {
            throw new OtpException(OtpException.Kind.RATE_LIMITED, HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification emails were requested. Please try again later.");
        }

        String otp = generateCode();
        int expirySeconds = properties.getExpirySeconds();
        OtpChallenge challenge = OtpChallenge.builder()
                .email(email)
                .purpose(purpose)
                .codeHash(hash(email, purpose, otp))
                .username(username)
                .passwordHash(passwordHash)
                .attempts(0)
                .sendsCount((int) sends)
                .createdAt(now)
                .lastSentAt(now)
                .expiresAt(now.plus(Duration.ofSeconds(expirySeconds)))
                .build();
        challengeRepository.save(challenge);
        try {
            emailSender.sendOtp(email, purpose, otp, Math.max(1, expirySeconds / 60));
        } catch (OtpException deliveryFailure) {
            // No OTP is logged. Invalidate the unsent challenge before surfacing a safe error.
            challenge.setConsumedAt(now);
            challengeRepository.save(challenge);
            throw deliveryFailure;
        }

        String message = PURPOSE_REGISTRATION.equals(purpose)
                ? "We sent a verification code to your email address."
                : "If an account exists for that email, a recovery code has been sent.";
        return new OtpRequestResponse(message, expirySeconds);
    }

    private OtpChallenge activeChallenge(String email, String purpose) {
        return challengeRepository.findActiveForUpdate(email, purpose)
                .orElseThrow(() -> new OtpException(OtpException.Kind.INVALID_REQUEST,
                        HttpStatus.BAD_REQUEST, "This verification request is no longer valid."));
    }

    private void verifyCode(OtpChallenge challenge, String otp) {
        Instant now = Instant.now();
        if (challenge.getConsumedAt() != null) {
            throw new OtpException(OtpException.Kind.CONSUMED, HttpStatus.BAD_REQUEST,
                    "This code has already been used. Request a new one.");
        }
        if (challenge.getExpiresAt() == null || !now.isBefore(challenge.getExpiresAt())) {
            throw new OtpException(OtpException.Kind.EXPIRED, HttpStatus.BAD_REQUEST,
                    "This code has expired. Request a new one.");
        }
        if (challenge.getAttempts() >= properties.getMaxAttempts()) {
            throw new OtpException(OtpException.Kind.RATE_LIMITED, HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect attempts. Request a new code.");
        }
        String presented = otp == null ? "" : otp.trim();
        if (!hash(challenge.getEmail(), challenge.getPurpose(), presented).equals(challenge.getCodeHash())) {
            challenge.setAttempts(challenge.getAttempts() + 1);
            challengeRepository.save(challenge);
            if (challenge.getAttempts() >= properties.getMaxAttempts()) {
                challenge.setConsumedAt(now);
                challengeRepository.save(challenge);
            }
            throw new OtpException(OtpException.Kind.INVALID_OTP, HttpStatus.BAD_REQUEST,
                    "That code is incorrect or no longer valid.");
        }
    }

    private OtpRequestResponse genericRecoveryResponse() {
        return new OtpRequestResponse(
                "If an account exists for that email, a recovery code has been sent.",
                properties.getExpirySeconds());
    }

    private void requireConfigured() {
        if (!properties.isEnabled() || hmacSecret == null || hmacSecret.isBlank()) {
            throw new OtpException(OtpException.Kind.CONFIGURATION, HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification is not configured on this server.");
        }
    }

    private String generateCode() {
        int bound = 1;
        for (int i = 0; i < properties.getLength(); i++) bound *= 10;
        int value = secureRandom.nextInt(bound);
        return String.format(Locale.ROOT, "%0" + properties.getLength() + "d", value);
    }

    private String hash(String email, String purpose, String otp) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((purpose + "|" + email + "|" + otp)
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", ex);
        }
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private <T> T withLock(String email, String purpose, java.util.function.Supplier<T> work) {
        ReentrantLock lock = locks.computeIfAbsent(purpose + "|" + email, key -> new ReentrantLock());
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }
}
