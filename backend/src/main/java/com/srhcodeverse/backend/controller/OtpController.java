package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AuthResponse;
import com.srhcodeverse.backend.dto.OtpActivityRequest;
import com.srhcodeverse.backend.dto.OtpRequestResponse;
import com.srhcodeverse.backend.dto.OtpVerifyRequest;
import com.srhcodeverse.backend.dto.RecoveryCompleteRequest;
import com.srhcodeverse.backend.service.OtpService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Email-verification endpoints. Normal login is handled only by AuthController. */
@RestController
@RequestMapping("/api/auth")
public class OtpController {

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<AuthResponse> verifyRegistration(@Valid @RequestBody OtpVerifyRequest request) {
        return ResponseEntity.ok(otpService.verifyRegistration(request.getEmail(), request.getOtp()));
    }

    @PostMapping("/otp/resend")
    public ResponseEntity<OtpRequestResponse> resendRegistration(@Valid @RequestBody OtpActivityRequest request) {
        return ResponseEntity.accepted().body(otpService.resendRegistration(request.getEmail()));
    }

    @PostMapping("/recovery/initiate")
    public ResponseEntity<OtpRequestResponse> initiateRecovery(@Valid @RequestBody OtpActivityRequest request) {
        return ResponseEntity.accepted().body(otpService.initiateRecovery(request.getEmail()));
    }

    @PostMapping("/recovery/resend")
    public ResponseEntity<OtpRequestResponse> resendRecovery(@Valid @RequestBody OtpActivityRequest request) {
        return ResponseEntity.accepted().body(otpService.resendRecovery(request.getEmail()));
    }

    @PostMapping("/recovery/complete")
    public ResponseEntity<OtpRequestResponse> completeRecovery(@Valid @RequestBody RecoveryCompleteRequest request) {
        otpService.completeRecovery(request);
        return ResponseEntity.ok(new OtpRequestResponse(
                "Your password has been updated. Please sign in with your new password.", 0));
    }
}
