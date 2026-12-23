package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.RegexPatternTypeFilter;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestEmailsTest extends IntegrationTest {

    @Test
    void everyRequestWithAnEmail_readsItTrimmedAndLowercase() throws Exception {
        Map<String, Object> emailByType = new TreeMap<>();
        for (Class<?> type : requestTypesWithAnEmail()) {
            Object request = objectMapper.readValue("{\"email\": \" Maya@College.EDU \"}", type);
            Field email = type.getDeclaredField("email");
            email.setAccessible(true);
            emailByType.put(type.getSimpleName(), email.get(request));
        }

        assertTrue(emailByType.keySet().containsAll(Set.of("LoginRequest", "RegisterRequest", "StudentSearchRequest")),
                "the scan missed a request type: " + emailByType.keySet());
        emailByType.forEach((type, email) -> assertEquals("maya@college.edu", email, type));
    }

    private static Set<Class<?>> requestTypesWithAnEmail() throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new RegexPatternTypeFilter(Pattern.compile(".*Request")));
        Set<Class<?>> types = new TreeSet<>((a, b) -> a.getName().compareTo(b.getName()));
        for (BeanDefinition candidate : scanner.findCandidateComponents("com.taskmentor.taskmentor.dto")) {
            Class<?> type = Class.forName(candidate.getBeanClassName());
            if (hasEmailField(type)) {
                types.add(type);
            }
        }
        return types;
    }

    private static boolean hasEmailField(Class<?> type) {
        try {
            return type.getDeclaredField("email").getType() == String.class;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }
}
