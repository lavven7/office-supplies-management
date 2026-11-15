package com.lavven777.officesupplies.domain.user.controller;

import com.lavven777.officesupplies.global.security.CustomUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {
    public record CsrfResponse(String headerName, String parameterName, String token) {}
    public record UserResponse(Long id, String name, String email, String role) {}

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrf) {
        return new CsrfResponse(csrf.getHeaderName(), csrf.getParameterName(), csrf.getToken());
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal CustomUserDetails principal) {
        var user = principal.getUser();
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole().name());
    }
}
