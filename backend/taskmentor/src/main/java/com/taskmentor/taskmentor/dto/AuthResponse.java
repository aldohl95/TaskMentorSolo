package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.Role;

import java.util.Set;

public class AuthResponse {
    private String token;
    private String email;
    private String role;
    private Set<Role> roles;
    private Long userId;
    private boolean emailVerified;

    public AuthResponse(String token, String email, String role, Set<Role> roles, Long userId, boolean emailVerified) {
        this.token = token;
        this.email = email;
        this.role = role;
        this.roles = roles;
        this.userId = userId;
        this.emailVerified = emailVerified;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Set<Role> getRoles() {
        return roles;
    }

    public void setRoles(Set<Role> roles) {
        this.roles = roles;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
}