package com.ps029.authservice.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ps029.authservice.dto.LoginRequest;
import com.ps029.authservice.dto.RegisterRequest;
import com.ps029.authservice.dto.UserResponse;
import com.ps029.authservice.entity.User;
import com.ps029.authservice.service.AuthService;
import com.ps029.authservice.service.CaptchaService;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final CaptchaService captchaService;

    public AuthController(AuthService authService,
                          CaptchaService captchaService) {
        this.authService = authService;
        this.captchaService = captchaService;
    }

    // CAPTCHA: returns { "captchaId": "...", "question": "7 + 4" }
    @GetMapping("/captcha")
    public Map<String, String> captcha() {
        return captchaService.create();
    }

    // REGISTER: JSON body { "username", "password", "captchaId", "captchaAnswer" }
    // A "role" sent by the client is ignored.
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @RequestBody RegisterRequest request) {

        if (!captchaService.verify(request.getCaptchaId(), request.getCaptchaAnswer())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Wrong or expired captcha");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(request.getPassword());

        User saved = authService.register(user);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserResponse(saved));
    }

    // LOGIN: JSON body { "username", "password", "captchaId", "captchaAnswer" }
    @PostMapping("/login")
    public ResponseEntity<String> login(
            @RequestBody LoginRequest request) {

        if (!captchaService.verify(request.getCaptchaId(), request.getCaptchaAnswer())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Wrong or expired captcha");
        }

        String token = authService.login(
                request.getUsername(), request.getPassword());

        return ResponseEntity.ok(token);
    }

    // GET USER: returns id, username and role only
    @GetMapping("/user/{username}")
    public ResponseEntity<UserResponse> getUser(
            @PathVariable String username) {

        User user = authService.findByUsername(username);

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "User not found");
        }

        return ResponseEntity.ok(new UserResponse(user));
    }

    @GetMapping("/protected")
    public ResponseEntity<String> protectedEndpoint() {
        return ResponseEntity.ok("JWT Authentication successful");
    }
}