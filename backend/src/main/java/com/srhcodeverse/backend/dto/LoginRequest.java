package com.srhcodeverse.backend.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "Identifier is required")
    @JsonAlias("username")
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;
}
