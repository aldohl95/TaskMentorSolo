package com.taskmentor.taskmentor.security;

import com.taskmentor.taskmentor.enums.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;

/**
 * The authenticated principal. Controllers receive it with {@code @AuthenticationPrincipal},
 * so they never have to look the user up again by email.
 */
public record AuthUser(Long userId, String email, String passwordHash, Set<Role> roles) implements UserDetails {

    /** Copies the roles, so later changes to the entity's set cannot alter who this request is. */
    public AuthUser {
        roles = Set.copyOf(roles);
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
