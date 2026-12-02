package com.econpulse.user.api;

import com.econpulse.user.api.dto.LoginRequest;
import com.econpulse.user.api.dto.LoginResponse;
import com.econpulse.user.api.dto.SignupRequest;
import com.econpulse.user.api.dto.UserResponse;
import com.econpulse.user.application.AuthService;
import com.econpulse.user.application.LoginCommand;
import com.econpulse.user.application.SignupCommand;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    public ResponseEntity<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        UserResponse response = UserResponse.from(authService.signup(
                new SignupCommand(request.email(), request.password(), request.nickname())
        ));
        return ResponseEntity.created(URI.create("/api/v1/me")).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(LoginResponse.from(authService.login(
                new LoginCommand(request.email(), request.password())
        )));
    }
}
