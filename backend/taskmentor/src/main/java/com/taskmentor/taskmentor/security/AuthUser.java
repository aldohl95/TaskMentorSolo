package com.taskmentor.taskmentor.security;

import com.taskmentor.taskmentor.enums.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

public record AuthUser(Long userId, String email, String passwordHash, Set<Role> roles, Instant passwordChangedAt,
                       boolean emailVerified) implements UserDetails {

    public AuthUser {
        roles = Set.copyOf(roles);
    }

    public boolean acceptsTokenIssuedAt(Instant issuedAt) {
        return passwordChangedAt == null || !issuedAt.isBefore(passwordChangedAt);
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    /** Excludes the password hash so the principal can never leak it into logs. */
    @Override
    public String toString() {
        return "AuthUser[userId=" + userId + ", roles=" + roles + "]";
    }
}
