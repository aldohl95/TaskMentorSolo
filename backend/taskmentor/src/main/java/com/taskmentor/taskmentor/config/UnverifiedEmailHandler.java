package com.taskmentor.taskmentor.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
class UnverifiedEmailHandler implements AccessDeniedHandler {

    private final ForbiddenReply forbiddenReply;

    UnverifiedEmailHandler(ForbiddenReply forbiddenReply) {
        this.forbiddenReply = forbiddenReply;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException refused)
            throws IOException {
        forbiddenReply.write(response, "Verify your email first");
    }
}
