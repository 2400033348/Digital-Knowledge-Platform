package com.ps029.accessservice.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ps029.accessservice.entity.Permission;
import com.ps029.accessservice.service.PermissionService;

@RestController
public class AccessController {

    private final PermissionService permissionService;

    public AccessController(PermissionService permissionService) {
        this.permissionService = permissionService;
    }

    // CHECK: Can the signed-in user read this book?
    // Administrators can read every book. Other users need an active READ permission.
    @GetMapping("/access/check")
    public ResponseEntity<Map<String, Object>> checkAccess(
            @RequestParam Long contentId,
            Authentication authentication) {

        String username = authentication.getName();

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        boolean granted = isAdmin
                || permissionService.hasReadAccess(username, contentId);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("contentId", contentId);
        body.put("accessGranted", granted);
        body.put("message", granted
                ? "Access permitted"
                : "You do not have permission to read this book");

        return ResponseEntity.ok(body);
    }

    // CREATE: Grant permission
    @PostMapping("/access/permissions")
    public ResponseEntity<Permission> grantPermission(
            @RequestBody Permission permission) {

        Permission saved =
                permissionService.grantPermission(permission);

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    // READ ALL: Get all permissions
    @GetMapping("/access/permissions")
    public ResponseEntity<List<Permission>> getAllPermissions() {

        return ResponseEntity.ok(
                permissionService.getAllPermissions());
    }

    // READ ONE: Get permission by ID
    @GetMapping("/access/permissions/{id}")
    public ResponseEntity<Permission> getPermissionById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                permissionService.getPermissionById(id));
    }

    // UPDATE: Update permission
    @PutMapping("/access/permissions/{id}")
    public ResponseEntity<Permission> updatePermission(
            @PathVariable Long id,
            @RequestBody Permission permission) {

        return ResponseEntity.ok(
                permissionService.updatePermission(id, permission));
    }

    @Value("${server.port}")
    private String serverPort;

    @GetMapping("/access/instance")
    public String getInstance() {
        return "Request handled by Access Service instance on port: "
                + serverPort;
    }

    // DELETE: Revoke permission
    @DeleteMapping("/access/permissions/{id}")
    public ResponseEntity<Void> revokePermission(
            @PathVariable Long id) {

        permissionService.revokePermission(id);

        return ResponseEntity.noContent().build();
    }
}
