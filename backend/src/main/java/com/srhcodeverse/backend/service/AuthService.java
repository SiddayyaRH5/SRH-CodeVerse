package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.AuthResponse;
import com.srhcodeverse.backend.dto.LoginRequest;
import com.srhcodeverse.backend.dto.OtpRequestResponse;
import com.srhcodeverse.backend.dto.RegisterRequest;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Authentication entry points. Login is deliberately untouched by the OTP flow. */
@Service
public class AuthService {
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final OtpService otpService;
    @Autowired(required = false)
    private PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, AuthenticationManager authenticationManager,
                       JwtUtil jwtUtil, OtpService otpService) {
        this.userRepository = userRepository;
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.otpService = otpService;
    }

    /** Registration now starts email verification; no active account or JWT is issued here. */
    public OtpRequestResponse register(RegisterRequest request) {
        return otpService.requestRegistration(request);
    }

    /**
     * Normal login: the identifier may be a username or a registered email address.
     * Username matching stays exact; email matching ignores case (emails are stored
     * normalized, but lookup is case-insensitive for safety). Unknown identifiers and
     * wrong passwords produce the same generic authentication failure.
     */
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getIdentifier();
        if (identifier == null || identifier.trim().isEmpty()) {
            throw new IllegalArgumentException("Identifier is required");
        }
        User user = findUser(identifier.trim());
        if (user == null) {
            throw new BadCredentialsException("Invalid username or password");
        }
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getUsername(), request.getPassword())
        );

        // Transparently upgrade legacy BCrypt hashes to Argon2id after password verification.
        if (passwordEncoder != null
                && passwordEncoder.upgradeEncoding(user.getPasswordHash())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            userRepository.save(user);
        }

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole().getName(),
                user.getTokenVersion());
        return new AuthResponse(token, user.getUsername(), user.getRole().getName());
    }

    private User findUser(String identifier) {
        if (isEmail(identifier)) {
            return userRepository.findByEmailIgnoreCase(identifier).orElse(null);
        }
        return userRepository.findByUsername(identifier).orElse(null);
    }

    private boolean isEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value).matches();
    }
}
