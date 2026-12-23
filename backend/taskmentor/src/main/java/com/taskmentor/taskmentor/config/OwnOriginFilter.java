package com.taskmentor.taskmentor.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

class OwnOriginFilter extends OncePerRequestFilter {

    private static final Set<String> READS = Set.of("GET", "HEAD", "OPTIONS");

    private final Set<String> ownOrigins;
    private final ForbiddenReply forbiddenReply;

    OwnOriginFilter(List<String> ownOrigins, ForbiddenReply forbiddenReply) {
        this.ownOrigins = ownOrigins.stream()
                .map(origin -> StringUtils.trimTrailingCharacter(origin, '/'))
                .collect(Collectors.toUnmodifiableSet());
        this.forbiddenReply = forbiddenReply;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return READS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null || !ownOrigins.contains(origin)) {
            forbiddenReply.write(response, "TaskMentor can't accept changes from this address.");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
