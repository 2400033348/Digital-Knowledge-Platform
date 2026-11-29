package com.ps029.authservice.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.ps029.authservice.entity.User;
import com.ps029.authservice.repository.UserRepository;
import com.ps029.authservice.security.JwtService;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // REGISTER USER
    public User register(User user) {

        if (user.getUsername() == null ||
                user.getUsername().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Username is required");
        }

        if (user.getPassword() == null ||
                user.getPassword().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Password is required");
        }

        if (userRepository.findByUsername(
                user.getUsername()).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Username already exists");
        }

        // Public registration always creates USER
        user.setRole("USER");

        // Encrypt password using BCrypt
        user.setPassword(
                passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // LOGIN USER
    public String login(String username, String password) {

        if (username == null || username.isBlank()
                || password == null || password.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Username and password are required");
        }

        // The same 401 is returned for an unknown user and a wrong password,
        // so a caller cannot find out which usernames exist.
        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Invalid username or password"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid username or password");
        }

        String role = user.getRole();

        if (role == null || role.isBlank()) {
            role = "USER";
        }

        return jwtService.generateToken(user.getUsername(), role);
    }

    // FIND USER BY USERNAME
    public User findByUsername(String username) {

        return userRepository.findByUsername(username)
                .orElse(null);
    }
}
