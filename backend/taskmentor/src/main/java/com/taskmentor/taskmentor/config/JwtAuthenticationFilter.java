package com.taskmentor.taskmentor.config;

import com.taskmentor.taskmentor.security.AuthUser;
import com.taskmentor.taskmentor.security.LoginCookie;
import com.taskmentor.taskmentor.service.CustomUserDetailsService;
import com.taskmentor.taskmentor.util.JwtUtil;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Authenticates a request from the token in its {@link LoginCookie}. An invalid, expired,
 * or stale token (for example, its user was deleted) leaves the request unauthenticated, so Spring
 * Security answers 401 instead of the filter failing with a 500.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;
    private final LoginCookie loginCookie;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, CustomUserDetailsService userDetailsService,
                                   LoginCookie loginCookie) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
        this.loginCookie = loginCookie;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        loginCookie.tokenIn(request).ifPresent(token -> authenticate(token, request));
        filterChain.doFilter(request, response);
    }

    private void authenticate(String jwt, HttpServletRequest request) {
        try {
            String email = jwtUtil.extractEmail(jwt);
            AuthUser userDetails = userDetailsService.loadUserByUsername(email);

            if (jwtUtil.validateToken(jwt, userDetails)) {
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            logger.debug("Rejected login cookie: " + e.getClass().getSimpleName());
        }
    }
}
