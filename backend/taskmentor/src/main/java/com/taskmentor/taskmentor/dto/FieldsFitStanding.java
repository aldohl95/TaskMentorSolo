package com.taskmentor.taskmentor.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.LinkedHashMap;
import java.util.Map;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = FieldsFitStanding.Validator.class)
@interface FieldsFitStanding {

    String message() default "Fill in the fields for your standing";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<FieldsFitStanding, MentorProfileRequest> {

        @Override
        public boolean isValid(MentorProfileRequest request, ConstraintValidatorContext context) {
            if (request.standing() == null) {
                return true;
            }
            Map<String, String> missing = new LinkedHashMap<>();
            switch (request.standing()) {
                case STUDENT -> {
                    requireText(missing, "major", request.major(), "Major is required");
                    if (request.gradYear() == null) {
                        missing.put("gradYear", "Graduation year is required");
                    }
                }
                case PROFESSOR -> requireText(missing, "department", request.department(), "Department is required");
                case PROFESSIONAL -> {
                    requireText(missing, "roleTitle", request.roleTitle(), "Role title is required");
                    requireText(missing, "company", request.company(), "Company is required");
                }
            }
            context.disableDefaultConstraintViolation();
            missing.forEach((field, message) -> context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode(field).addConstraintViolation());
            return missing.isEmpty();
        }

        private static void requireText(Map<String, String> missing, String field, String value, String message) {
            if (value == null || value.isBlank()) {
                missing.put(field, message);
            }
        }
    }
}
