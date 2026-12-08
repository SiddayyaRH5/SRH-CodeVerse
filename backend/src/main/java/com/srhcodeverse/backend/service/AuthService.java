package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.AuthResponse;
import com.srhcodeverse.backend.dto.LoginRequest;
import com.srhcodeverse.backend.dto.OtpRequestResponse;
import com.srhcodeverse.backend.dto.RegisterRequest;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.security.JwtUtil;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

/** Authentication entry points. Login is deliberately untouched by the OTP flow. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final OtpService otpService;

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

    /** Normal login: username/password only, never OTP. */
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        var user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        String token = jwtUtil.generateToken(user.getUsername(), user.getRole().getName(),
                user.getTokenVersion());
        return new AuthResponse(token, user.getUsername(), user.getRole().getName());
    }
}
