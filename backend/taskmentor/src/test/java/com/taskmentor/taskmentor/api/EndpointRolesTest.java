package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EndpointRolesTest extends IntegrationTest {

    private static final Set<String> WITHOUT_A_ROLE_CHECK = Set.of(
            "POST /api/auth/register",
            "POST /api/auth/login",
            "POST /api/auth/logout",
            "POST /api/auth/forgot-password",
            "POST /api/auth/reset-password",
            "POST /api/auth/verify-email",
            "GET /api/auth/email-verification",
            "POST /api/auth/email-verification",
            "POST /api/error-reports",
            "GET /api/mentors/search",
            "GET /api/mentors/{mentorId}/profile",
            "GET /api/subjects/tutored",
            "GET /api/tasks",
            "GET /api/tasks/{taskId}",
            "GET /api/tasks/mentor/{mentorId}",
            "GET /api/tasks/category/{category}",
            "GET /api/bookings/{bookingId}",
            "GET /api/students/{studentId}/profile");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyEndpoint_checksTheRole_unlessItIsListedAsOpen() {
        Set<String> unchecked = new TreeSet<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (ours(handler) && !checksTheRole(handler)) {
                mapping.getMethodsCondition().getMethods().forEach(method ->
                        mapping.getPatternValues().forEach(path -> unchecked.add(method + " " + path)));
            }
        });

        assertEquals(new TreeSet<>(WITHOUT_A_ROLE_CHECK), unchecked);
    }

    private static boolean ours(HandlerMethod handler) {
        return handler.getBeanType().getPackageName().startsWith("com.taskmentor.taskmentor");
    }

    private static boolean checksTheRole(HandlerMethod handler) {
        return AnnotatedElementUtils.hasAnnotation(handler.getMethod(), PreAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(handler.getBeanType(), PreAuthorize.class);
    }
}
