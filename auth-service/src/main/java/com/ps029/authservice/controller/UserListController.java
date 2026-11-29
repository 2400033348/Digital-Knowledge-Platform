package com.ps029.authservice.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.ps029.authservice.entity.User;
import com.ps029.authservice.repository.UserRepository;

@RestController
@RequestMapping("/auth")
public class UserListController {

    private final UserRepository userRepository;

    public UserListController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // ADMIN only: usernames of normal users, for the permission dropdown
    @GetMapping("/users")
    public ResponseEntity<List<String>> listUsernames(
            Authentication authentication) {

        boolean admin = authentication != null
                && authentication.getAuthorities().stream()
                        .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!admin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Admin only");
        }

        List<String> names = userRepository.findAll().stream()
                .filter(u -> "USER".equalsIgnoreCase(u.getRole()))
                .map(User::getUsername)
                .distinct()
                .sorted()
                .toList();

        return ResponseEntity.ok(names);
    }
}